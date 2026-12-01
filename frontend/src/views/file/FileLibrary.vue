<template>
  <div class="file-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">PROJECT FILES</div>
        <h1>项目文件</h1>
        <p>二进制直传对象存储，库里只存元数据；覆盖上传保留历史版本，同哈希命中即秒传。</p>
      </div>
      <div class="page-actions">
        <el-button :disabled="!projectId" @click="folderDialog = true">新建目录</el-button>
        <el-button type="primary" :disabled="!projectId" @click="uploadDialog = true">上传文件</el-button>
      </div>
    </div>

    <el-card v-if="!projectId" shadow="never" class="empty-card">
      <el-empty description="请从项目进入文件库">
        <div class="project-entry">
          <el-input v-model="projectInput" placeholder="临时入口：输入项目 ID（项目列表接口接入后移除）" style="width: 320px" />
          <el-button type="primary" @click="applyProject">进入</el-button>
        </div>
      </el-empty>
    </el-card>

    <div v-else class="file-shell">
      <!-- 左：目录树 -->
      <aside class="tree-side">
        <div class="tree-head">
          <b>目录</b>
          <el-button link size="small" @click="loadAll">刷新</el-button>
        </div>
        <el-tree
          :data="treeData"
          node-key="id"
          :props="{ label: 'folderName', children: 'children' }"
          :current-node-key="currentFolderId"
          highlight-current
          :expand-on-click-node="false"
          @node-click="onFolderClick"
        >
          <template #default="{ data }">
            <span class="tree-node">
              <span class="tree-label">{{ data.folderName }}</span>
              <span v-if="data.fileCount" class="tree-count">{{ data.fileCount }}</span>
            </span>
          </template>
        </el-tree>
      </aside>

      <!-- 右：文件列表 -->
      <section class="file-main">
        <div class="file-toolbar">
          <div class="crumb">
            <span class="crumb-item" @click="selectFolder('0')">根目录</span>
            <template v-for="(node, index) in breadcrumb" :key="node.id">
              <span class="sep">/</span>
              <span class="crumb-item" :class="{ last: index === breadcrumb.length - 1 }" @click="selectFolder(node.id)">
                {{ node.folderName }}
              </span>
            </template>
          </div>
          <el-input v-model="keyword" placeholder="搜索文件名" clearable size="small" style="width: 200px" />
        </div>

        <el-table v-loading="loading" :data="filteredFiles" border stripe size="default" style="width: 100%">
          <el-table-column label="文件名" min-width="240">
            <template #default="{ row }">
              <div class="file-name">
                <span class="ext">{{ row.fileExt }}</span>
                <span>{{ row.fileName }}</span>
                <el-tag v-if="row.versionNo > 1" size="small" type="info">v{{ row.versionNo }}</el-tag>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="110" align="right">
            <template #default="{ row }">{{ humanSize(row.fileSize) }}</template>
          </el-table-column>
          <el-table-column label="更新时间" width="170">
            <template #default="{ row }">{{ row.updateTime?.slice(0, 16) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="download(row)">下载</el-button>
              <el-button link type="primary" @click="preview(row)">预览</el-button>
              <el-button link type="primary" @click="openVersions(row)">版本</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-empty v-if="!loading && filteredFiles.length === 0" description="这个目录还没有文件" :image-size="70" />
      </section>
    </div>

    <!-- 新建目录 -->
    <el-dialog v-model="folderDialog" title="新建目录" width="420px">
      <el-form label-width="80px">
        <el-form-item label="上级目录">
          <span>{{ currentFolderName }}</span>
        </el-form-item>
        <el-form-item label="目录名" required>
          <el-input v-model="folderName" maxlength="128" placeholder="例如：需求文档" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="folderDialog = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createFolder">创建</el-button>
      </template>
    </el-dialog>

    <!-- 上传：秒传预检 → 取凭证 → PUT → 确认 -->
    <el-dialog v-model="uploadDialog" title="上传文件" width="520px" :close-on-click-modal="false">
      <el-alert
        type="info"
        :closable="false"
        class="tip"
        title="三种上传路径"
        description="≤20MB 单次 PUT；内容相同则秒传（不重复占空间）；分片上传待对象存储接入后开放。"
      />

      <el-form label-width="80px">
        <el-form-item label="目标目录">
          <span>{{ currentFolderName }}</span>
        </el-form-item>
        <el-form-item label="选择文件">
          <input ref="fileInput" type="file" @change="onFilePicked" />
        </el-form-item>
      </el-form>

      <div v-if="picked" class="upload-state">
        <div class="state-row"><span>文件名</span><b>{{ picked.name }}</b></div>
        <div class="state-row"><span>大小</span><b>{{ humanSize(picked.size) }}</b></div>
        <div class="state-row"><span>SHA-256</span><b class="hash">{{ hashPreview }}</b></div>
        <div class="state-row">
          <span>进度</span>
          <el-progress :percentage="progress" :status="progressStatus" style="flex: 1" />
        </div>
        <div class="state-msg">{{ stateMessage }}</div>
      </div>

      <template #footer>
        <el-button @click="uploadDialog = false">关闭</el-button>
        <el-button type="primary" :loading="uploading" :disabled="!picked" @click="startUpload">
          开始上传
        </el-button>
      </template>
    </el-dialog>

    <!-- 版本抽屉 -->
    <el-drawer v-model="versionVisible" :title="`版本历史 · ${versionFile?.fileName || ''}`" size="460px">
      <el-table :data="versions" border size="small">
        <el-table-column label="版本" width="70">
          <template #default="{ row }">v{{ row.versionNo }}</template>
        </el-table-column>
        <el-table-column label="大小" width="100" align="right">
          <template #default="{ row }">{{ humanSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="上传时间" min-width="150">
          <template #default="{ row }">{{ row.createTime?.slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button link type="primary" @click="downloadVersion(row)">下载</el-button>
            <el-button link type="warning" @click="rollback(row)">回滚</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fileApi, type FileVO, type FileVersionVO, type FolderVO } from '@/api/file'
