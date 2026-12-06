<template>
  <div class="summary-panel">
    <div class="flex-between" style="margin-bottom: 14px">
      <div>
        <div class="card-title" style="margin: 0">过程性资料总结</div>
        <div class="tiny muted">沉淀项目过程、决策与复盘</div>
      </div>
      <el-button type="primary" @click="openCreate">写总结</el-button>
    </div>
    <div v-loading="loading" class="summary-list">
      <div v-for="item in summaries" :key="item.id" class="summary-card card">
        <div class="flex-between">
          <div class="summary-title">{{ item.title }}</div>
          <div class="flex-center tiny muted">
            <span>{{ item.authorName || '成员' }}</span>
            <span>{{ item.createdAt }}</span>
          </div>
        </div>
        <div class="summary-content">{{ item.content }}</div>
        <div class="summary-actions">
          <el-button link type="primary" @click="openEdit(item)">编辑</el-button>
          <el-button link type="danger" @click="remove(item)">删除</el-button>
        </div>
      </div>
      <el-empty v-if="!loading && !summaries.length" description="还没有过程总结" :image-size="80" />
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑总结' : '写总结'" width="640px">
      <el-form label-position="top">
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="例如：11 月迭代复盘" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="10" placeholder="记录过程、结论、风险与下一步计划" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const props = defineProps<{ projectId: number }>()

const summaries = ref<any[]>([])
const loading = ref(false)
const dialog = ref(false)
const form = reactive<any>({ id: null, title: '', content: '' })

const load = async () => {
  loading.value = true
  try {
    summaries.value = await tenantApi.summaries(props.projectId)
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  form.id = null
  form.title = ''
  form.content = ''
  dialog.value = true
}

const openEdit = (item: any) => {
  form.id = item.id
  form.title = item.title
  form.content = item.content
  dialog.value = true
}

const save = async () => {
  if (!form.title.trim()) {
    ElMessage.warning('请填写标题')
    return
  }
  if (form.id) {
    await tenantApi.updateSummary(form.id, { title: form.title, content: form.content })
  } else {
    await tenantApi.createSummary(props.projectId, { title: form.title, content: form.content })
  }
  ElMessage.success('已保存')
  dialog.value = false
  await load()
}

const remove = async (item: any) => {
  await ElMessageBox.confirm(`确定删除「${item.title}」吗？`, '删除总结', { type: 'warning' })
  await tenantApi.deleteSummary(item.id)
  ElMessage.success('已删除')
  await load()
}

watch(() => props.projectId, load)
onMounted(load)
</script>

<style scoped>
.summary-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.summary-card {
  padding: 16px 18px;
}
.summary-title {
  font-weight: 650;
  font-size: 15px;
}
.summary-content {
  margin-top: 10px;
  font-size: 13.5px;
  line-height: 1.7;
  color: #334155;
  white-space: pre-wrap;
}
.summary-actions {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}
</style>
