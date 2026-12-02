<template>
  <div class="template-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">TEAM / TEMPLATES</p>
        <h1>项目模板</h1>
        <p class="sub">模板决定新项目的阶段、角色和权限骨架。团队只能选用已发布模板，结构修改由平台超管在平台后台完成。</p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
        <el-button v-if="canCreate" type="primary" @click="router.push('/projects/create')">用模板新建项目</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <section class="template-grid" v-loading="loading">
      <article v-for="template in templates" :key="template.id" class="template-card">
        <div class="card-top">
          <span class="tmpl-mark">{{ template.tmplName.slice(0, 1) }}</span>
          <div>
            <h2>{{ template.tmplName }}</h2>
            <p class="code">{{ template.tmplCode }} · v{{ template.version }}</p>
          </div>
          <el-tag size="small" type="success" effect="plain">已发布</el-tag>
        </div>

        <div class="phase-block">
          <span class="block-label">阶段骨架</span>
          <ol v-if="phasesOf(template).length" class="phase-list">
            <li v-for="(phase, index) in phasesOf(template)" :key="phase">
              <span class="phase-no">{{ String(index + 1).padStart(2, '0') }}</span>
              {{ phase }}
            </li>
          </ol>
          <p v-else class="empty-phase">空白模板：创建后自行添加阶段</p>
        </div>

        <div class="role-block">
          <span class="block-label">默认角色</span>
          <div class="role-tags">
            <el-tag size="small" effect="plain">项目负责人</el-tag>
            <el-tag size="small" effect="plain">项目成员</el-tag>
            <el-tag size="small" effect="plain">项目观察员</el-tag>
          </div>
        </div>

        <el-button class="use-btn" :disabled="!canCreate" @click="useTemplate(template)">
          {{ canCreate ? '用此模板新建项目' : '无创建权限' }}
        </el-button>
      </article>
      <el-empty v-if="!loading && templates.length === 0" description="暂无可用的项目模板" />
    </section>

    <section class="note">
      <h2>模板管理边界</h2>
      <div class="note-grid">
        <div>
          <b>团队可做</b>
          <p>选择模板建项目；项目内可裁剪角色权限与菜单，不影响模板与其他项目。</p>
        </div>
        <div>
          <b>平台可做</b>
          <p>维护模板阶段结构、发布新版本、下架旧版本；发布后的模板不可原地修改。</p>
        </div>
        <div>
          <b>版本规则</b>
          <p>平台发布新版本后旧版本自动下线；本页只展示当前已发布版本，历史项目保留原阶段。</p>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { projectApi, type ProjectTemplateItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

// 项目模板库：只读展示已发布模板，选择后进入新建项目向导
const router = useRouter()
const perm = usePermissionStore()
const canCreate = computed(() => perm.hasPerm('team:project:create'))
const loading = ref(true)
const error = ref('')
const templates = ref<ProjectTemplateItem[]>([])

function phasesOf(template: ProjectTemplateItem): string[] {
  if (!template.contentJson) return []
  try {
    const parsed = JSON.parse(template.contentJson) as { phases?: string[] }
    return Array.isArray(parsed.phases) ? parsed.phases : []
  } catch {
    return []
  }
}

function useTemplate(template: ProjectTemplateItem) {
  router.push({ path: '/projects/create', query: { templateId: template.id } })
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    templates.value = await projectApi.templates()
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '模板加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.template-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  max-width: 760px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
.head-actions {
  display: flex;
  gap: 8px;
}
.template-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.template-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 9px;
  background: var(--tc-surface);
}
.card-top {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.tmpl-mark {
  width: 34px;
  height: 34px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: var(--tc-ink);
  color: var(--tc-accent);
  font-family: var(--tc-font-figure);
  font-size: 15px;
}
.card-top h2 {
  margin: 1px 0 3px;
  font-size: 14px;
}
.code {
  margin: 0;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.card-top .el-tag {
  margin-left: auto;
}
.block-label {
  display: block;
  margin-bottom: 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.06em;
}
.phase-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.phase-list li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 0;
  border-top: 1px dashed var(--tc-border);
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}
.phase-no {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.empty-phase {
  margin: 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.use-btn {
  width: 100%;
  margin-top: auto;
}
.note {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface-2);
}
.note h2 {
  margin: 0 0 10px;
  font-size: 14px;
}
.note-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.note-grid b {
  font-size: 12px;
}
.note-grid p {
  margin: 4px 0 0;
  color: var(--tc-text-secondary);
  font-size: 11px;
  line-height: 1.7;
}
@media (max-width: 1100px) {
  .template-grid,
  .note-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
