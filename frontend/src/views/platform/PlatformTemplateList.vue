<template>
  <div class="template-page">
    <div class="page-head">
      <div>
        <p class="eyebrow">PLATFORM / TEMPLATES</p>
        <h1>项目模板</h1>
        <p>平台维护阶段骨架与默认角色；团队端只能选用已发布版本，项目内裁剪不影响模板。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="mini-kpis">
      <div class="mini-kpi"><b class="fig">{{ total }}</b><span>模板版本</span></div>
      <div class="mini-kpi"><b class="fig">{{ publishedCount }}</b><span>已发布</span></div>
      <div class="mini-kpi"><b class="fig">{{ draftCount }}</b><span>草稿待发布</span></div>
      <div class="mini-kpi"><b class="fig">{{ codeCount }}</b><span>模板类型</span></div>
    </div>

    <section class="table-card">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索模板名称或编码"
          clearable
          style="width: 240px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-select v-model="query.publishStatus" placeholder="全部状态" clearable style="width: 140px" @change="reload">
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已下架" value="OFFLINE" />
        </el-select>
        <el-button @click="reload">查询</el-button>
        <span class="toolbar-note">发布新版本后旧版本自动下线，团队新建项目只拿最新已发布版</span>
      </div>

      <AppTable
        :data="rows"
        :total="total"
        v-model:page="page"
        v-model:size="size"
        :loading="loading"
        @update:page="load"
        @update:size="load"
      >
        <el-table-column label="模板" min-width="220">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="avatar">{{ row.tmplName.slice(0, 1) }}</span>
              <div>
                <b>{{ row.tmplName }}</b>
                <small class="mono">{{ row.tmplCode }} · v{{ row.version }}</small>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="发布状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.publishStatus)">{{ statusLabel(row.publishStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="阶段骨架" min-width="260">
          <template #default="{ row }">
            <div v-if="phasesOf(row).length" class="phase-line">
              <span v-for="(phase, index) in phasesOf(row)" :key="phase" class="phase-chip">
                <i>{{ String(index + 1).padStart(2, '0') }}</i>{{ phase }}
              </span>
            </div>
            <span v-else class="muted">空白模板</span>
          </template>
        </el-table-column>
        <el-table-column label="变更说明" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.changelog || '—' }}</template>
        </el-table-column>
        <el-table-column label="发布时间" width="150">
          <template #default="{ row }">{{ timeText(row.publishedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openView(row)">查看</el-button>
            <template v-if="canManage">
              <el-button v-if="row.publishStatus === 'DRAFT'" link type="primary" @click="openEdit(row)">编辑草稿</el-button>
              <el-button v-if="row.publishStatus !== 'DRAFT'" link type="primary" @click="createVersion(row)">新建版本</el-button>
              <el-button v-if="row.publishStatus === 'DRAFT'" link type="success" @click="publish(row)">发布</el-button>
              <el-button v-if="row.publishStatus === 'PUBLISHED'" link type="warning" @click="offline(row)">下架</el-button>
            </template>
          </template>
        </el-table-column>
      </AppTable>
    </section>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑模板草稿' : '模板版本详情'" size="560px">
      <template v-if="active">
        <div class="detail-title">
          <span class="avatar lg">{{ active.tmplName.slice(0, 1) }}</span>
          <div>
            <h3>{{ active.tmplName }}</h3>
            <p class="mono">{{ active.tmplCode }} · v{{ active.version }}</p>
          </div>
          <el-tag :type="statusType(active.publishStatus)">{{ statusLabel(active.publishStatus) }}</el-tag>
        </div>

        <el-form v-if="editing" ref="formRef" :model="form" :rules="rules" label-width="86px">
          <el-form-item label="模板名称" prop="tmplName"><el-input v-model="form.tmplName" /></el-form-item>
          <el-form-item label="阶段骨架" prop="contentJson">
            <el-input v-model="form.contentJson" type="textarea" :rows="10" class="json-input" />
            <p class="form-hint">JSON 对象，必须包含 phases 字符串数组；阶段顺序就是新建项目后的阶段顺序。</p>
          </el-form-item>
          <el-form-item label="变更说明"><el-input v-model="form.changelog" type="textarea" :rows="2" /></el-form-item>
        </el-form>

        <template v-else>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="版本">v{{ active.version }}（来源 v{{ active.sourceVersion || 0 }}）</el-descriptions-item>
            <el-descriptions-item label="状态">{{ statusLabel(active.publishStatus) }}</el-descriptions-item>
            <el-descriptions-item label="阶段">
              <div v-if="phasesOf(active).length" class="phase-line detail">
                <span v-for="(phase, index) in phasesOf(active)" :key="phase" class="phase-chip">
                  <i>{{ String(index + 1).padStart(2, '0') }}</i>{{ phase }}
                </span>
              </div>
              <span v-else>空白模板</span>
            </el-descriptions-item>
            <el-descriptions-item label="变更说明">{{ active.changelog || '—' }}</el-descriptions-item>
            <el-descriptions-item label="发布时间">{{ timeText(active.publishedAt) }}</el-descriptions-item>
            <el-descriptions-item label="内容 JSON"><pre class="json-view">{{ prettyJson(active.contentJson) }}</pre></el-descriptions-item>
          </el-descriptions>
        </template>
      </template>
      <template #footer>
        <el-button @click="drawerVisible = false">{{ editing ? '取消' : '关闭' }}</el-button>
        <el-button v-if="editing" type="primary" :loading="saving" @click="saveDraft">保存草稿</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { platformOpsApi, type PlatformTemplateVO } from '@/api/platform'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

/**
 * 平台项目模板管理：模板版本列表 + 草稿编辑 + 发布/下架。
 * 只有平台超管能写；客服只读，页面按 platform:template:manage 裁剪按钮。
 */
const permissionStore = usePermissionStore()
const canManage = permissionStore.hasPerm('platform:template:manage')

const loading = ref(false)
const rows = ref<PlatformTemplateVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ keyword: '', publishStatus: '' })