import { HttpError } from '@/api/http'

/**
 * 项目文件库：目录树 + 文件表 + 三步直传。
 *
 * 上传为什么这么复杂：后端只签凭证，二进制不经过业务接口。
 * 所以前端要自己做 哈希 → 秒传预检 → 取凭证 → PUT → 确认 五步，
 * 少一步就会出现"文件在存储里但库里没有记录"的孤儿文件。
 */
interface TreeNode extends FolderVO {
  children?: TreeNode[]
}

const projectId = ref<string>((localStorage.getItem('tc.lastProjectId') || ''))
const projectInput = ref('')

const loading = ref(false)
const folders = ref<FolderVO[]>([])
const files = ref<FileVO[]>([])
const currentFolderId = ref('0')
const keyword = ref('')

const folderDialog = ref(false)
const folderName = ref('')
const creating = ref(false)

const uploadDialog = ref(false)
const fileInput = ref<HTMLInputElement>()
const picked = ref<File | null>(null)
const fileHash = ref('')
const uploading = ref(false)
const progress = ref(0)
const stateMessage = ref('')

const versionVisible = ref(false)
const versionFile = ref<FileVO | null>(null)
const versions = ref<FileVersionVO[]>([])

const progressStatus = computed(() => {
  if (progress.value === 100) return 'success'
  if (progress.value === 0 && stateMessage.value.includes('失败')) return 'exception'
  return undefined
})

const hashPreview = computed(() =>
  fileHash.value ? `${fileHash.value.slice(0, 12)}…${fileHash.value.slice(-8)}` : '计算中…'
)

// 扁平目录转树：后端一次返回全量，前端组树比递归请求快得多
const treeData = computed<TreeNode[]>(() => {
  const nodes = new Map<string, TreeNode>()
  folders.value.forEach((f) => nodes.set(f.id, { ...f, children: [] }))
  const roots: TreeNode[] = []
  nodes.forEach((node) => {
    if (node.parentId === '0' || !nodes.has(node.parentId)) {
      roots.push(node)
    } else {
      nodes.get(node.parentId)!.children!.push(node)
    }
  })
  return roots
})

