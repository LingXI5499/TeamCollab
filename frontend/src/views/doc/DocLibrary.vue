<template>
  <div class="doc-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">KNOWLEDGE BASE</div>
        <h1>协作文档</h1>
        <p>块结构为准，多人同时编辑由 CRDT 合并；发布才落历史版本，草稿自动保存。</p>
      </div>
      <div class="page-actions">
        <el-tag :type="collabConnected ? 'success' : 'info'" size="small">
          {{ collabConnected ? '协同已连接' : '协同未连接' }}
        </el-tag>
        <el-button :disabled="!projectId" @click="openCreate">新建文档</el-button>
        <el-button :disabled="!projectId" @click="exportAll">导出文档库</el-button>
      </div>
    </div>

    <el-card v-if="!projectId" shadow="never" class="empty-card">
      <el-empty description="请从项目进入文档库">
        <div class="project-entry">
          <el-input v-model="projectInput" placeholder="临时入口：输入项目 ID（项目列表接口接入后移除）" style="width: 320px" />
          <el-button type="primary" @click="applyProject">进入</el-button>
        </div>
      </el-empty>
    </el-card>

    <div v-else class="doc-shell">
      <!-- 左：文档树 -->
      <aside class="tree-side">
        <div class="tree-head">
          <el-input v-model="keyword" placeholder="搜索文档" size="small" clearable @keyup.enter="doSearch" />
          <el-button link size="small" @click="loadTree">刷新</el-button>
        </div>

        <div v-if="searchResults.length" class="search-result">
          <div class="result-title">搜索结果（{{ searchResults.length }}）</div>
          <div v-for="item in searchResults" :key="item.id" class="result-item" @click="openDoc(item.id)">
            <div class="result-name">{{ item.title }}</div>
            <div class="result-hl" v-html="item.highlight" />
          </div>
        </div>

        <el-tree
          v-else
          :data="treeData"
          node-key="id"
          :props="{ label: 'title', children: 'children' }"
          :current-node-key="currentDocId"
          highlight-current
          :expand-on-click-node="false"
          default-expand-all
          @node-click="(node: TreeNode) => openDoc(node.id)"
        >
          <template #default="{ data }">
            <span class="tree-node">
              <span class="tree-label">{{ data.title }}</span>
              <el-tag v-if="data.status === 'DRAFT'" size="small" type="info">草稿</el-tag>
            </span>
          </template>
        </el-tree>
      </aside>

      <!-- 右：编辑器 -->
      <section v-if="currentDocId" class="editor-side">
        <header class="editor-head">
          <div class="title-block">
            <h2>{{ detail?.title || '加载中…' }}</h2>
            <div class="meta">
              <el-tag size="small" :type="detail?.status === 'PUBLISHED' ? 'success' : 'info'">
                {{ detail?.status === 'PUBLISHED' ? '已发布' : '草稿' }}
              </el-tag>
              <span class="muted">v{{ detail?.versionNo }}</span>
              <span class="muted">{{ saveState }}</span>
            </div>
          </div>
          <div class="head-actions">
            <el-badge :value="detail?.openComments || 0" :hidden="!detail?.openComments">
              <el-button size="small" @click="commentVisible = true">评论</el-button>
            </el-badge>
            <el-button size="small" @click="openVersions">历史版本</el-button>
            <el-button size="small" type="primary" @click="publish">发布</el-button>
          </div>
        </header>

        <!-- 工具栏：只放最常用的几个，Tiptap 的能力远比这多 -->
        <div v-if="editor" class="toolbar">
          <el-button-group>
            <el-button size="small" :type="editor.isActive('bold') ? 'primary' : 'default'" @click="editor.chain().focus().toggleBold().run()">B</el-button>
            <el-button size="small" :type="editor.isActive('italic') ? 'primary' : 'default'" @click="editor.chain().focus().toggleItalic().run()"><i>I</i></el-button>
            <el-button size="small" :type="editor.isActive('code') ? 'primary' : 'default'" @click="editor.chain().focus().toggleCode().run()">`</el-button>
          </el-button-group>
          <el-button-group>
            <el-button size="small" :type="editor.isActive('heading', { level: 1 }) ? 'primary' : 'default'" @click="editor.chain().focus().toggleHeading({ level: 1 }).run()">H1</el-button>
            <el-button size="small" :type="editor.isActive('heading', { level: 2 }) ? 'primary' : 'default'" @click="editor.chain().focus().toggleHeading({ level: 2 }).run()">H2</el-button>
          </el-button-group>
          <el-button-group>
            <el-button size="small" :type="editor.isActive('bulletList') ? 'primary' : 'default'" @click="editor.chain().focus().toggleBulletList().run()">• 列表</el-button>
            <el-button size="small" :type="editor.isActive('orderedList') ? 'primary' : 'default'" @click="editor.chain().focus().toggleOrderedList().run()">1. 列表</el-button>
            <el-button size="small" :type="editor.isActive('blockquote') ? 'primary' : 'default'" @click="editor.chain().focus().toggleBlockquote().run()">引用</el-button>
            <el-button size="small" :type="editor.isActive('codeBlock') ? 'primary' : 'default'" @click="editor.chain().focus().toggleCodeBlock().run()">代码块</el-button>
          </el-button-group>
          <el-button-group>
            <el-button size="small" @click="editor.chain().focus().undo().run()">撤销</el-button>
            <el-button size="small" @click="editor.chain().focus().redo().run()">重做</el-button>
          </el-button-group>
        </div>

        <div ref="editorEl" class="editor-body" />
      </section>

      <section v-else class="editor-side empty-editor">
        <el-empty description="选择左侧文档开始编辑，或新建一篇" />
      </section>
    </div>

    <!-- 新建文档 -->
    <el-dialog v-model="createVisible" title="新建文档" width="420px">
      <el-form label-width="70px">
        <el-form-item label="标题" required>
          <el-input v-model="newTitle" maxlength="200" placeholder="例如：验收标准" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createDoc">创建</el-button>
      </template>
    </el-dialog>

    <!-- 版本 -->
    <el-drawer v-model="versionVisible" title="历史版本" size="520px">
      <el-table :data="versions" border size="small">
        <el-table-column label="版本" width="70">
          <template #default="{ row }">v{{ row.versionNo }}</template>
        </el-table-column>
        <el-table-column prop="changeNote" label="变更说明" min-width="160" show-overflow-tooltip />
        <el-table-column label="时间" width="150">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDiff(row)">对比</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="diffLines.length" class="diff">
        <div class="diff-title">与上一版本的差异</div>
        <pre class="diff-body"><code>{{ diffLines.join('\n') }}</code></pre>
      </div>
    </el-drawer>

    <!-- 评论 -->
    <el-drawer v-model="commentVisible" title="文档评论" size="420px">
      <div class="comment-list">
        <div v-for="item in comments" :key="item.id" class="comment" :class="{ resolved: item.resolved === 1 }">
          <div class="c-top">
            <span class="c-author">成员·{{ item.authorId?.slice(-4) }}</span>
            <span class="muted">{{ item.createTime?.replace('T', ' ').slice(0, 16) }}</span>
            <el-button link size="small" @click="toggleResolve(item)">
              {{ item.resolved === 1 ? '重新打开' : '标记解决' }}
            </el-button>
          </div>
          <div class="c-content">{{ item.content }}</div>
        </div>
        <el-empty v-if="comments.length === 0" description="还没有评论" :image-size="60" />
      </div>

      <div class="comment-input">
        <el-input v-model="commentDraft" type="textarea" :rows="3" maxlength="1000" placeholder="针对整篇文档的评论…" />
        <el-button type="primary" :loading="commenting" class="c-send" @click="addComment">发表</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, shallowRef } from 'vue'
import { ElMessage } from 'element-plus'
import StarterKit from '@tiptap/starter-kit'
import { Editor } from '@tiptap/vue-3'
import Collaboration from '@tiptap/extension-collaboration'
import { getSchema } from '@tiptap/core'
import { prosemirrorJSONToYDoc } from 'y-prosemirror'
import * as Y from 'yjs'
import { docApi, type DocCommentVO, type DocDetailVO, type DocTreeVO, type DocVersionVO } from '@/api/doc'
import { exportApi } from '@/api/audit'
import { HttpError } from '@/api/http'
import { useYjsDoc } from '@/composables/useYjsDoc'

/**
 * 协作文档库：左侧文档树 + 右侧块编辑器。
 *
 * 编辑器为什么用 Tiptap + Yjs：
 *   后端存的是 ProseMirror 块结构（content_json），Tiptap 就是它的 Vue 封装；
 *   多人同时编辑靠 Yjs 的 CRDT 合并，服务端只做二进制中继（见 /ws/docs）。
 *
 * 三条不要改坏的规则：
 *   1. Collaboration 扩展会和 history 冲突：StarterKit 必须关掉 history
 *   2. 初始内容用 prosemirrorJSONToYDoc 灌进 Y.Doc，**不要**给 editor 传 content
 *      （传了会出现两份内容叠加）
 *   3. 自动保存遇到 409 要重取版本再存一次：两边都收敛到同一份 CRDT 内容，重试是安全的
 */
interface TreeNode extends DocTreeVO {
  children?: TreeNode[]
}

const projectId = ref(localStorage.getItem('tc.lastProjectId') || '')
const projectInput = ref('')

const docs = ref<DocTreeVO[]>([])
const currentDocId = ref('')
const detail = ref<DocDetailVO | null>(null)
const keyword = ref('')
const searchResults = ref<Array<{ id: string; title: string; highlight: string }>>([])

const editorEl = ref<HTMLElement>()
const editor = shallowRef<Editor>()
const version = ref(1)
const saveState = ref('')
let saveTimer: number | undefined

const createVisible = ref(false)
const newTitle = ref('')
const creating = ref(false)

const versionVisible = ref(false)
const versions = ref<DocVersionVO[]>([])
const diffLines = ref<string[]>([])

const commentVisible = ref(false)
const comments = ref<DocCommentVO[]>([])
const commentDraft = ref('')
const commenting = ref(false)

// 一个 composable 管一篇文档的连接：open(docId, seed) 会换新的 Y.Doc 并建连
const { ydoc, connected: collabConnected, open: openCollab } = useYjsDoc()

const treeData = computed<TreeNode[]>(() => {
  const nodes = new Map<string, TreeNode>()
  docs.value.forEach((d) => nodes.set(d.id, { ...d, children: [] }))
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

function applyProject() {
  const value = projectInput.value.trim()
  if (!value) {
    ElMessage.warning('请输入项目 ID')
    return
  }
  projectId.value = value
  localStorage.setItem('tc.lastProjectId', value)
  void loadTree()
}

async function loadTree() {
  if (!projectId.value) return
  try {
    docs.value = await docApi.tree(projectId.value)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function doSearch() {
  const kw = keyword.value.trim()
  if (!kw) {
    // 清空关键词就回到文档树视图（模板里按 searchResults 是否为空切换）
    searchResults.value = []
    return
  }
  try {
    searchResults.value = await docApi.search(projectId.value, kw)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function openDoc(docId: string) {
  if (currentDocId.value === docId) return
  destroyEditor()
  currentDocId.value = docId
  detail.value = null
  try {
    const data = await docApi.detail(docId)
    detail.value = data
    version.value = data.versionNo
    await nextTick()
    mountEditor(data)
    void loadComments()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

function mountEditor(data: DocDetailVO) {
  // 换文档 = 换一个 Y.Doc：先按 REST 内容灌种子，再建连接，最后挂编辑器。
  // 顺序不能反：先建编辑器会读到空的 fragment，内容会被后来的 applyUpdate 冲掉。
  openCollab(data.id, (doc) => seedYDoc(doc, data))

  editor.value = new Editor({
    element: editorEl.value!,
    extensions: [
      // 必须关掉 history：Collaboration 自带撤销栈，两个同时开会导致撤销错乱
      StarterKit.configure({ history: false }),
      Collaboration.configure({ document: ydoc.value })
    ],
    editorProps: {
      attributes: { class: 'tiptap-content' }
    },
    onUpdate: () => scheduleSave()
  })
}

// 把 REST 内容灌进空的 Y.Doc；已有内容（别人已经在编辑）就不覆盖
function seedYDoc(doc: Y.Doc, data: DocDetailVO) {
  if (doc.getXmlFragment('default').length > 0) return
  if (!data.contentJson) return
  try {
    const schema = getSchema([StarterKit])
    const seed = prosemirrorJSONToYDoc(schema, data.contentJson as never, 'default')
    Y.applyUpdate(doc, Y.encodeStateAsUpdate(seed))
  } catch {
    // 内容不是合法块结构（历史脏数据）：留空文档，不阻断打开
    ElMessage.warning('文档内容无法解析，已按空文档打开')
  }
}

function destroyEditor() {
  if (saveTimer) {
    window.clearTimeout(saveTimer)
    saveTimer = undefined
  }
  editor.value?.destroy()
  editor.value = undefined
}

// 2 秒防抖：连续输入不逐字打接口，但也不能只在失焦时存（协作场景没有明确失焦）
function scheduleSave() {
  saveState.value = '编辑中…'
  if (saveTimer) window.clearTimeout(saveTimer)
  saveTimer = window.setTimeout(() => void saveNow(), 2000)
}

async function saveNow() {
  if (!editor.value || !detail.value) return
  const json = editor.value.getJSON()
  try {
    const result = await docApi.save(detail.value.id, { contentJson: json, version: version.value })
    version.value = result.version
    detail.value.versionNo = result.version
    saveState.value = '已保存'
  } catch (e) {
    const err = e as HttpError
    if (err.code === 409) {
      // 别人先保存了一步：重取版本再存。两边内容已由 CRDT 收敛，覆盖是安全的
      try {
        const fresh = await docApi.detail(detail.value.id)
        version.value = fresh.versionNo
        const retry = await docApi.save(detail.value.id, { contentJson: json, version: version.value })
        version.value = retry.version
        saveState.value = '已保存（合并他人修改）'
        return
      } catch (retryError) {
        ElMessage.error((retryError as HttpError).message)
        return
      }
    }
    saveState.value = '保存失败'
    ElMessage.error(err.message)
  }
}

async function publish() {
  if (!detail.value) return
  try {
    await saveNow()
    const result = await docApi.publish(detail.value.id, `发布 v${(detail.value.versionNo || 1) + 1}`)
    ElMessage.success(`已发布 v${result.versionNo}`)
    detail.value.status = 'PUBLISHED'
    detail.value.versionNo = result.versionNo
    version.value = result.versionNo
    await loadTree()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

function openCreate() {
  newTitle.value = ''
  createVisible.value = true
}

async function createDoc() {
  if (!newTitle.value.trim()) {
    ElMessage.warning('标题不能为空')
    return
  }
  creating.value = true
  try {
    const created = await docApi.create(projectId.value, { title: newTitle.value.trim() })
    createVisible.value = false
    await loadTree()
    await openDoc(created.id)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    creating.value = false
  }
}

async function openVersions() {
  if (!detail.value) return
  versionVisible.value = true
  diffLines.value = []
  try {
    versions.value = await docApi.versions(detail.value.id, { limit: 20 })
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function showDiff(row: DocVersionVO) {
  if (!detail.value || row.versionNo <= 1) {
    ElMessage.info('首个版本没有可对比的上一版')
    return
  }
  try {
    const result = await docApi.versions(detail.value.id, { from: row.versionNo - 1, to: row.versionNo })
    diffLines.value = result[0]?.diff || []
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function loadComments() {
  if (!detail.value) return
  try {
    comments.value = await docApi.comments(detail.value.id)
  } catch {
    // 评论拉取失败不影响编辑
  }
}

async function addComment() {
  if (!detail.value || !commentDraft.value.trim()) return
  commenting.value = true
  try {
    await docApi.addComment(detail.value.id, { content: commentDraft.value.trim() })
    commentDraft.value = ''
    await loadComments()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    commenting.value = false
  }
}

async function toggleResolve(item: DocCommentVO) {
  if (!detail.value) return
  try {
    await docApi.resolveComment(detail.value.id, item.id, item.resolved !== 1)
    await loadComments()
    const fresh = await docApi.detail(detail.value.id)
    if (detail.value) detail.value.openComments = fresh.openComments
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function exportAll() {
  try {
    await saveNow()
    const task = await exportApi.create({ exportType: 'WIKI_PACKAGE', format: 'ZIP', bizId: projectId.value })
    ElMessage.success(`导出任务 ${task.taskNo} 已提交，完成后在导出中心下载`)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(() => {
  if (projectId.value) void loadTree()
})
</script>

<style scoped>
.doc-page {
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
.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.empty-card {
  padding: 40px 0;
}
.project-entry {
  display: flex;
  gap: 8px;
  justify-content: center;
}
.doc-shell {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 14px;
  height: calc(100vh - 210px);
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
  gap: 6px;
  margin-bottom: 8px;
}
.tree-node {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}
.tree-label {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.search-result {
  font-size: 13px;
}
.result-title {
  color: var(--tc-text-muted);
  font-size: 12px;
  margin-bottom: 6px;
}
.result-item {
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
}
.result-item:hover {
  background: var(--tc-bg);
}
.result-name {
  font-weight: 600;
  color: var(--tc-text);
}
.result-hl {
  font-size: 12px;
  color: var(--tc-text-secondary);
  margin-top: 2px;
}
.editor-side {
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.empty-editor {
  align-items: center;
  justify-content: center;
}
.editor-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 14px 18px 10px;
  border-bottom: 1px solid var(--tc-border);
}
.title-block h2 {
  margin: 0 0 6px;
  font-size: 18px;
  color: var(--tc-text);
}
.meta {
  display: flex;
  align-items: center;
  gap: 10px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 18px;
  border-bottom: 1px solid var(--tc-border);
  flex-wrap: wrap;
}
.editor-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 24px 60px;
  min-height: 0;
}
:deep(.tiptap-content) {
  outline: none;
  min-height: 320px;
  font-size: 14px;
  line-height: 1.8;
  color: var(--tc-text);
}
:deep(.tiptap-content h1) {
  font-size: 24px;
  margin: 18px 0 10px;
}
:deep(.tiptap-content h2) {
  font-size: 19px;
  margin: 16px 0 8px;
}
:deep(.tiptap-content p) {
  margin: 8px 0;
}
:deep(.tiptap-content ul),
:deep(.tiptap-content ol) {
  padding-left: 22px;
}
:deep(.tiptap-content blockquote) {
  border-left: 3px solid var(--tc-border);
  margin: 10px 0;
  padding-left: 12px;
  color: var(--tc-text-secondary);
}
:deep(.tiptap-content pre) {
  background: #0f172a;
  color: #e2e8f0;
  border-radius: 8px;
  padding: 12px 14px;
  overflow-x: auto;
  font-size: 12px;
}
:deep(.tiptap-content code) {
  background: var(--tc-bg);
  border-radius: 4px;
  padding: 1px 4px;
  font-size: 12px;
}
.diff {
  margin-top: 16px;
}
.diff-title {
  font-size: 12px;
  color: var(--tc-text-muted);
  margin-bottom: 6px;
}
.diff-body {
  background: var(--tc-bg);
  border-radius: 8px;
  padding: 10px;
  font-size: 12px;
  max-height: 300px;
  overflow: auto;
}
.comment-list {
  max-height: 60vh;
  overflow-y: auto;
}
.comment {
  border-bottom: 1px solid var(--tc-border);
  padding: 10px 0;
}
.comment.resolved {
  opacity: 0.55;
}
.c-top {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.c-author {
  font-size: 12px;
  font-weight: 600;
  color: var(--tc-text);
}
.c-content {
  font-size: 13px;
  line-height: 1.7;
  color: var(--tc-text-secondary);
  white-space: pre-wrap;
}
.comment-input {
  margin-top: 14px;
}
.c-send {
  margin-top: 8px;
  float: right;
}
</style>