const drawerVisible = ref(false)
const editing = ref(false)
const active = ref<PlatformTemplateVO>()
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({ tmplName: '', contentJson: '', changelog: '' })

const rules: FormRules = {
  tmplName: [{ required: true, message: '请输入模板名称', trigger: 'blur' }],
  contentJson: [{ required: true, message: '请输入模板内容', trigger: 'blur' }]
}

const codeCount = computed(() => new Set(rows.value.map((row) => row.tmplCode)).size)
const publishedCount = computed(() => rows.value.filter((row) => row.publishStatus === 'PUBLISHED').length)
const draftCount = computed(() => rows.value.filter((row) => row.publishStatus === 'DRAFT').length)

async function load() {
  loading.value = true
  try {
    const result = await platformOpsApi.templates({
      keyword: query.keyword || undefined,
      publishStatus: query.publishStatus || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    rows.value = []
    total.value = 0
    ElMessage.error(e instanceof HttpError ? e.message : '加载项目模板失败')
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

async function openView(row: PlatformTemplateVO) {
  editing.value = false
  active.value = await platformOpsApi.templateDetail(row.id)
  drawerVisible.value = true
}

async function openEdit(row: PlatformTemplateVO) {
  editing.value = true
  active.value = await platformOpsApi.templateDetail(row.id)
  form.tmplName = active.value.tmplName
  form.contentJson = active.value.contentJson || '{\n  "phases": []\n}'
  form.changelog = active.value.changelog || ''
  drawerVisible.value = true
}

async function createVersion(row: PlatformTemplateVO) {
  try {
    await ElMessageBox.confirm(`将基于「${row.tmplName} · v${row.version}」复制一个草稿版本，是否继续？`, '新建版本', {
      confirmButtonText: '新建草稿',
      cancelButtonText: '取消',
      type: 'info'
    })
    const draft = await platformOpsApi.createTemplateVersion(row.id)
    ElMessage.success(`已创建 v${draft.version} 草稿`)
    await load()
    await openEdit(draft)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof HttpError ? e.message : '新建版本失败')
    }
  }
}

async function saveDraft() {
  if (!active.value) {
    return
  }
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (!isPhaseJson(form.contentJson)) {
    ElMessage.error('内容必须是合法 JSON，且 phases 为字符串数组')
    return
  }
  saving.value = true
  try {
    active.value = await platformOpsApi.saveTemplateDraft(active.value.id, {
      tmplName: form.tmplName.trim(),
      contentJson: form.contentJson,
      changelog: form.changelog || undefined
    })
    ElMessage.success('草稿已保存')
    drawerVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存草稿失败')
  } finally {
    saving.value = false
  }
}

async function publish(row: PlatformTemplateVO) {
  try {
    await ElMessageBox.confirm(
      `发布 v${row.version} 后，同模板旧发布版本会自动下线，团队新建项目立即使用新版本。`,
      '发布模板版本',
      { confirmButtonText: '发布', cancelButtonText: '取消', type: 'warning' }
    )
    await platformOpsApi.publishTemplate(row.id)
    ElMessage.success('模板已发布')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof HttpError ? e.message : '发布失败')
    }
  }
}

