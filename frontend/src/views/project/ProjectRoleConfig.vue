<template>
  <div class="project-role-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">PROJECTS / RBAC</p>
        <h1>{{ config?.projectName || '项目角色配置' }}</h1>
        <p class="sub">项目角色从模板继承，项目内可裁剪；不同项目的角色互不影响，团队身份不在这里改。</p>
      </div>
      <div class="head-actions">
        <el-button @click="router.push('/projects')">返回项目</el-button>
        <el-button @click="load">刷新</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-alert
      v-if="!loading && config && config.roles.length === 0"
      type="warning"
      :closable="false"
      title="这个项目还没有 Project Role 记录"
      description="可能是历史项目未执行模板角色初始化。请让平台/团队管理员按模板重建，或直接新建一个项目验证模板链路。"
    />

    <div v-if="config && config.roles.length" class="role-layout">
      <aside class="role-list">
        <button
          v-for="role in config.roles"
          :key="role.id"
          type="button"
          class="role-card"
          :class="{ active: role.id === activeRoleId }"
          @click="selectRole(role)"
        >
          <div class="role-top">
            <b>{{ role.roleName }}</b>
            <el-tag size="small" effect="plain">{{ role.memberCount }} 人</el-tag>
          </div>
          <p>{{ roleHint(role.roleCode) }}</p>
          <div class="role-meta">
            <span>{{ role.permCount }} 项权限</span>
            <span>{{ role.roleCode }}</span>
          </div>
        </button>
      </aside>

      <section class="detail-panel">
        <div class="detail-head">
          <div>
            <h2>{{ activeRole?.roleName }}</h2>
            <p>{{ activeRole ? roleHint(activeRole.roleCode) : '' }}</p>
          </div>
          <el-button
            v-if="canEdit && activeRole && activeRole.roleCode !== 'PROJECT_LEAD'"
            type="primary"
            :loading="saving"
            @click="savePermissions"
          >
            保存权限
          </el-button>
          <span v-else-if="activeRole?.roleCode === 'PROJECT_LEAD'" class="readonly">项目内最高权限，只读</span>
        </div>

        <el-tabs v-model="innerTab" class="inner-tabs">
          <el-tab-pane label="权限" name="permissions">
            <div class="perm-groups">
              <div v-for="group in permissionGroups" :key="group.name" class="perm-group">
                <div class="group-head">
                  <b>{{ groupLabel(group.name) }}</b>
                  <span>{{ group.items.length }} 项</span>
                </div>
                <el-checkbox-group
                  v-model="selectedPermissions"
                  :disabled="!canEdit || activeRole?.roleCode === 'PROJECT_LEAD'"
                  class="perm-checks"
                >
                  <el-checkbox v-for="item in group.items" :key="item.permCode" :label="item.permCode">
                    <span class="perm-name">{{ item.permName }}</span>
                    <code>{{ item.permCode }}</code>
                  </el-checkbox>
                </el-checkbox-group>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="项目菜单" name="menus">
            <el-alert
              v-if="config.menus.length === 0"
              type="info"
              :closable="false"
              title="这个项目还没有菜单配置"
              description="项目菜单由模板初始化；没有菜单不影响接口权限，只影响项目内导航展示。"
            />
            <template v-else>
              <el-tree
                ref="menuTreeRef"
                :data="config.menus"
                node-key="id"
                show-checkbox
                check-strictly
                default-expand-all
                :props="{ label: 'menuName', children: 'children' }"
                class="menu-tree"
              />
              <div class="menu-foot">
                <el-button
                  v-if="canEdit && activeRole?.roleCode !== 'PROJECT_LEAD'"
                  type="primary"
                  :loading="saving"
                  @click="saveMenus"
                >
                  保存菜单
                </el-button>
                <span v-else class="readonly">只读</span>
              </div>
            </template>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { projectApi, type ProjectRbacData, type ProjectRbacRole } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

/**
 * 项目角色配置：项目内权限与菜单裁剪。
 * 负责人角色保持全量只读；团队 OWNER/ADMIN 或项目负责人可管理成员/观察员。
 */
const route = useRoute()
const router = useRouter()
const perm = usePermissionStore()

