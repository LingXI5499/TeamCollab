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
    http.post<unknown, PermissionCheckResult>('/users/me/permission-checks', payload)
}

// ==================== 团队与项目（线 2） ====================
export const teamApi = {
  list: () => http.get<unknown, Array<Record<string, unknown>>>('/teams'),
  members: (teamId: string, params?: Record<string, unknown>) =>
    http.get<unknown, unknown>(`/teams/${teamId}/members`, { params })
}

export const projectApi = {
  list: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/projects', { params }),
  detail: (id: string) => http.get<unknown, unknown>(`/projects/${id}`)
}

// ==================== 任务与计划（线 2） ====================
export const taskApi = {
  /** 我的任务（跨项目） */
  mine: (params?: Record<string, unknown>) =>
    http.get<unknown, unknown>('/users/me/tasks', { params }),

  /** 待我验收 */
  toVerify: () => http.get<unknown, unknown>('/users/me/task-verifications'),

  detail: (id: string) => http.get<unknown, unknown>(`/tasks/${id}`),

  submit: (id: string, payload: { conditionIds: string[]; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/submission`, payload),

  verify: (id: string, payload: { result: 'PASS'; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/verification`, payload),

  reject: (id: string, payload: { reason: string; version: number }) =>
    http.post<unknown, unknown>(`/tasks/${id}/rejection`, payload)
}

export const planApi = {
  week: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/plans/weeks', { params }),
  daily: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/plans/daily', { params })
}

// ==================== 商业化与协作（线 3） ====================
export const billingApi = {
  orders: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/billing/orders', { params }),
  refunds: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/billing/refunds', { params })
}

export const chatApi = {
  channels: (projectId: string) => http.get<unknown, unknown>(`/projects/${projectId}/channels`),
  messages: (channelId: string, params?: Record<string, unknown>) =>
    http.get<unknown, unknown>(`/channels/${channelId}/messages`, { params })
}

export const docApi = {
  tree: (projectId: string) => http.get<unknown, unknown>(`/projects/${projectId}/docs`),
  detail: (docId: string) => http.get<unknown, unknown>(`/docs/${docId}`)
}

// ==================== 通知与导出（线 3） ====================
export const notificationApi = {
  list: (params?: Record<string, unknown>) => http.get<unknown, unknown>('/notifications', { params }),
  markRead: (id: string) => http.put<unknown, void>(`/notifications/${id}/read-flag`, {})
}

export const exportApi = {
  create: (payload: Record<string, unknown>) => http.post<unknown, { taskId: string }>('/exports', payload),
  detail: (id: string) => http.get<unknown, unknown>(`/exports/${id}`)
}
