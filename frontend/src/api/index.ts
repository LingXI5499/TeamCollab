import http from './http'
import type {
  LoginPayload,
  LoginResult,
  CurrentUser,
  TeamBrief,
  MenuNode,
  PermissionSet,
  PermissionCheckResult
} from '@/types/api'

// ==================== 线 1：平台与权限相关类型 ====================
export interface PermissionItem {
  id: string
  permCode: string
  permName: string
  scope: 'PLATFORM' | 'TENANT' | 'PROJECT'
  permType: 'MENU' | 'BUTTON' | 'API'
  permGroup: string
  status: number
  remark?: string
}

export interface PlatformRoleItem {
  id: string
  roleCode: string
  roleName: string
  isUnique: number
  dataScope: string
  status: number
  remark?: string
  permissionCount: number
  adminCount: number
  permissions: string[]
  menuIds: string[]
}

export interface PlatformMenuItem {
  id: string
  parentId: string
  menuCode: string
  menuName: string
  routePath: string
  permCode?: string
  sortNo: number
  visible: number
  children: PlatformMenuItem[]
}

export interface PlatformAdminItem {
  id: string
  username: string
  realName: string
  email?: string
  phone?: string
  status: number
  lastLoginAt?: string
  createTime?: string
  roleCodes: string[]
  roleNames: string[]
}

export interface TotpSecretItem {
  secret: string
  otpauthUrl: string
  expiresIn: number
}

export interface OffboardingItem {
  id: string
  tenantId: string
  requestNo: string
  reason: string
  applicantId: string
  approverId?: string
  status: 'APPLIED' | 'APPROVED' | 'PACKING' | 'READY' | 'COMPLETED' | 'REJECTED'
  packageSize: number
  packageExpireAt?: string
  scheduledDeleteAt?: string
  rejectReason?: string
  completedAt?: string
  createTime?: string
  updateTime?: string
}

export interface DataPackageItem {
  downloadUrl: string
  expireAt?: string
}

// 平台账号没有租户 Token，审批/查看某个团队的注销单时显式带上租户头
function tenantHeaders(teamId: string) {
  return { headers: { 'X-Tenant-Id': teamId } }
}

/**
 * API 函数按模块导出，路径与 docs/api-design.md 一一对应。
 * 页面里禁止直接写 URL 字符串，一律从这里引。
 *
 * 分工：三个开发各自往自己负责的分组里加函数，不要改别人的分组。
 */

// ==================== 认证与账号（线 1） ====================
export const authApi = {
  /** 登录：创建会话 */
  login: (payload: LoginPayload) => http.post<unknown, LoginResult>('/sessions', payload),

  /** 登出：销毁当前会话 */
  logout: () => http.delete<unknown, void>('/sessions/current'),

  /** 刷新：用 refresh token 换新的 access token */
  refresh: (refreshToken: string) =>
    http.put<unknown, LoginResult>('/sessions/current', { refreshToken }),

  /** 注册 */
  register: (payload: Record<string, unknown>) => http.post<unknown, void>('/users', payload),

  /** 我的会话列表（设备管理） */
  sessions: () => http.get<unknown, Array<Record<string, unknown>>>('/sessions'),

  /** 下线指定设备 */
  revokeSession: (sessionId: string) => http.delete<unknown, void>(`/sessions/${sessionId}`),

  /** 改密 */
  changePassword: (payload: { oldPassword: string; newPassword: string }) =>
    http.put<unknown, void>('/users/me/password', payload),

  /** 发送验证码 */
  sendCode: (payload: { scene: string; channel: 'EMAIL' | 'SMS'; target: string }) =>
    http.post<unknown, { expiresIn: number; resendAfter: number }>('/verification-codes', payload),

  /** 校验验证码 */
  checkCode: (payload: { scene: string; target: string; code: string }) =>
    http.post<unknown, { valid: boolean }>('/verification-code-checks', payload)
}

// 邀请链接：预览与接受都是公开接口，链接本身就是凭证
export const invitationApi = {
  preview: (token: string) =>
    http.get<unknown, InvitationPreview>(`/invitations/${token}`),

  accept: (token: string, payload: { realName?: string; password?: string }) =>
    http.post<unknown, InvitationResult>(`/invitations/${token}/accept`, payload)
}

