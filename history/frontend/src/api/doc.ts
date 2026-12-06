import http from './http'

/**
 * 线 3 协作文档接口。
 *
 * 三件事必须分清：
 *   1. content_json 是唯一真相（ProseMirror 块结构），content_html 只是服务端派生的只读渲染
 *   2. 保存草稿带 version 乐观锁；发布才落历史版本
 *   3. 协同编辑走 /ws/docs（Yjs 二进制帧），REST 只负责拉初始内容与定期落库
 */

export interface DocTreeVO {
  id: string
  parentId: string
  title: string
  status: string
  versionNo: number
  editorId?: string
  sortNo: number
  updateTime?: string
}

export interface DocDetailVO {
  id: string
  projectId: string
  parentId: string
  title: string
  /** 块结构（ProseMirror JSON） */
  contentJson: unknown
  contentHtml: string
  status: string
  versionNo: number
  editorId?: string
  updateTime: string
  openComments: number
}

export interface DocVersionVO {
  id: string
  versionNo: number
  title: string
  editorId?: string
  changeNote?: string
  createTime: string
  diff?: string[]
}

export interface DocCommentVO {
  id: string
  docId: string
  blockId?: string
  authorId: string
  content: string
  replyToId?: string
  resolved: number
  resolvedBy?: string
  resolvedAt?: string
  createTime: string
}

export interface DocSearchItemVO {
  id: string
  projectId: string
  title: string
  highlight: string
  versionNo: number
}

export const docApi = {
  tree: (projectId: string) => http.get<unknown, DocTreeVO[]>(`/projects/${projectId}/docs`),

  create: (projectId: string, payload: { parentId?: string; title: string }) =>
    http.post<unknown, DocDetailVO>(`/projects/${projectId}/docs`, payload),

  detail: (docId: string) => http.get<unknown, DocDetailVO>(`/docs/${docId}`),

  /** 保存草稿：整篇覆盖 + version 乐观锁 */
  save: (docId: string, payload: { contentJson: unknown; version: number }) =>
    http.put<unknown, { version: number; savedAt: string }>(`/docs/${docId}/content`, payload),

  publish: (docId: string, changeNote?: string) =>
    http.post<unknown, DocVersionVO>(`/docs/${docId}/versions`, { changeNote }),

  versions: (docId: string, params?: { from?: number; to?: number; limit?: number }) =>
    http.get<unknown, DocVersionVO[]>(`/docs/${docId}/versions`, { params }),

  comments: (docId: string) => http.get<unknown, DocCommentVO[]>(`/docs/${docId}/comments`),

  addComment: (docId: string, payload: { content: string; blockId?: string; replyToId?: string }) =>
    http.post<unknown, DocCommentVO>(`/docs/${docId}/comments`, payload),

  resolveComment: (docId: string, commentId: string, resolved: boolean) =>
    http.put<unknown, DocCommentVO>(`/docs/${docId}/comments/${commentId}`, { resolved }),

  search: (projectId: string, keyword: string) =>
    http.get<unknown, DocSearchItemVO[]>(`/projects/${projectId}/docs/search`, { params: { q: keyword } }),

  /** 整库导出：异步任务，返回 export task */
  exportProject: (projectId: string) =>
    http.get<unknown, { id: string; taskNo: string }>(`/projects/${projectId}/docs/export`)
}