const breadcrumb = computed(() => {
  const path: FolderVO[] = []
  let cursor = folders.value.find((f) => f.id === currentFolderId.value)
  let guard = 0
  while (cursor && guard++ < 20) {
    path.unshift(cursor)
    cursor = folders.value.find((f) => f.id === cursor!.parentId)
  }
  return path
})

const currentFolderName = computed(() =>
  currentFolderId.value === '0' ? '根目录' : breadcrumb.value[breadcrumb.value.length - 1]?.folderName || '根目录'
)

const filteredFiles = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return files.value
  return files.value.filter((f) => f.fileName.includes(kw))
})

function applyProject() {
  const value = projectInput.value.trim()
  if (!value) {
    ElMessage.warning('请输入项目 ID')
    return
  }
  projectId.value = value
  localStorage.setItem('tc.lastProjectId', value)
  void loadAll()
}

async function loadAll() {
  if (!projectId.value) return
  loading.value = true
  try {
    const [folderList, fileList] = await Promise.all([
      fileApi.folders(projectId.value),
      fileApi.files(projectId.value, currentFolderId.value)
    ])
    folders.value = folderList
    files.value = fileList
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function onFolderClick(node: TreeNode) {
  selectFolder(node.id)
}

async function selectFolder(folderId: string) {
  currentFolderId.value = folderId
  try {
    files.value = await fileApi.files(projectId.value, folderId)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function createFolder() {
  if (!folderName.value.trim()) {
    ElMessage.warning('目录名不能为空')
    return
  }
  creating.value = true
  try {
    await fileApi.createFolder(projectId.value, {
      parentId: currentFolderId.value,
      folderName: folderName.value.trim()
    })
    ElMessage.success('目录已创建')
    folderDialog.value = false
    folderName.value = ''
    await loadAll()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    creating.value = false
  }
}

async function onFilePicked(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  picked.value = file
  progress.value = 0
  stateMessage.value = '正在计算文件指纹…'
  try {
    fileHash.value = await sha256(file)
    stateMessage.value = '指纹计算完成，可以开始上传'
  } catch {
    fileHash.value = ''
    stateMessage.value = '指纹计算失败（需要 https 或 localhost 环境）'
  }
}

async function startUpload() {
  if (!picked.value || !fileHash.value) return
  uploading.value = true
  progress.value = 5
  try {
    // 1) 秒传预检：命中就直接有记录，0 字节传输
    stateMessage.value = '检查是否可以秒传…'
    const check = await fileApi.checkHash({
      projectId: projectId.value,
      folderId: currentFolderId.value,
      fileName: picked.value.name,
      fileHash: fileHash.value,
      fileSize: picked.value.size,
      mimeType: picked.value.type
    })
    if (check.hit) {
      progress.value = 100
      stateMessage.value = '秒传成功：项目内已有相同内容'
      ElMessage.success('已秒传')
      await selectFolder(currentFolderId.value)
      return
    }

    // 2) 取直传凭证
    stateMessage.value = '获取上传凭证…'
    progress.value = 20
    const ticket = await fileApi.uploadTicket(projectId.value, currentFolderId.value, picked.value.name)

    // 3) 直传二进制（用原生 fetch：凭证地址不在 /api 业务前缀下，也不该带业务头）
    stateMessage.value = '正在上传…'
    progress.value = 45
    const resp = await fetch(ticket.uploadUrl, {
      method: ticket.method || 'PUT',
      body: picked.value,
      headers: { 'Content-Type': 'application/octet-stream' }
    })
    if (!resp.ok) {
      throw new Error(`上传失败（HTTP ${resp.status}）`)
    }

    // 4) 落元数据：这一步失败会出现"存储有对象、库里没记录"，所以必须成功才算完成
    stateMessage.value = '写入文件记录…'
    progress.value = 85
    await fileApi.confirmUpload({
      projectId: projectId.value,
      folderId: currentFolderId.value,
      fileName: picked.value.name,
      fileSize: picked.value.size,
      fileHash: fileHash.value,
      mimeType: picked.value.type,
      storageKey: ticket.key
    })

    progress.value = 100
    stateMessage.value = '上传完成'
    ElMessage.success('上传成功')
    await selectFolder(currentFolderId.value)
    await loadAll()
  } catch (e) {
    progress.value = 0
    stateMessage.value = `上传失败：${(e as HttpError).message || (e as Error).message}`
    ElMessage.error(stateMessage.value)
  } finally {
    uploading.value = false
  }
}

async function download(row: FileVO) {
  try {
    const { url } = await fileApi.downloadUrl(row.id)
    window.open(url, '_blank')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function preview(row: FileVO) {
  try {
    const result = await fileApi.previewUrl(row.id)
    if (result.url) {
      window.open(result.url, '_blank')
    } else {
      ElMessage.info(result.message || '该文件暂不支持在线预览')
    }
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function openVersions(row: FileVO) {
  versionFile.value = row
  versionVisible.value = true
  try {
    versions.value = await fileApi.versions(row.id)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function downloadVersion(row: FileVersionVO) {
  if (!versionFile.value) return
  try {
    const { url } = await fileApi.downloadUrl(versionFile.value.id, row.versionNo)
    window.open(url, '_blank')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function rollback(row: FileVersionVO) {
  if (!versionFile.value) return
  try {
    await ElMessageBox.confirm(
      `回滚到 v${row.versionNo}？当前版本会保留在历史里，可再回滚回来。`,
      '回滚版本',
      { type: 'warning' }
    )
    await fileApi.rollback(versionFile.value.id, row.versionNo)
    ElMessage.success('已回滚')
    versionVisible.value = false
    await selectFolder(currentFolderId.value)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

async function remove(row: FileVO) {
  try {
    await ElMessageBox.confirm(`删除「${row.fileName}」？历史版本仍会保留，可联系客服恢复。`, '删除文件', {
      type: 'warning'
    })
    await fileApi.remove(row.id)
    ElMessage.success('已删除')
    await selectFolder(currentFolderId.value)
    await loadAll()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

function humanSize(bytes: number): string {
  if (!bytes) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let value = bytes
  let index = 0
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024
    index += 1
  }
  return `${value.toFixed(value >= 10 || index === 0 ? 0 : 1)} ${units[index]}`
}

// 内容指纹：用于秒传与去重。crypto.subtle 只在安全上下文可用（https / localhost）
async function sha256(file: File): Promise<string> {
  const buffer = await file.arrayBuffer()
  const digest = await crypto.subtle.digest('SHA-256', buffer)
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('')
}

onMounted(loadAll)
</script>

<style scoped>
.file-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  height: 100%;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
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
.empty-card {
  padding: 40px 0;
}
.project-entry {
  display: flex;
  gap: 8px;
  justify-content: center;
}
.file-shell {
  display: grid;
  grid-template-columns: 240px 1fr;
  gap: 14px;
  min-height: 520px;
}
.tree-side {
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  padding: 10px;
  overflow: auto;
}
.tree-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  font-size: 13px;
}
.tree-node {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}
.tree-count {
  font-size: 11px;
  color: var(--tc-text-muted);
  background: var(--tc-bg);
  border-radius: 8px;
  padding: 0 6px;
}
.file-main {
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  padding: 12px;
}
.file-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.crumb {
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.crumb-item {
  cursor: pointer;
}
.crumb-item.last {
  color: var(--tc-text);
  font-weight: 600;
  cursor: default;
}
.sep {
  margin: 0 6px;
  color: var(--tc-text-muted);
}
.file-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}
.ext {
  font-size: 10px;
  text-transform: uppercase;
  background: var(--tc-primary-soft);
  color: var(--tc-primary);
  border-radius: 4px;
  padding: 1px 5px;
}
.tip {
  margin-bottom: 14px;
}
.upload-state {
  border-top: 1px dashed var(--tc-border);
  padding-top: 12px;
  font-size: 12px;
}
.state-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.state-row > span {
  width: 70px;
  color: var(--tc-text-muted);
}
.state-row > b {
  font-weight: 500;
  color: var(--tc-text);
  word-break: break-all;
}
.state-row .hash {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 11px;
}
.state-msg {
  color: var(--tc-text-secondary);
}
</style>