export interface InvitationPreview {
  tenantId: string
  tenantName: string
  email?: string
  userName?: string
  teamRole: string
  status: string
  expireTime?: string
  accountExists: boolean
  valid: boolean
}

export interface InvitationResult {
  inviteId: string
  token: string
  email?: string
  userName?: string
  teamRole: string
  status: string
  expireTime?: string
  inviteUrl?: string
}

// ==================== 「我」（线 1） ====================
export const meApi = {
  /** 当前用户资料 + 团队角色 */
  profile: () => http.get<unknown, CurrentUser>('/users/me'),

  /** 我加入的团队 */
  teams: () => http.get<unknown, TeamBrief[]>('/users/me/teams'),

  /** 权限码集合 + 数据范围 + rbacVersion */
  permissions: (projectId?: string) =>
    http.get<unknown, PermissionSet>('/users/me/permissions', { params: { projectId } }),

  /** 可见菜单树 */
  menus: (projectId?: string) =>
    http.get<unknown, MenuNode[]>('/users/me/menus', { params: { projectId } }),

  /** 批量权限校验（按钮级控制用） */
  checkPermissions: (payload: { permissions: string[]; projectId?: string }) =>
    http.post<unknown, PermissionCheckResult>('/users/me/permission-checks', payload),

  /** 绑定/更换邮箱或手机号（需先发对应场景验证码） */
  bindContact: (payload: { email?: string; phone?: string; code: string }) =>
    http.put<unknown, void>('/users/me', payload),

  /** 生成 TOTP 密钥，返回 otpauth URL 供前端渲染二维码 */
  createTotpSecret: () => http.post<unknown, TotpSecretItem>('/users/me/totp-secret', {}),

  /** 校验 6 位动态码并启用双因子 */
  bindTotp: (payload: { code: string }) =>
    http.put<unknown, void>('/users/me/totp-secret', payload)
}

// ==================== 平台域 RBAC（线 1） ====================
export const platformApi = {
  permissions: (scope?: string) =>
    http.get<unknown, PermissionItem[]>('/platform/permissions', { params: { scope } }),

  createPermission: (payload: Omit<PermissionItem, 'id'>) =>
    http.post<unknown, PermissionItem>('/permissions', payload),

  updatePermission: (id: string, payload: Omit<PermissionItem, 'id'>) =>
    http.put<unknown, PermissionItem>(`/permissions/${id}`, payload),

  deletePermission: (id: string) => http.delete<unknown, void>(`/platform/permissions/${id}`),

  roles: () => http.get<unknown, PlatformRoleItem[]>('/platform/roles'),

  createRole: (payload: {
    roleCode: string
    roleName: string
    dataScope?: string
    status?: number
    remark?: string
  }) => http.post<unknown, PlatformRoleItem>('/platform/roles', payload),

  updateRole: (id: string, payload: {
    roleName: string
    dataScope?: string
    status?: number
    remark?: string
  }) => http.put<unknown, void>(`/platform/roles/${id}`, payload),

  patchRole: (id: string, payload: { status: number }) =>
    http.patch<unknown, void>(`/platform/roles/${id}`, payload),

  deleteRole: (id: string) => http.delete<unknown, void>(`/platform/roles/${id}`),

  assignRolePermissions: (id: string, permissions: string[]) =>
    http.put<unknown, { roleId: string; permCount: number; rbacVersion: number }>(
      `/platform/roles/${id}/permissions`,
      { permissions }
    ),

  assignRoleMenus: (id: string, menuIds: string[]) =>
    http.put<unknown, void>(`/platform/roles/${id}/menus`, { menuIds }),

  menus: () => http.get<unknown, PlatformMenuItem[]>('/platform/menus'),

  createMenu: (payload: {
    menuCode: string
    parentId?: string
    menuName: string
    routePath: string
    permCode?: string
    sortNo?: number
    visible?: number
  }) => http.post<unknown, PlatformMenuItem>('/platform/menus', payload),

  updateMenu: (id: string, payload: Record<string, unknown>) =>
    http.put<unknown, void>(`/platform/menus/${id}`, payload),

  patchMenu: (id: string, payload: { visible?: number; sortNo?: number }) =>
    http.patch<unknown, void>(`/platform/menus/${id}`, payload),

  deleteMenu: (id: string) => http.delete<unknown, void>(`/platform/menus/${id}`),

  admins: () => http.get<unknown, PlatformAdminItem[]>('/platform/admins'),

  createAdmin: (payload: {
    username: string
    password: string
    realName: string
    email?: string
    phone?: string
  }) => http.post<unknown, PlatformAdminItem>('/platform/admins', payload),

  updateAdmin: (id: string, payload: { realName?: string; email?: string; phone?: string }) =>
    http.put<unknown, void>(`/platform/admins/${id}`, payload),

  updateAdminStatus: (id: string, status: number) =>
    http.put<unknown, void>(`/platform/admins/${id}/status`, { status }),

  assignAdminRoles: (id: string, roleCodes: string[]) =>
    http.put<unknown, void>(`/platform/admins/${id}/roles`, { roleCodes }),

  transferSuperAdmin: (id: string) => http.post<unknown, void>(`/platform/admins/${id}/transfer`, {})
}

