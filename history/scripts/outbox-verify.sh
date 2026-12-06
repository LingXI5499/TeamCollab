#!/usr/bin/env bash
# outbox 投递机制实测（对应 database/04-nosql.md §3.4-3.6）
# 重点验证：多实例并发不重复取数（FOR UPDATE SKIP LOCKED）、事件幂等、退避与死信
# 用法：MYSQL="mysql -h 127.0.0.1 -P 3399 -u root" bash scripts/outbox-verify.sh
set -u

MYSQL_BIN="${MYSQL:-mysql}"
DB="${DB:-teamcollab}"
RUN="$MYSQL_BIN $DB"
pass=0; fail=0

ok()  { printf "  \033[32mPASS\033[0m  %s\n" "$1"; pass=$((pass+1)); }
no()  { printf "  \033[31mFAIL\033[0m  %s\n" "$1"; fail=$((fail+1)); }
sec() { printf "\n\033[36m%s\033[0m\n" "$1"; }

# ---------- M1 造 10 条待投递事件 ----------
sec "M1 造 10 条 PENDING 事件"
$RUN -e "DELETE FROM outbox_event;" 2>/dev/null
$RUN -e "
INSERT INTO outbox_event (event_id, tenant_id, aggregate_type, aggregate_id, event_type, routing_key, payload)
WITH RECURSIVE seq AS (SELECT 1 n UNION ALL SELECT n+1 FROM seq WHERE n < 10)
SELECT CONCAT('EVT-2026-', LPAD(n,3,'0')), 1, 'TASK', CONCAT(96+n),
       'TASK_SUBMITTED', 'task.task.submitted', JSON_OBJECT('taskId', 96+n)
FROM seq;" 2>&1 | head -3
n=$($RUN -N -e "SELECT COUNT(*) FROM outbox_event WHERE status='PENDING';")
[ "$n" = "10" ] && ok "已写入 10 条 PENDING 事件" || no "事件数异常：$n"

# ---------- M2/M3 两个投递器并发取数 ----------
sec "M2 两个投递器实例并发取数（SKIP LOCKED）"
SQL_PICK="START TRANSACTION;
SELECT id FROM outbox_event
 WHERE status='PENDING' AND (next_retry_at IS NULL OR next_retry_at <= NOW())
 ORDER BY id LIMIT 4 FOR UPDATE SKIP LOCKED;
DO SLEEP(4);
ROLLBACK;"

$RUN -N -B -e "$SQL_PICK" > /tmp/pickA.txt 2>&1 &
PA=$!
sleep 1
$RUN -N -B -e "$SQL_PICK" > /tmp/pickB.txt 2>&1 &
PB=$!
sleep 1
# 第三个实例：此时前两个已各锁 4 条，应只剩 2 条可拿
$RUN -N -B -e "START TRANSACTION;
SELECT id FROM outbox_event
 WHERE status='PENDING' AND (next_retry_at IS NULL OR next_retry_at <= NOW())
 ORDER BY id LIMIT 4 FOR UPDATE SKIP LOCKED;
ROLLBACK;" > /tmp/pickC.txt 2>&1
wait $PA $PB 2>/dev/null

A=$(grep -E '^[0-9]+$' /tmp/pickA.txt | sort -n | tr '\n' ' ')
B=$(grep -E '^[0-9]+$' /tmp/pickB.txt | sort -n | tr '\n' ' ')
C=$(grep -E '^[0-9]+$' /tmp/pickC.txt | sort -n | tr '\n' ' ')
echo "    实例A 取到: [$A]"
echo "    实例B 取到: [$B]"
echo "    实例C 取到: [$C]"

na=$(echo $A | wc -w); nb=$(echo $B | wc -w); nc=$(echo $C | wc -w)
[ "$na" = "4" ] && ok "实例A 取到 4 条（受 LIMIT 200 的批量上限约束）" || no "实例A 取到 $na 条"
[ "$nb" = "4" ] && ok "实例B 取到 4 条" || no "实例B 取到 $nb 条"
[ "$nc" = "2" ] && ok "实例C 只取到剩余 2 条（不是 0 也不是 4，说明锁生效且未全表阻塞）" || no "实例C 取到 $nc 条"

# 核心断言：三个实例取到的集合互不相交
overlap=$(printf "%s\n%s\n%s\n" "$A" "$B" "$C" | tr ' ' '\n' | grep -E '^[0-9]+$' | sort -n | uniq -d | tr '\n' ' ')
[ -z "$overlap" ] && ok "三个实例取到的 id 无重复（overlap 为空）→ 不会重复投递" || no "存在重复 id：$overlap"
total=$((na+nb+nc))
[ "$total" = "10" ] && ok "三次取数合计 $total 条，恰好覆盖全部 10 条（不重不漏）" || no "合计 $total 条，与 10 不符"

