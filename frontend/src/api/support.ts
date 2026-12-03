import http from './http'
import type { PageResult } from '@/types/api'

/**
 * 线 3 客服接口：工单与只读授权。
 * 路径与 docs/api-design.md §7 + §12.3 对齐。
 */

export interface TicketReplyVO {
  id: string
  senderId: string
  senderType: 'TENANT_MEMBER' | 'PLATFORM_ADMIN' | 'SYSTEM'
  content: string
  /** 1 表示客服内部备注，租户侧不会返回 */
  isInternal: number
  createTime: string
}

export interface TicketVO {
  id: string
  ticketNo: string
  category: string
  title: string
  content: string
  priority: string
  status: string
  submitterType: string
  assigneeId?: string
  needGrant: number
  firstResponseAt?: string
  resolveDueAt?: string
  slaStatus: string
  csat?: number
  relatedOrderNo?: string
  resolveTime?: string
  closeTime?: string
  createTime: string
  replies?: TicketReplyVO[]
}

export interface GrantVO {
  id: string
  ticketId?: string
  scope: string
  reason: string
  requestStatus: string
  status: string
  effectiveFrom: string
  effectiveTo: string
  remainMinutes?: number
  createTime: string
}

export const supportApi = {
  // ==================== 工单 ====================

  createTicket: (payload: {
    category: string
    title: string
    content: string
    priority?: string
    relatedOrderNo?: string
    needGrant?: number
  }) => http.post<unknown, TicketVO>('/support/tickets', payload),

  tickets: (params: { status?: string; category?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<TicketVO>>('/support/tickets', { params }),

  ticketDetail: (id: string) => http.get<unknown, TicketVO>(`/support/tickets/${id}`),

  replyTicket: (id: string, payload: { content: string; isInternal?: boolean }) =>
    http.post<unknown, TicketReplyVO>(`/support/tickets/${id}/replies`, payload),

  // ==================== 只读授权（租户审批） ====================

  grants: (params: { page?: number; size?: number }) =>
    http.get<unknown, PageResult<GrantVO>>('/support/grants', { params }),

  approveGrant: (id: string, approved: boolean, comment?: string) =>
    http.post<unknown, GrantVO>(`/support/grants/${id}/approve`, { approved, comment }),

  revokeGrant: (id: string) => http.delete<unknown, void>(`/support/grants/${id}`),

  // ==================== 客服工单台（平台侧） ====================

  /** 跨租户工单列表 */
  platformTickets: (params: {
    tenantId?: string
    status?: string
    category?: string
    assigneeId?: string
    page?: number
    size?: number
  }) => http.get<unknown, PageResult<TicketVO>>('/support/tickets/all', { params }),

  assignTicket: (id: string, assigneeId: string) =>
    http.post<unknown, void>(`/support/tickets/${id}/assign`, { assigneeId }),

  /** 分派下拉：平台可处理工单的账号 */
  staffOptions: () =>
    http.get<unknown, Array<{ id: string; username: string; realName?: string }>>('/support/tickets/staff-options'),

  /** 客服回复；isInternal=true 写内部备注，租户侧永远看不到 */
  staffReply: (id: string, content: string, isInternal: boolean) =>
    http.post<unknown, TicketReplyVO>(`/support/tickets/${id}/staff-replies`, { content, isInternal }),

  resolveTicket: (id: string) => http.post<unknown, void>(`/support/tickets/${id}/resolve`, {}),

  closeTicket: (id: string, csat?: number, remark?: string) =>
    http.post<unknown, void>(`/support/tickets/${id}/close`, { csat, remark }),

  /** 租户 BOSS 关闭自己的工单，服务端会校验租户与提交人 */
  closeOwnTicket: (id: string) =>
    http.post<unknown, void>(`/support/tickets/${id}/tenant-close`, {})
}

/** 工单分类字典 */
export const TICKET_CATEGORY: Record<string, string> = {
  ACCOUNT: '账号与登录',
  INVITE: '成员与邀请',
  PERMISSION: '权限问题',
  PROJECT: '项目与任务',
  PLAN: '计划与进度',
  CHAT: '群聊与通知',
  OTHER: '其他问题'
}

/** 工单状态字典 */
export const TICKET_STATUS: Record<string, { label: string; type: 'success' | 'warning' | 'danger' | 'info' | 'primary' }> = {
  OPEN: { label: '待受理', type: 'warning' },
  PROCESSING: { label: '处理中', type: 'primary' },
  WAITING: { label: '等客户回复', type: 'info' },
  RESOLVED: { label: '已解决', type: 'success' },
  CLOSED: { label: '已关闭', type: 'info' }
}

/** 优先级字典 */
export const TICKET_PRIORITY: Record<string, { label: string; type: 'success' | 'warning' | 'danger' | 'info' }> = {
  LOW: { label: '低', type: 'info' },
  NORMAL: { label: '普通', type: 'success' },
  HIGH: { label: '高', type: 'warning' },
  URGENT: { label: '紧急', type: 'danger' }
}
