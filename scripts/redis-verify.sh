#!/usr/bin/env bash
# Redis 设计点实测（对应 database/04-nosql.md 第二章）
# 需要两个实例：6380 = cache(allkeys-lru)，6381 = state(noeviction)
# 用法：bash scripts/redis-verify.sh
set -u

CLI="${REDIS_CLI:-redis-cli}"
CACHE_PORT="${CACHE_PORT:-6380}"
STATE_PORT="${STATE_PORT:-6381}"
C="$CLI -p $CACHE_PORT"
S="$CLI -p $STATE_PORT"
pass=0; fail=0

ok()   { printf "  \033[32mPASS\033[0m  %s\n" "$1"; pass=$((pass+1)); }
no()   { printf "  \033[31mFAIL\033[0m  %s\n" "$1"; fail=$((fail+1)); }
sec()  { printf "\n\033[36m%s\033[0m\n" "$1"; }

# ---------- R0 干净起点（保证脚本可重复运行） ----------
$C flushall >/dev/null 2>&1
$S flushall >/dev/null 2>&1

# ---------- R1 双实例就绪与策略 ----------
sec "R1 双实例就绪与内存策略"
[ "$($C ping 2>/dev/null)" = "PONG" ] && ok "cache 实例 $CACHE_PORT 就绪" || no "cache 实例未就绪"
[ "$($S ping 2>/dev/null)" = "PONG" ] && ok "state 实例 $STATE_PORT 就绪" || no "state 实例未就绪"

cp=$($C config get maxmemory-policy | tail -1 | tr -d '\r')
sp=$($S config get maxmemory-policy | tail -1 | tr -d '\r')
[ "$cp" = "allkeys-lru" ] && ok "cache 策略 allkeys-lru（可淘汰）" || no "cache 策略异常：$cp"
[ "$sp" = "noeviction" ]  && ok "state 策略 noeviction（宁报错不静默丢）" || no "state 策略异常：$sp"

# ---------- R2 RBAC 版本号失效 ----------
sec "R2 RBAC 缓存靠版本号失效，不靠 TTL"
$C del tc:rbac:ver:1 >/dev/null
v0=$($C incr tc:rbac:ver:1)
v1=$($C incr tc:rbac:ver:1)
[ "$v0" = "1" ] && [ "$v1" = "2" ] && ok "角色变更后 INCR 生效：0 → $v0 → $v1，读缓存比对即失效" \
  || no "版本号递增异常：$v0 / $v1"
ttl=$($C ttl tc:rbac:ver:1)
[ "$ttl" = "-1" ] && ok "版本号 key 无 TTL（不依赖到期，变更即刻生效）" || no "版本号意外带 TTL：$ttl"

# ---------- R3 幂等键 ----------
sec "R3 幂等键 SETNX（下单/支付回调/提交任务）"
$S del tc:idem:order:ORD-TEST-1 >/dev/null
r1=$($S set tc:idem:order:ORD-TEST-1 "req-A" NX EX 86400)
r2=$($S set tc:idem:order:ORD-TEST-1 "req-B" NX EX 86400)
[ "$r1" = "OK" ]  && ok "首次请求写入成功" || no "首次写入失败：$r1"
[ "$r2" = "" ]    && ok "重复请求被挡（返回 nil），不会重复下单" || no "重复请求未挡住：$r2"
holder=$($S get tc:idem:order:ORD-TEST-1)
[ "$holder" = "req-A" ] && ok "原请求的值未被覆盖（req-A 保留）" || no "值被覆盖为 $holder"
ttl=$($S ttl tc:idem:order:ORD-TEST-1)
[ "$ttl" -gt 86000 ] && ok "幂等键 TTL 24h 生效（$ttl 秒）" || no "TTL 异常：$ttl"

# ---------- R4 TTL 抖动防雪崩 ----------
sec "R4 TTL 抖动（防同时过期雪崩）"
base=3600; jitter_ok=1; seen=""
for i in 1 2 3 4 5; do
  # 模拟应用层写法：base * (0.9 ~ 1.1)，用 $RANDOM 避免同秒同种子
  ttl_i=$(( base - 360 + RANDOM % 721 ))
  $C set "tc:cache:plan:DEMO-$i" "x" EX $ttl_i >/dev/null
  real=$($C ttl "tc:cache:plan:DEMO-$i")
  seen="$seen $real"
  if [ "$real" -lt 3240 ] || [ "$real" -gt 3960 ]; then jitter_ok=0; fi
done
[ "$jitter_ok" = "1" ] && ok "5 个 key 的 TTL 落在 3600±10% 区间：$seen" || no "TTL 越界：$seen"
uniq_n=$(echo $seen | tr ' ' '\n' | sort -u | wc -l)
[ "$uniq_n" -ge 3 ] && ok "TTL 取值分散（$uniq_n 种），不会同时过期" || no "TTL 过于集中（$uniq_n 种）"

# ---------- R5 击穿互斥重建 ----------
sec "R5 热点 key 击穿：互斥重建"
$C del tc:lock:rebuild:sub:1 >/dev/null
a=$($C set tc:lock:rebuild:sub:1 "node-A" NX PX 5000)
b=$($C set tc:lock:rebuild:sub:1 "node-B" NX PX 5000)
[ "$a" = "OK" ] && ok "第一个请求拿到锁，去回源重建" || no "第一个请求拿锁失败：$a"
[ "$b" = "" ]   && ok "并发请求拿不到锁，等待而非一起打库" || no "并发请求也拿到锁：$b"