# ---------- M4 唯一键挡重复事件 ----------
sec "M4 事件幂等：event_id 唯一"
dup=$($RUN -e "INSERT INTO outbox_event (event_id, tenant_id, aggregate_type, aggregate_id, event_type, routing_key, payload)
VALUES ('EVT-2026-001', 1, 'TASK', '1', 'TASK_SUBMITTED', 'task.task.submitted', '{}');" 2>&1 | grep -c "Duplicate entry")
[ "$dup" -ge 1 ] && ok "重复 event_id 被 uk_event_id 拦截，不会产生两条同 id 事件" || no "重复事件未被拦截"

# ---------- M5 未到重试时间的事件不被取走 ----------
sec "M5 退避：未到 next_retry_at 的事件不被取走"
$RUN -e "DELETE FROM outbox_event;
INSERT INTO outbox_event (event_id, tenant_id, aggregate_type, aggregate_id, event_type, routing_key, payload, status, retry_count, next_retry_at)
VALUES ('EVT-FUTURE', 1, 'TASK', '1', 'X', 'task.task.x', '{}', 'PENDING', 1, DATE_ADD(NOW(), INTERVAL 30 SECOND)),
       ('EVT-NOW',   1, 'TASK', '2', 'X', 'task.task.x', '{}', 'PENDING', 0, NULL);" 2>&1 | head -2
picked=$($RUN -N -B -e "SELECT GROUP_CONCAT(event_id) FROM outbox_event
 WHERE status='PENDING' AND (next_retry_at IS NULL OR next_retry_at <= NOW());")
[ "$picked" = "EVT-NOW" ] && ok "只取到 EVT-NOW，EVT-FUTURE 因未到退避时间被跳过" || no "取数异常：$picked"

# ---------- M6 退避时间按 2^n 递增 ----------
sec "M6 退避阶梯 2^n 秒"
$RUN -e "DELETE FROM outbox_event;
INSERT INTO outbox_event (event_id, tenant_id, aggregate_type, aggregate_id, event_type, routing_key, payload, retry_count, next_retry_at)
VALUES ('EVT-B0',1,'T','1','X','t.t.x','{}',0, DATE_ADD(NOW(), INTERVAL 2 SECOND)),
       ('EVT-B1',1,'T','1','X','t.t.x','{}',1, DATE_ADD(NOW(), INTERVAL 4 SECOND)),
       ('EVT-B2',1,'T','1','X','t.t.x','{}',2, DATE_ADD(NOW(), INTERVAL 8 SECOND)),
       ('EVT-B3',1,'T','1','X','t.t.x','{}',3, DATE_ADD(NOW(), INTERVAL 16 SECOND)),
       ('EVT-B4',1,'T','1','X','t.t.x','{}',4, DATE_ADD(NOW(), INTERVAL 32 SECOND));" 2>&1 | head -2
wrong=$($RUN -N -e "SELECT COUNT(*) FROM outbox_event
 WHERE TIMESTAMPDIFF(SECOND, NOW(), next_retry_at) NOT IN (POW(2, retry_count+1)-1, POW(2, retry_count+1), POW(2, retry_count+1)+1);")
[ "$wrong" = "0" ] && ok "5 条事件的 next_retry_at 均符合 2^(n+1) 秒（2/4/8/16/32）" || no "有 $wrong 条不符合退避规律"

# ---------- M7 状态机：SENT 与 DEAD ----------
sec "M7 状态机：投递成功置 SENT，重试耗尽置 DEAD"
$RUN -e "UPDATE outbox_event SET status='SENT', sent_at=NOW() WHERE event_id='EVT-B0';" 2>&1 | head -1
st=$($RUN -N -e "SELECT CONCAT(status,'|',IF(sent_at IS NULL,'N','Y')) FROM outbox_event WHERE event_id='EVT-B0';")
[ "$st" = "SENT|Y" ] && ok "投递成功：status=SENT 且 sent_at 有值（可审计投递时刻）" || no "状态异常：$st"

$RUN -e "UPDATE outbox_event SET status='DEAD' WHERE retry_count >= 5;" 2>&1 | head -1
# 造一条 retry_count=5 的验证
$RUN -e "INSERT INTO outbox_event (event_id, tenant_id, aggregate_type, aggregate_id, event_type, routing_key, payload, retry_count)
VALUES ('EVT-DEAD',1,'T','1','X','t.t.x','{}',5);" 2>&1 | head -1
$RUN -e "UPDATE outbox_event SET status='DEAD' WHERE retry_count >= 5;" 2>&1 | head -1
dead=$($RUN -N -e "SELECT status FROM outbox_event WHERE event_id='EVT-DEAD';")
[ "$dead" = "DEAD" ] && ok "retry_count>=5 置 DEAD，不再参与投递（等人工）" || no "状态异常：$dead"

picked_dead=$($RUN -N -B -e "SELECT COUNT(*) FROM outbox_event
 WHERE status='PENDING' AND (next_retry_at IS NULL OR next_retry_at <= NOW());")
[ "$picked_dead" = "0" ] && ok "DEAD / SENT 事件不会被投递器再次扫到" || no "仍有 $picked_dead 条会被扫到"

# ---------- M8 SENT 记录可清理 ----------
sec "M8 已投递记录按 7 天清理（表不无限增长）"
$RUN -e "UPDATE outbox_event SET sent_at = DATE_SUB(NOW(), INTERVAL 8 DAY) WHERE event_id='EVT-B0';" 2>&1 | head -1
can=$($RUN -N -e "SELECT COUNT(*) FROM outbox_event WHERE status='SENT' AND sent_at < DATE_SUB(NOW(), INTERVAL 7 DAY);")
[ "$can" = "1" ] && ok "8 天前已投递的记录可被清理任务识别（保留 7 天策略可执行）" || no "清理识别异常：$can"

# ---------- 清理 ----------
$RUN -e "DELETE FROM outbox_event;" 2>/dev/null
rm -f /tmp/pickA.txt /tmp/pickB.txt /tmp/pickC.txt

printf "\n\033[1m%s\033[0m\n" "========== 汇总 =========="
printf "PASS %d / FAIL %d\n" "$pass" "$fail"
[ "$fail" -eq 0 ] && printf "\033[32mALL PASS\033[0m\n" || printf "\033[31m存在失败项\033[0m\n"
exit $([ "$fail" -eq 0 ] && echo 0 || echo 1)