// ==================== 租户注销与数据交付（T1-13） ====================
export const offboardingApi = {
  /** OWNER 发起注销 */
  apply: (teamId: string, payload: { reason: string }) =>
    http.post<unknown, OffboardingItem>(`/teams/${teamId}/offboarding-requests`, payload, tenantHeaders(teamId)),

  /** 查询该租户全部注销单 */
  list: (teamId: string) =>
    http.get<unknown, OffboardingItem[]>(`/teams/${teamId}/offboarding-requests`, tenantHeaders(teamId)),

  /** 平台审批与打包推进 */
  review: (
    teamId: string,
    id: string,
    payload: { action: 'APPROVE' | 'REJECT' | 'PACK' | 'READY' | 'COMPLETE'; rejectReason?: string; dataPackageKey?: string; packageSize?: number }
  ) =>
    http.put<unknown, OffboardingItem>(
      `/teams/${teamId}/offboarding-requests/${id}`,
      payload,
      tenantHeaders(teamId)
    ),

  /** 数据包下载凭证 */
  dataPackage: (teamId: string, id: string) =>
    http.get<unknown, DataPackageItem>(
      `/teams/${teamId}/offboarding-requests/${id}/data-package`,
      tenantHeaders(teamId)
    )
}

// ==================== 团队与项目（线 2） ====================
export const teamApi = {
  list: () => http.get<unknown, Array<Record<string, unknown>>>('/teams'),
  detail: (teamId: string) => http.get<unknown, Record<string, unknown>>(`/teams/${teamId}`),
  members: (teamId: string, params?: Record<string, unknown>) =>
    http.get<unknown, unknown>(`/teams/${teamId}/members`, { params }),
  invite: (teamId: string, payload: { email: string; name: string; teamRole: 'MEMBER' }) =>
    http.post<unknown, Record<string, unknown>>(`/teams/${teamId}/invitations`, payload),
  updateMember: (teamId: string, memberId: string, payload: { userName?: string; phone?: string; dept?: string }) =>
    http.put<unknown, void>(`/teams/${teamId}/members/${memberId}`, payload),
  updateMemberStatus: (teamId: string, memberId: string, status: 'ACTIVE' | 'DISABLED') =>
    http.put<unknown, void>(`/teams/${teamId}/members/${memberId}/status`, { status }),
  invitations: (teamId: string) =>
    http.get<unknown, Array<Record<string, unknown>>>(`/teams/${teamId}/invitations`),
  cancelInvitation: (teamId: string, invitationId: string) =>
    http.delete<unknown, void>(`/teams/${teamId}/invitations/${invitationId}`),
  updateMemberRole: (teamId: string, memberId: string) =>
    http.put<unknown, void>(`/teams/${teamId}/members/${memberId}/role`, { teamRole: 'MEMBER' }),
  removeMember: (teamId: string, memberId: string) =>
    http.delete<unknown, void>(`/teams/${teamId}/members/${memberId}`)
}