const projectId = String(route.params.id || '')
const canEdit = computed(() => perm.hasPerm(['team:role:manage', 'project:role:manage']))
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const config = ref<ProjectRbacData | null>(null)
const activeRoleId = ref('')
const selectedPermissions = ref<string[]>([])
const innerTab = ref('permissions')
const menuTreeRef = ref()

const activeRole = computed<ProjectRbacRole | undefined>(
  () => config.value?.roles.find((role) => role.id === activeRoleId.value)
)

const permissionGroups = computed(() => {
  const grouped = new Map<string, ProjectRbacData['permissionCatalog']>()
  for (const item of config.value?.permissionCatalog || []) {
    const key = item.permGroup || 'other'
    if (!grouped.has(key)) grouped.set(key, [])
    grouped.get(key)?.push(item)
  }
  return Array.from(grouped.entries()).map(([name, items]) => ({ name, items }))
})

const GROUP_LABEL: Record<string, string> = {
  project: '项目与阶段',
  member: '项目成员',
  phase: '阶段与验收',
  task: '任务',
  plan: '计划',
  collab: '协作（评论/文件/群聊）',
  rbac: '项目角色与菜单',
  audit: '项目审计',
  export: '项目导出'
}

function groupLabel(group: string) {
  return GROUP_LABEL[group] || group
}

function roleHint(code: string) {
  const hints: Record<string, string> = {
    PROJECT_LEAD: '项目内最高权限：建任务、派工、验收、管阶段与成员。',
    PROJECT_MEMBER: '执行角色：建自己的任务、提交完成、写计划、参与群聊。',
    PROJECT_VIEWER: '只读观察：看项目、任务与计划，不提交、不评论、不发言。'
  }
  return hints[code] || '项目角色'
}

function selectRole(role: ProjectRbacRole) {
  activeRoleId.value = role.id
  selectedPermissions.value = [...role.permissions]
  void nextTick(() => menuTreeRef.value?.setCheckedKeys(role.menuIds))
}

async function load() {
  if (!projectId) {
    error.value = '缺少项目 ID'
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    config.value = await projectApi.rbac(projectId)
    if (config.value.roles.length) selectRole(config.value.roles[0])
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '项目角色配置加载失败'
  } finally {
    loading.value = false
  }
}

async function savePermissions() {
  const role = activeRole.value
  if (!role) return
  saving.value = true
  try {
    await projectApi.assignRolePermissions(projectId, role.id, selectedPermissions.value)
    ElMessage.success('项目角色权限已保存')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存权限失败')
  } finally {
    saving.value = false
  }
}

async function saveMenus() {
  const role = activeRole.value
  if (!role) return
  const checked = (menuTreeRef.value?.getCheckedKeys() || []) as string[]
  saving.value = true
  try {
    await projectApi.assignRoleMenus(projectId, role.id, checked)
    ElMessage.success('项目菜单已保存')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存菜单失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.project-role-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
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
  max-width: 780px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
.head-actions {
  display: flex;
  gap: 8px;
}
.role-layout {
  display: grid;
  grid-template-columns: 250px 1fr;
  gap: 16px;
}
.role-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.role-card {
  padding: 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.role-card.active {
  border-color: var(--tc-accent);
  background: var(--tc-primary-soft);
}
.role-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.role-top b {
  font-size: 13px;
}
.role-card p {
  margin: 6px 0 10px;
  color: var(--tc-text-secondary);
  font-size: 11px;
  line-height: 1.55;
}
.role-meta {
  display: flex;
  justify-content: space-between;
  color: var(--tc-text-muted);
  font-size: 10px;
}
.detail-panel {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--tc-border);
}
.detail-head h2 {
  margin: 0;
  font-size: 16px;
}
.detail-head p {
  margin: 5px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.perm-groups {
  max-height: 540px;
  overflow-y: auto;
  padding-top: 8px;
}
.perm-group + .perm-group {
  margin-top: 16px;
}
.group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 6px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.perm-checks {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 14px;
}
.perm-name {
  margin-right: 6px;
  font-size: 12px;
}
code {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.menu-tree {
  max-height: 460px;
  overflow-y: auto;
  padding: 8px 0;
}
.menu-foot {
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
  border-top: 1px solid var(--tc-border);
}
.readonly {
  color: var(--tc-text-muted);
  font-size: 12px;
}
@media (max-width: 1000px) {
  .role-layout {
    grid-template-columns: 1fr;
  }
}
</style>
