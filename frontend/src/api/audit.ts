import http from './http'
import type { PageResult } from '@/types/api'
import type { ExportTaskVO } from '@/types/billing'

/**
 * 审计与导出接口。
 * 审计只读（没有删除/修改入口），导出走异步任务并需要二次确认。
 */

export interface OperationLogVO {
  id: string
  logType: string
  tenantId?: string
  actorType: string
  actorId?: string
  action: string
  objectType?: string
  objectId?: string
  result: string
  ip?: string
  traceId?: string
  remark?: string
  createTime: string
}

export interface AuditQuery {
  logType?: string
  action?: string
  actorType?: string
  from?: string
  to?: string
  page?: number
  size?: number
}

export const auditApi = {
  /** 租户审计：租户由登录态决定，前端不传 tenantId */
  list: (params: AuditQuery) => http.get<unknown, PageResult<OperationLogVO>>('/audit-logs', { params }),

  /** 平台审计：可跨租户，tenantId 由后端按权限处理 */
  platformList: (params: AuditQuery & { tenantId?: string }) =>
    http.get<unknown, PageResult<OperationLogVO>>('/platform/audit-logs', { params }),

  /** 导出取证：confirm 必须为 true，否则后端 400 */
  exportTenant: () => http.post<unknown, ExportTaskVO>('/audit-logs/export', null, { params: { confirm: true } }),

  exportPlatform: () =>
    http.post<unknown, ExportTaskVO>('/platform/audit-logs/export', null, { params: { confirm: true } })
}

export const exportApi = {
  list: (params: { page?: number; size?: number }) =>
    http.get<unknown, PageResult<ExportTaskVO>>('/exports', { params }),

  detail: (id: string) => http.get<unknown, ExportTaskVO>(`/exports/${id}`),

  downloadUrl: (id: string) =>
    http.get<unknown, { url: string; expiresInSeconds: string }>(`/exports/${id}/download-url`),

  /** 通用创建：AUDIT_LOG / ORDER_LIST / WIKI_PACKAGE */
  create: (payload: { exportType: string; format?: string; bizId?: string; paramsJson?: string }) =>
    http.post<unknown, ExportTaskVO>('/exports', payload)
}

/** 日志类型字典 */
export const LOG_TYPE: Record<string, string> = {
  OPERATION: '业务操作',
  SECURITY: '安全事件',
  AUTH: '登录认证'
}

/** 操作主体字典 */
export const ACTOR_TYPE: Record<string, string> = {
  TENANT_MEMBER: '团队成员',
  PLATFORM_ADMIN: '平台账号',
  SYSTEM: '系统',
  CHANNEL: '支付渠道'
}

/** 导出类型字典 */
export const EXPORT_TYPE: Record<string, string> = {
  AUDIT_LOG: '审计日志',
  ORDER_LIST: '订单流水',
  WIKI_PACKAGE: '文档库打包',
  PROJECT_REPORT: '项目报告',
  TASK_LIST: '任务清单',
  MEMBER_LOAD: '成员负载',
  TENANT_DATA: '租户数据'
}

/** 导出状态字典 */
export const EXPORT_STATUS: Record<string, { label: string; type: 'success' | 'warning' | 'danger' | 'info' }> = {
  PENDING: { label: '排队中', type: 'info' },
  RUNNING: { label: '生成中', type: 'warning' },
  SUCCESS: { label: '已完成', type: 'success' },
  FAILED: { label: '失败', type: 'danger' },
  EXPIRED: { label: '已过期', type: 'info' }
}
