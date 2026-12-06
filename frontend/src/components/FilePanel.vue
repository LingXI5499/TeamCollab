<template>
  <div class="file-panel">
    <div class="folder-pane card">
      <div class="flex-between" style="margin-bottom: 10px">
        <div class="card-title" style="margin: 0">资料目录</div>
        <el-button size="small" @click="folderDialog = true">新建</el-button>
      </div>
      <div
        class="folder-item"
        :class="{ active: currentFolder === null }"
        @click="selectFolder(null)"
      >
        <el-icon><FolderOpened /></el-icon>
        全部文件
      </div>
      <div
        v-for="folder in folders"
        :key="folder.id"
        class="folder-item"
        :class="{ active: currentFolder === folder.id }"
        @click="selectFolder(folder.id)"
      >
        <el-icon><Folder /></el-icon>
        <span class="ellipsis">{{ folder.name }}</span>
      </div>
    </div>
    <div class="file-pane card">
      <div class="flex-between" style="margin-bottom: 14px">
        <div>
          <div class="card-title" style="margin: 0">项目资料</div>
          <div class="tiny muted">支持上传需求、设计、测试、验收等过程资料</div>
        </div>
        <el-upload :show-file-list="false" :http-request="handleUpload">
          <el-button type="primary">
            <el-icon style="margin-right: 4px"><Upload /></el-icon>
            上传文件
          </el-button>
        </el-upload>
      </div>
      <el-table v-loading="loading" :data="files" style="width: 100%">
        <el-table-column prop="name" label="文件名" min-width="220">
          <template #default="{ row }">
            <div class="flex-center">
              <el-icon color="#2563eb"><Document /></el-icon>
              <span class="ellipsis">{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatSize(row.size) }}</template>
        </el-table-column>
        <el-table-column prop="uploaderName" label="上传人" width="110" />
        <el-table-column prop="createdAt" label="上传时间" width="170" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="tenantApi.downloadFile(row.id, row.name)">下载</el-button>
            <el-button link type="danger" @click="removeFile(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !files.length" description="当前目录还没有文件" :image-size="80" />
    </div>

    <el-dialog v-model="folderDialog" title="新建文件夹" width="420px">
      <el-form label-width="80px">
        <el-form-item label="名称">
          <el-input v-model="folderName" placeholder="例如：需求文档" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="folderDialog = false">取消</el-button>
        <el-button type="primary" @click="createFolder">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const props = defineProps<{ projectId: number }>()

const folders = ref<any[]>([])
const files = ref<any[]>([])
const currentFolder = ref<number | null>(null)
const loading = ref(false)
const folderDialog = ref(false)
const folderName = ref('')

const loadFolders = async () => {
  folders.value = await tenantApi.folders(props.projectId)
}

const loadFiles = async () => {
  loading.value = true
  try {
    files.value = await tenantApi.files(props.projectId, currentFolder.value || undefined)
  } finally {
    loading.value = false
  }
}

const selectFolder = (id: number | null) => {
  currentFolder.value = id
  loadFiles()
}

const createFolder = async () => {
  if (!folderName.value.trim()) return
  await tenantApi.createFolder(props.projectId, {
    name: folderName.value.trim(),
    parentId: currentFolder.value
  })
  ElMessage.success('文件夹已创建')
  folderDialog.value = false
  folderName.value = ''
  await loadFolders()
}

const handleUpload = async (options: any) => {
  await tenantApi.uploadFile(props.projectId, currentFolder.value, options.file)
  ElMessage.success('文件已上传')
  await loadFiles()
}

const removeFile = async (row: any) => {
  await ElMessageBox.confirm(`确定删除文件「${row.name}」吗？`, '删除文件', { type: 'warning' })
  await tenantApi.deleteFile(row.id)
  ElMessage.success('已删除')
  await loadFiles()
}

const formatSize = (size: number) => {
  if (!size) return '0 B'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

watch(() => props.projectId, async () => {
  await loadFolders()
  await loadFiles()
})

onMounted(async () => {
  await loadFolders()
  await loadFiles()
})
</script>

<style scoped>
.file-panel {
  display: grid;
  grid-template-columns: 240px 1fr;
  gap: 16px;
}
.folder-pane {
  padding: 16px;
}
.folder-pane .card-title {
  font-size: 14px;
}
.folder-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 8px;
  font-size: 13.5px;
  cursor: pointer;
  color: #475569;
  margin-bottom: 4px;
}
.folder-item:hover {
  background: #f1f5f9;
}
.folder-item.active {
  background: #edf3ff;
  color: #1d4ed8;
  font-weight: 600;
}
.file-pane {
  padding: 18px;
}
@media (max-width: 900px) {
  .file-panel {
    grid-template-columns: 1fr;
  }
}
</style>
