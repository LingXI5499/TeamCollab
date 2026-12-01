<template>
  <div class="notice-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">NOTIFICATIONS</div>
        <h1>通知中心</h1>
        <p>支付、退款、催收与导出完成都会在这里留痕；站内信不可退订，确保钱相关的事一定送达。</p>
      </div>
      <div class="page-actions">
        <el-radio-group v-model="filter" size="small" @change="reload">
          <el-radio-button :value="0">全部</el-radio-button>
          <el-radio-button :value="1">未读</el-radio-button>
        </el-radio-group>
        <el-button size="small" :disabled="unread === 0" @click="readAll">全部已读</el-button>
      </div>
    </div>

    <el-card shadow="never" class="list-card">
      <div v-loading="loading">
        <div
          v-for="item in rows"
          :key="item.id"
          class="notice-item"
          :class="{ unread: item.readFlag === 0 }"
          @click="open(item)"
        >
          <span class="dot" />
          <div class="body">
            <div class="top">
              <b>{{ item.title }}</b>
              <el-tag v-if="item.bizType" size="small" type="info">
                {{ NOTICE_SCENE[item.bizType] || item.bizType }}
              </el-tag>
              <span class="time">{{ item.createTime?.slice(0, 16) }}</span>
            </div>
            <div class="content">{{ item.content }}</div>
          </div>
        </div>

        <el-empty v-if="!loading && rows.length === 0" description="没有通知" :image-size="70" />
      </div>

      <div v-if="total > size" class="pager">
        <el-pagination
          :current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          background
          @update:current-page="onPageChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { NOTICE_SCENE, noticeApi, type NotificationVO } from '@/api/notice'
import { HttpError } from '@/api/http'

/**
 * 通知中心。
 *
 * 交互约定：
 * - 点一条即视为已读（比"先勾选再标记"少一次点击，符合通知的使用习惯）
 * - 带 linkUrl 的通知点开直接跳转（如账单详情、工单详情）
 * - 未读用左侧小圆点标出，不用整行变色的强烈样式
 */
const router = useRouter()

const loading = ref(false)
const rows = ref<NotificationVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const filter = ref(0)
const unread = ref(0)

async function load() {
  loading.value = true
  try {
    const result = await noticeApi.list({
      // 0 表示全部（后端 readFlag 为空即不过滤）
      readFlag: filter.value === 0 ? undefined : 0,
      page: page.value,
      size: size.value
    })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function loadUnread() {
  try {
    const result = await noticeApi.unreadCount()
    unread.value = result.unread
  } catch {
    // 未读数失败不影响列表展示
  }
}

function reload() {
  page.value = 1
  void load()
}

function onPageChange(value: number) {
  page.value = value
  void load()
}

async function open(item: NotificationVO) {
  if (item.readFlag === 0) {
    try {
      await noticeApi.markRead(item.id)
      item.readFlag = 1
      unread.value = Math.max(0, unread.value - 1)
    } catch {
      // 标记失败不阻断跳转
    }
  }
  if (item.linkUrl) {
    router.push(item.linkUrl)
  }
}

async function readAll() {
  try {
    await noticeApi.markAllRead()
    rows.value.forEach((item) => (item.readFlag = 1))
    unread.value = 0
    ElMessage.success('已全部标记为已读')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(() => {
  void load()
  void loadUnread()
})
</script>

<style scoped>
.notice-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--tc-text-muted);
}
.page-head h1 {
  margin: 4px 0 6px;
  font-size: 20px;
  color: var(--tc-text);
}
.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.list-card {
  min-height: 320px;
}
.notice-item {
  display: flex;
  gap: 12px;
  padding: 14px 6px;
  border-bottom: 1px solid var(--tc-border);
  cursor: pointer;
}
.notice-item:last-child {
  border-bottom: none;
}
.notice-item:hover {
  background: var(--tc-bg);
}
.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  margin-top: 7px;
  background: transparent;
  flex: none;
}
.notice-item.unread .dot {
  background: var(--tc-danger);
}
.body {
  flex: 1;
  min-width: 0;
}
.top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.top b {
  font-size: 14px;
  color: var(--tc-text);
}
.notice-item.unread .top b {
  font-weight: 700;
}
.time {
  margin-left: auto;
  font-size: 12px;
  color: var(--tc-text-muted);
}
.content {
  margin-top: 4px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--tc-text-secondary);
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