async function offline(row: PlatformTemplateVO) {
  try {
    await ElMessageBox.confirm(`下架 v${row.version} 后团队将不能再用它新建项目，已有项目不受影响。`, '下架模板', {
      confirmButtonText: '下架',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await platformOpsApi.offlineTemplate(row.id)
    ElMessage.success('模板已下架')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof HttpError ? e.message : '下架失败')
    }
  }
}

function phasesOf(row: PlatformTemplateVO): string[] {
  if (!row.contentJson) {
    return []
  }
  try {
    const parsed = JSON.parse(row.contentJson) as { phases?: string[] }
    return Array.isArray(parsed.phases) ? parsed.phases : []
  } catch {
    return []
  }
}

function isPhaseJson(text: string): boolean {
  try {
    const parsed = JSON.parse(text) as { phases?: unknown }
    return Array.isArray(parsed.phases) && parsed.phases.every((phase) => typeof phase === 'string' && phase.trim())
  } catch {
    return false
  }
}

function prettyJson(text?: string): string {
  if (!text) {
    return '—'
  }
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

function statusType(status: string) {
  if (status === 'PUBLISHED') return 'success'
  if (status === 'DRAFT') return 'warning'
  return 'info'
}

function statusLabel(status: string) {
  return { PUBLISHED: '已发布', DRAFT: '草稿', OFFLINE: '已下架' }[status] || status
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}

onMounted(load)
</script>

<style scoped>
.template-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.eyebrow {
  margin: 0 0 4px;
  color: var(--tc-muted);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.page-head h1 {
  margin: 0;
  font-size: 24px;
}

.page-head p {
  max-width: 720px;
  margin: 6px 0 0;
  color: var(--tc-muted);
  line-height: 1.6;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.mini-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border: 1px solid var(--tc-line);
  background: var(--tc-surface);
}

.mini-kpi {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 14px 16px;
  border-right: 1px solid var(--tc-line);
}

.mini-kpi:last-child {
  border-right: 0;
}

.mini-kpi .fig {
  font-family: var(--tc-font-fig);
  font-size: 24px;
  line-height: 1.1;
}

.mini-kpi span {
  color: var(--tc-muted);
  font-size: 12px;
}

.table-card {
  border: 1px solid var(--tc-line);
  background: var(--tc-surface);
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--tc-line);
}

.toolbar-note {
  margin-left: auto;
  color: var(--tc-muted);
  font-size: 12px;
}

.name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  background: var(--tc-primary-soft);
  color: var(--tc-primary);
  font-weight: 700;
}

.avatar.lg {
  width: 44px;
  height: 44px;
  font-size: 18px;
}

.name-cell b,
.owner {
  display: block;
}

.mono {
  color: var(--tc-muted);
  font-family: var(--tc-font-mono);
  font-size: 11px;
}

.phase-line {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.phase-line.detail {
  margin: 2px 0;
}

.phase-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 7px;
  border: 1px solid var(--tc-line);
  background: var(--tc-bg);
  font-size: 12px;
}

.phase-chip i {
  color: var(--tc-muted);
  font-family: var(--tc-font-mono);
  font-size: 10px;
  font-style: normal;
}

.muted {
  color: var(--tc-muted);
}

.detail-title {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.detail-title h3 {
  margin: 0;
}

.detail-title p {
  margin: 2px 0 0;
}

.detail-title .el-tag {
  margin-left: auto;
}

.json-input :deep(textarea) {
  font-family: var(--tc-font-mono);
  font-size: 12px;
  line-height: 1.6;
}

.form-hint {
  margin: 6px 0 0;
  color: var(--tc-muted);
  font-size: 12px;
  line-height: 1.5;
}

.json-view {
  max-height: 260px;
  margin: 0;
  overflow: auto;
  font-family: var(--tc-font-mono);
  font-size: 12px;
  white-space: pre-wrap;
}
</style>