export const projectApi = {
  list: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/projects', { params }),
  detail: (id: string) =>
    http.get<unknown, unknown>(`/projects/${id}`, { headers: { 'X-Project-Id': id } }),
  members: (id: string) =>
    http.get<unknown, ProjectMemberItem[]>(`/projects/${id}/members`, {
      headers: { 'X-Project-Id': id }
    }),
  /** 项目任务看板：按项目上下文加载全部状态任务 */
  tasks: (id: string, params?: Record<string, unknown>) =>
    http.get<unknown, TaskData[]>(`/projects/${id}/tasks`, {
      params,
      headers: { 'X-Project-Id': id }
    }),
  templates: () => http.get<unknown, ProjectTemplateItem[]>('/project-templates'),
  create: (payload: {
    projectName: string
    goal: string
    description?: string
    industry?: string
    ownerMemberId?: string
    startDate?: string
    endDate?: string
    verifierPolicy?: string
    defaultVerifierMemberId?: string
  }) => http.post<unknown, Record<string, unknown>>('/projects', payload),
  /** 项目角色/权限/菜单配置，调用时显式带项目上下文 */
  rbac: (id: string) =>
    http.get<unknown, ProjectRbacData>(`/projects/${id}/rbac`, {
      headers: { 'X-Project-Id': id }
    }),
  assignRolePermissions: (projectId: string, roleId: string, permissions: string[]) =>
    http.put<unknown, void>(`/projects/${projectId}/rbac/roles/${roleId}/permissions`, { permissions }, {
      headers: { 'X-Project-Id': projectId }
    }),
  assignRoleMenus: (projectId: string, roleId: string, menuIds: string[]) =>
    http.put<unknown, void>(`/projects/${projectId}/rbac/roles/${roleId}/menus`, { menuIds }, {
      headers: { 'X-Project-Id': projectId }
    })
}

export interface ProjectTemplateItem {  id: string
  tmplCode: string
  tmplName: string
  version: number
  contentJson?: string
  planScope?: string
}

export interface ProjectMemberItem {
  id: string
  memberId: string
  userName: string
  email?: string
  roleNames?: string[]
  roles?: string[]
  joinStatus?: string
}

export interface ProjectRbacRole {
  id: string
  roleCode: string
  roleName: string
  roleType: string
  dataScope: string
  permCount: number
  memberCount: number
  permissions: string[]
  menuIds: string[]
}

export interface ProjectRbacMenu {
  id: string
  parentId: string
  menuCode: string
  menuName: string
  routePath: string
  permCode?: string
  sortNo: number
  visible: number
  children?: ProjectRbacMenu[]
}

export interface ProjectRbacData {
  projectId: string
  projectName: string
  roles: ProjectRbacRole[]
  permissionCatalog: PermissionItem[]
  menus: ProjectRbacMenu[]
}

// ==================== 团队域 RBAC 管理（线 1） ====================
export const tenantRbacApi = {
  roles: () => http.get<unknown, TenantRoleItem[]>('/tenant/roles'),
  permissions: () => http.get<unknown, PermissionItem[]>('/tenant/permissions'),
  menus: () => http.get<unknown, TenantMenuItem[]>('/tenant/menus'),
  assignRolePermissions: (roleId: string, permissions: string[]) =>
    http.put<unknown, void>(`/tenant/roles/${roleId}/permissions`, { permissions }),
  assignRoleMenus: (roleId: string, menuIds: string[]) =>
    http.put<unknown, void>(`/tenant/roles/${roleId}/menus`, { menuIds })
}

export interface TenantRoleItem {
  id: string
  roleCode: string
  roleName: string
  roleType: string
  dataScope: string
  isSystem: number
  status: number
  remark?: string
  permissionCount: number
  memberCount: number
  permissions: string[]
  menuIds: string[]
}

export interface TenantMenuItem {
  id: string
  parentId: string
  menuCode: string
  menuName: string
  routePath: string
  permCode?: string
  sortNo: number
  visible: number
  defaultVisible: number
  children: TenantMenuItem[]
}

