import http from './http'
import type { PageResult } from '@/types/api'

/**
 * 站内通知接口（线 3 的通知中心）。
 * 路径与 docs/api-design.md §7 对齐：/api/notices。
 * 只能读自己的：receiverId 由后端从登录态取，前端不传。
 */
export interface NotificationVO {
  id: string
  title: string
  content: string
  channel: string
  templateCode?: string
  bizType?: string
  bizId?: string
  linkUrl?: string
  /** 1 已读 0 未读 */
  readFlag: number
  sendStatus?: string
  createTime: string
}

export const noticeApi = {
  list: (params: { readFlag?: number; page?: number; size?: number }) =>
    http.get<unknown, PageResult<NotificationVO>>('/notices', { params }),

  unreadCount: () => http.get<unknown, { unread: number }>('/notices/unread-count'),

  markRead: (id: string) => http.post<unknown, void>(`/notices/${id}/read`, {}),

  markAllRead: () => http.post<unknown, void>('/notices/read-all', {})
}

/** 通知场景字典 */
export const NOTICE_SCENE: Record<string, string> = {
  BILLING: '账单',
  TASK: '任务',
  PROJECT: '项目',
  TEAM: '团队'
}
