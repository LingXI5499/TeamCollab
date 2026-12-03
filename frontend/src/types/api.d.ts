/**
 * 前后端契约类型。
 *
 * 约定（与 docs/api-design.md 一致）：
 * - 成功响应不套壳：直接是资源对象或 PageResult
 * - 失败响应：HTTP 4xx/5xx + { code, message, traceId }
 * - 所有 ID 都是 string（后端把 Long 序列化成字符串，因为雪花 ID 超出 JS 安全整数）
 */

/** 失败响应体，HttpError 会带这个结构 */
export interface ApiError {
  code: number
  message: string
  traceId?: string
}

/** 统一分页结构 */
export interface PageResult<T> {
  page: number
  size: number
  total: number
  pages: number
  items: T[]
}

/** 分页请求参数 */
export interface PageQuery {
  page?: number
  size?: number
}

// ==================== 认证 ====================

export type PrincipalType = 'PLATFORM_ADMIN' | 'TENANT_MEMBER'

export interface UserBrief {
  id: string
  name: string
  teamRole?: string
}

export interface TeamBrief {
  tenantId: string
  name: string
  planCode?: string
}

export interface LoginPayload {
  account: string
  password: string
  loginType?: 'PASSWORD' | 'EMAIL_CODE' | 'SMS_CODE'
  principalType?: PrincipalType
}

export interface LoginResult {
  accessToken: string
  refreshToken: string
  expiresIn: number
  user: UserBrief
  teams: TeamBrief[]
}

export interface CurrentUser {
  id: string
  name: string
  email?: string
  phone?: string
  avatar?: string
  principalType: PrincipalType
  tenantId?: string
  tenantMemberId?: string
  tenantName?: string
  teamRole?: string
  projectRoles?: Array<{ projectId: string; projectName: string; roles: string[] }>
  emailVerified?: boolean
  phoneVerified?: boolean
  twoFactorEnabled?: boolean
  tenantAccess?: {
    canUse: boolean
    reason?: string
    tenantStatus?: string
    billingStatus?: string
    planCode?: string
    seatLimit?: number
    periodStart?: string
    periodEnd?: string
    daysToExpire?: number
    hasPendingOrder: boolean
    pendingOrderNo?: string
    message?: string
  }
}

// ==================== 权限 ====================

export interface MenuNode {
  id: string
  parentId: string
  code: string
  name: string
  path?: string
  icon?: string
  visible?: boolean
  children?: MenuNode[]
}

export interface PermissionSet {
  principalType: PrincipalType
  tenantRoles: string[]
  projectRoles: string[]
  permissions: string[]
  dataScope: 'ALL' | 'TENANT' | 'PROJECT' | 'SELF'
  rbacVersion: number
}

/** 批量权限校验的返回：权限码 → 是否有 */
export type PermissionCheckResult = Record<string, boolean>

// ==================== 任务（供线 2 复用，避免各写一份） ====================

export type TaskStatus =
  | 'TODO' | 'DOING' | 'BLOCKED'
  | 'SUBMITTED' | 'DONE' | 'REJECTED' | 'REOPENED'

export interface TaskBrief {
  id: string
  taskNo: string
  taskTitle: string
  status: TaskStatus
  priority?: 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT'
  assigneeId?: string
  assigneeName?: string
  dueDate?: string
  projectId?: string
  projectName?: string
}