# ---------- R6 Pub/Sub 广播到所有实例 ----------
sec "R6 Pub/Sub 广播（群聊推送到每个实例）"
CH=tc:chat:ch:12
# 两个订阅者；PUBLISH 返回值就是「收到消息的订阅者数」，比抓 stdout 可靠（输出有缓冲）
timeout 8 $C subscribe $CH >/dev/null 2>&1 &
SUB1=$!
timeout 8 $C subscribe $CH >/dev/null 2>&1 &
SUB2=$!
sleep 2
numsub=$($C pubsub numsub $CH | tail -1 | tr -d '\r')
recv=$($C publish $CH '{"msgId":4096}' | tr -d '\r')
[ "$numsub" = "2" ]  && ok "PUBSUB NUMSUB=2，两个实例都订阅上了" || no "订阅者数异常：$numsub"
[ "$recv" = "2" ]    && ok "PUBLISH 返回 2，两个订阅者都收到了（广播语义，非点对点）" || no "接收者数异常：$recv"
kill $SUB1 $SUB2 2>/dev/null; wait $SUB1 $SUB2 2>/dev/null

# ---------- R7 Pub/Sub 不持久化 ----------
sec "R7 Pub/Sub 掉线即丢（这就是为什么要 afterId 补齐）"
CH99=tc:chat:ch:99
timeout 3 $C subscribe $CH99 >/dev/null 2>&1 &
SUB3=$!
sleep 1.5
before=$($C pubsub numsub $CH99 | tail -1 | tr -d '\r')
kill $SUB3 2>/dev/null; wait $SUB3 2>/dev/null
sleep 0.5
# 订阅者已掉线
lost=$($C publish $CH99 '{"msgId":7777}' | tr -d '\r')
[ "$before" = "1" ] && ok "掉线前有 1 个订阅者" || no "掉线前订阅者数异常：$before"
[ "$lost" = "0" ]   && ok "掉线期间 PUBLISH 返回 0：消息被直接丢弃，没有被任何队列存下来" \
  || no "掉线期间仍有接收者：$lost"
# 重新订阅，历史消息不会补发（Redis Pub/Sub 无存储）
timeout 3 $C subscribe $CH99 >/dev/null 2>&1 &
SUB4=$!
sleep 1.5
numsub4=$($C pubsub numsub $CH99 | tail -1 | tr -d '\r')
[ "$numsub4" = "1" ] && ok "重连后订阅恢复，但拿不到掉线期间的消息 → 必须靠 afterId 拉增量补齐" \
  || no "重连后订阅数异常：$numsub4"
kill $SUB4 2>/dev/null; wait $SUB4 2>/dev/null

# ---------- R8 noeviction 写满报错 ----------
sec "R8 state 实例写满时拒绝写入（不能静默丢令牌）"
$S flushall >/dev/null
PAD=$(command head -c 1024 /dev/zero | tr '\0' 'x')
: > /tmp/state_cmds.txt
for i in $(seq 1 9000); do
  printf "SET tc:fill:%d %s\n" "$i" "$PAD" >> /tmp/state_cmds.txt
done
err=$($S < /tmp/state_cmds.txt 2>&1 | grep -c "OOM command not allowed")
evicted=$($S info stats | grep evicted_keys | tr -d '\r' | cut -d: -f2)
[ "$err" -gt 0 ] && ok "写满后返回 OOM 错误 $err 次（写入失败而非静默淘汰）" \
  || no "未出现 OOM 错误，可能没写满"
[ "${evicted:-0}" = "0" ] && ok "evicted_keys=0，未淘汰任何 key（noeviction 语义正确）" \
  || no "发生了淘汰 evicted_keys=$evicted"

# ---------- R9 allkeys-lru 写满时淘汰 ----------
sec "R9 cache 实例写满时淘汰而非报错（缓存丢了能重建）"
$C flushall >/dev/null
: > /tmp/cache_cmds.txt
for i in $(seq 1 9000); do
  printf "SET tc:fill:%d %s\n" "$i" "$PAD" >> /tmp/cache_cmds.txt
done
cerr=$($C < /tmp/cache_cmds.txt 2>&1 | grep -c "OOM command not allowed")
cev=$($C info stats | grep evicted_keys | tr -d '\r' | cut -d: -f2)
[ "$cerr" -eq 0 ] && ok "写满后不报错，写入照常成功" || no "意外出现 OOM $cerr 次"
[ "${cev:-0}" -gt 0 ] && ok "发生了淘汰 evicted_keys=$cev（旧缓存被挤出，服务不中断）" \
  || no "未发生淘汰 evicted_keys=$cev"

# ---------- 清理 ----------
$C flushall >/dev/null 2>&1
$S flushall >/dev/null 2>&1
rm -f /tmp/state_cmds.txt /tmp/cache_cmds.txt /tmp/ps_sub*.log

printf "\n\033[1m%s\033[0m\n" "========== 汇总 =========="
printf "PASS %d / FAIL %d\n" "$pass" "$fail"
[ "$fail" -eq 0 ] && printf "\033[32mALL PASS\033[0m\n" || printf "\033[31m存在失败项\033[0m\n"
exit $([ "$fail" -eq 0 ] && echo 0 || echo 1)
