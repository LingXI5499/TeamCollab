<template>
  <el-drawer :model-value="modelValue" title="任务详情" size="520px" @update:model-value="close">
    <div v-loading="loading" v-if="task" class="stack">
      <div>
        <div class="detail-title">{{ task.title }}</div>
        <div class="flex-center" style="margin-top: 8px">
          <StatusTag type="task" :status="task.status" />
          <el-tag size="small" effect="plain">{{ priorityLabel(task.priority) }}</el-tag>
          <span class="tiny muted">{{ task.projectName }}</span>
        </div>
      </div>

      <div class="detail-grid">
        <div class="detail-item"><span>负责人</span><b>{{ task.assigneeName || '未指派' }}</b></div>
        <div class="detail-item"><span>创建人</span><b>{{ task.creatorName || '-' }}</b></div>
        <div class="detail-item"><span>开始日期</span><b>{{ task.startDate || '-' }}</b></div>
        <div class="detail-item"><span>截止日期</span><b>{{ task.dueDate || '-' }}</b></div>
      </div>

      <div>
        <div class="tiny muted" style="margin-bottom: 6px">任务描述</div>
        <div class="desc-box">{{ task.description || '暂无描述' }}</div>
      </div>

      <div v-if="task.collaborators?.length" class="flex-center" style="flex-wrap: wrap">
        <span class="tiny muted">协作人：</span>
        <el-tag v-for="user in task.collaborators" :key="user.id" size="small" effect="plain">{{ user.nickname }}</el-tag>
      </div>

      <div class="flex-center">
        <el-button v-if="task.status === 'NOT_STARTED' || task.status === 'OVERDUE'" type="primary" @click="act('start')">启动任务</el-button>
        <el-button v-if="task.status === 'IN_PROGRESS' || task.status === 'OVERDUE'" type="success" @click="act('complete')">完成任务</el-button>
        <el-button v-if="task.status === 'DONE' || task.status === 'OVERDUE'" @click="act('archive')">归档</el-button>
      </div>

      <el-tabs v-model="tab">
        <el-tab-pane label="评论" name="comment">
          <div class="comment-list">
            <div v-for="item in comments" :key="item.id" class="comment-item">
              <div class="flex-between">
                <b class="comment-user">{{ item.userName || '成员' }}</b>
                <span class="tiny muted">{{ item.createdAt }}</span>
              </div>
              <div class="comment-content">{{ item.content }}</div>
            </div>
            <el-empty v-if="!comments.length" description="还没有评论" :image-size="60" />
          </div>
          <div class="comment-input">
            <el-input v-model="commentText" type="textarea" :rows="2" placeholder="补充进展、问题或说明" />
            <el-button type="primary" :disabled="!commentText.trim()" @click="addComment">发表评论</el-button>
          </div>
        </el-tab-pane>
        <el-tab-pane label="操作日志" name="log">
          <el-timeline v-if="logs.length" style="padding-left: 4px">
            <el-timeline-item v-for="log in logs" :key="log.id" :timestamp="log.createdAt" placement="top">
              <div class="log-title">{{ actionLabel(log.action) }}</div>
              <div class="tiny muted">
                {{ log.operatorName || '成员' }}
                <template v-if="log.fromStatus || log.toStatus">
                  · {{ statusLabel(log.fromStatus) }} → {{ statusLabel(log.toStatus) }}
                </template>
              </div>
              <div v-if="log.remark" class="tiny muted">{{ log.remark }}</div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无操作日志" :image-size="60" />
        </el-tab-pane>
      </el-tabs>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { tenantApi } from '@/api'
import StatusTag from './StatusTag.vue'

const props = defineProps<{ modelValue: boolean; taskId?: number }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void; (e: 'refresh'): void }>()

const task = ref<any>(null)
const comments = ref<any[]>([])
const logs = ref<any[]>([])
const loading = ref(false)
const tab = ref('comment')
const commentText = ref('')

const priorityLabel = (p: string) => ({ HIGH: '高优先级', MEDIUM: '中优先级', LOW: '低优先级' }[p] || '中优先级')
const statusLabel = (s: string) =>
  ({ NOT_STARTED: '未开始', IN_PROGRESS: '进行中', OVERDUE: '逾期', DONE: '结束', ARCHIVED: '归档' }[s] || s || '-')
const actionLabel = (a: string) =>
  ({ CREATE: '创建任务', UPDATE: '更新任务', ASSIGN: '指派任务', START: '启动任务', COMPLETE: '完成任务', ARCHIVE: '归档任务' }[a] || a)

const close = (value: boolean) => emit('update:modelValue', value)

const load = async () => {
  if (!props.taskId) return
  loading.value = true
  try {
    task.value = await tenantApi.taskDetail(props.taskId)
    const [commentData, logData] = await Promise.all([
      tenantApi.comments(props.taskId),
      tenantApi.logs(props.taskId)
    ])
    comments.value = commentData
    logs.value = logData
  } finally {
    loading.value = false
  }
}

const act = async (action: 'start' | 'complete' | 'archive') => {
  const api = action === 'start' ? tenantApi.startTask : action === 'complete' ? tenantApi.completeTask : tenantApi.archiveTask
  await api(task.value.id)
  ElMessage.success('操作成功')
  await load()
  emit('refresh')
}

const addComment = async () => {
  if (!commentText.value.trim()) return
  await tenantApi.addComment(task.value.id, { content: commentText.value.trim() })
  commentText.value = ''
  comments.value = await tenantApi.comments(task.value.id)
  emit('refresh')
}

watch(() => props.modelValue, (visible) => {
  if (visible) {
    tab.value = 'comment'
    commentText.value = ''
    task.value = null
    load()
  }
})
</script>

<style scoped>
.detail-title {
  font-size: 19px;
  font-weight: 750;
  line-height: 1.4;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.detail-item {
  background: #f8fafc;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--app-muted);
}
.detail-item b {
  color: #1e293b;
  font-size: 13px;
}
.desc-box {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
}
.comment-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 300px;
  overflow-y: auto;
}
.comment-item {
  background: #f8fafc;
  border-radius: 10px;
  padding: 10px 12px;
}
.comment-user {
  font-size: 13px;
}
.comment-content {
  font-size: 13px;
  line-height: 1.6;
  margin-top: 4px;
  white-space: pre-wrap;
}
.comment-input {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
}
.comment-input .el-button {
  align-self: flex-end;
}
.log-title {
  font-size: 13px;
  font-weight: 600;
}
</style>