// ==================== 任务与计划（线 2） ====================
export const taskApi = {
  /** 当前身份任务看板：BOSS 全租户，成员仅自己 */
  board: () => http.get<unknown, TaskBoardData>('/tasks/board'),

  /** BOSS 全租户任务列表：跨项目、跨成员 */
  all: (params?: { limit?: number }) =>
    http.get<unknown, TaskData[]>('/tasks', { params }),

  /** 我的任务（跨项目） */
  mine: (params?: Record<string, unknown>) =>
    http.get<unknown, unknown>('/users/me/tasks', { params }),

  /** 待我验收 */
  toVerify: () => http.get<unknown, unknown>('/users/me/task-verifications'),

  // 任务详情要求项目上下文：列表接口是跨项目的，详情必须显式带上所属项目
  detail: (id: string, projectId?: string) =>
    http.get<unknown, unknown>(`/tasks/${id}`, projectId ? { headers: { 'X-Project-Id': projectId } } : undefined),

  create: (payload: {
    projectId: string
    taskTitle: string
    taskDesc?: string
    assigneeId: string
    verifierId?: string
    priority?: string
    dueDate?: string
    estimateHours?: number
    labels?: string
    collaboratorIds?: string[]
  }) => http.post<unknown, unknown>('/tasks', payload),

  update: (id: string, payload: {
    taskTitle: string
    taskDesc?: string
    priority?: string
    dueDate?: string
    estimateHours?: number
    labels?: string
    version?: number
  }) => http.put<unknown, unknown>(`/tasks/${id}`, payload),

  updateStatus: (id: string, payload: { status: 'TODO' | 'DOING' | 'DONE'; version?: number }) =>
    http.put<unknown, unknown>(`/tasks/${id}/status`, payload),

  assign: (id: string, payload: { assigneeId: string; version?: number }) =>
    http.put<unknown, unknown>(`/tasks/${id}/assignee`, payload),

  remove: (id: string) => http.delete<unknown, void>(`/tasks/${id}`),

  submit: (id: string, payload: { conditionIds: string[]; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/submission`, payload),

  verify: (id: string, payload: { result: 'PASS'; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/verification`, payload),

  reject: (id: string, payload: { reason: string; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/rejection`, payload)
}

export const planApi = {
  week: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/plans', { params })
}

/** 我的工作台：本周计划 + 今日安排 + 待验收 + 逾期（登录即可访问） */
export const reportApi = {
  workbench: () => http.get<unknown, WorkbenchData>('/reports/workbench')
}

export interface PlanItemData {
  id: string
  planLevel: string
  planId: string
  taskId: string
  taskTitle: string
  taskStatus: string
  memberId: string
  memberName: string
  plannedHours: number
  actualHours: number
  sortNo: number
}

export interface WeekPlanData {
  id: string
  projectId: string
  projectName: string
  memberId: string
  memberName: string
  weekStart: string
  weekEnd: string
  content: string
  plannedHours: number
  capacityHours: number
  status: string
  items: PlanItemData[]
}

export interface TaskData {
  id: string
  projectId: string
  projectName: string
  taskNo: string
  phaseId?: string
  phaseName?: string
  taskTitle: string
  assigneeId?: string
  assigneeName?: string
  verifierId?: string
  verifierName?: string
  priority: string
  status: string
  dueDate?: string
  estimateHours?: number
  actualHours?: number
  submittedAt?: string
  completedAt?: string
  version: number
}

export interface TaskBoardData {
  total: number
  todo: number
  doing: number
  done: number
  overdue: number
  tasks: TaskData[]
}

export interface WorkbenchData {
  weekStart: string
  today: string
  todayPlan?: {
    id: string
    planDate: string
    content?: string
    items?: PlanItemData[]
  } | null
  weekPlans: WeekPlanData[]
  pendingVerifications: TaskData[]
  overdueTasks: TaskData[]
  weekTaskTotal: number
  weekTaskDone: number
}

// ==================== 商业化与协作（线 3） ====================
// 线 3 的接口按模块拆到独立文件，这里只做统一出口：
//   billing.ts  套餐/订单/退款/发票
//   support.ts  工单与只读授权
// （chat/doc/file/notice/audit 随后续页面陆续补齐）
// 页面可以 `from '@/api'`，也可以 `from '@/api/billing'`，两者等价。
export { billingApi } from './billing'
export { supportApi } from './support'
