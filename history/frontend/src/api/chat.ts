import http from './http'
import type { PageResult } from '@/types/api'

/**
 * 线 3 群聊接口。
 * 发送走 REST（落库 + 幂等 + 限流），下行推送走 WebSocket（见 useChatSocket）。
 */

export interface ChatChannelVO {
  id: string
  projectId: string
  channelCode: string
  channelName: string
  channelType: 'PROJECT' | 'TOPIC'
  status: string
  updateTime?: string
  unread: number
}

export interface ChatMessageVO {
  id: string
  channelId: string
  senderId: string
  msgType: string
  content?: string | null
  attachmentId?: string
  replyToId?: string
  mentionJson?: string
  clientMsgId: string
  isDeleted: number
  createTime: string
}

export interface ChatSliceVO {
  items: ChatMessageVO[]
  hasMore: boolean
  maxId?: string
  minId?: string
}

export const chatApi = {
  channels: (projectId: string) => http.get<unknown, ChatChannelVO[]>(`/projects/${projectId}/channels`),

  createChannel: (projectId: string, payload: { channelCode: string; channelName: string }) =>
    http.post<unknown, ChatChannelVO>(`/projects/${projectId}/channels`, payload),

  /** beforeId 往前翻历史；afterId 断线补齐 */
  messages: (channelId: string, params: { beforeId?: string; afterId?: string; size?: number }) =>
    http.get<unknown, ChatSliceVO>(`/channels/${channelId}/messages`, { params }),

  send: (
    channelId: string,
    payload: {
      msgType?: string
      content: string
      replyToId?: string
      mentionIds?: string[]
      clientMsgId: string
    }
  ) => http.post<unknown, ChatMessageVO>(`/channels/${channelId}/messages`, payload),

  recall: (channelId: string, messageId: string) =>
    http.delete<unknown, void>(`/channels/${channelId}/messages/${messageId}`),

  updateReadCursor: (channelId: string, lastReadMessageId: string) =>
    http.put<unknown, void>(`/channels/${channelId}/read-cursor`, { lastReadMessageId })
}

/** 未读列表（供后续消息中心用） */
export type ChatChannelPage = PageResult<ChatChannelVO>
