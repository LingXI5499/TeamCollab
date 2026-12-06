import { request, uploadFile, downloadFile, connectWebSocket } from './request'

export { connectWebSocket, downloadFile }

export const authApi = {
  login: (data: any) => request({ url: '/auth/login', method: 'POST', data }),
  register: (data: any) => request({ url: '/auth/register', method: 'POST', data }),
  me: () => request({ url: '/auth/me' }),
  changePassword: (data: any) => request({ url: '/auth/password', method: 'POST', data })
}

export const tenantApi = {
  current: () => request({ url: '/tenant' }),
  subscription: () => request({ url: '/tenant/subscription' }),

  members: () => request({ url: '/members' }),

  projects: (params: any) => request({ url: '/projects', data: params }),
  projectDetail: (id: number) => request({ url: `/projects/${id}` }),
  projectMembers: (id: number) => request({ url: `/projects/${id}/members` }),

  tasks: (params: any) => request({ url: '/tasks', data: params }),
  myTasks: (params: any) => request({ url: '/tasks/my', data: params }),
  taskDetail: (id: number) => request({ url: `/tasks/${id}` }),
  startTask: (id: number) => request({ url: `/tasks/${id}/start`, method: 'POST', data: {} }),
  completeTask: (id: number) => request({ url: `/tasks/${id}/complete`, method: 'POST', data: {} }),
  archiveTask: (id: number) => request({ url: `/tasks/${id}/archive`, method: 'POST', data: {} }),
  comments: (id: number) => request({ url: `/tasks/${id}/comments` }),
  addComment: (id: number, data: any) => request({ url: `/tasks/${id}/comments`, method: 'POST', data }),
  logs: (id: number) => request({ url: `/tasks/${id}/logs` }),

  kanban: (params: any) => request({ url: '/kanban', data: params }),
  myKanban: (params: any) => request({ url: '/kanban/my', data: params }),

  statsOverview: () => request({ url: '/stats/overview' }),
  projectStats: () => request({ url: '/stats/projects' }),
  memberStats: () => request({ url: '/stats/members' }),

  chatChannels: () => request({ url: '/chat/channels' }),
  chatMessages: (id: number, size = 50) => request({ url: `/chat/channels/${id}/messages`, data: { size } }),
  sendMessage: (id: number, data: any) => request({ url: `/chat/channels/${id}/messages`, method: 'POST', data }),
  markRead: (id: number) => request({ url: `/chat/channels/${id}/read`, method: 'POST' }),

  folders: (projectId: number) => request({ url: `/projects/${projectId}/folders` }),
  files: (projectId: number, folderId?: number) =>
    request({ url: `/projects/${projectId}/files`, data: folderId ? { folderId } : {} }),
  uploadFile: (projectId: number, folderId: number | null, filePath: string) => {
    const query = folderId ? `?folderId=${folderId}` : ''
    return uploadFile({ url: `/projects/${projectId}/files${query}`, filePath })
  },
  deleteFile: (id: number) => request({ url: `/files/${id}`, method: 'DELETE' }),
  summaries: (projectId: number) => request({ url: `/projects/${projectId}/summaries` }),
  createSummary: (projectId: number, data: any) =>
    request({ url: `/projects/${projectId}/summaries`, method: 'POST', data }),

  notifications: (unreadOnly?: boolean) =>
    request({ url: '/notifications', data: unreadOnly ? { unreadOnly } : {} }),
  unreadCount: () => request({ url: '/notifications/unread-count' }),
  readNotification: (id: number) => request({ url: `/notifications/${id}/read`, method: 'POST' }),
  readAllNotifications: () => request({ url: '/notifications/read-all', method: 'POST' }),

  billingPackages: () => request({ url: '/billing/packages' }),
  billingSubscription: () => request({ url: '/billing/subscription' }),
  billingOrders: () => request({ url: '/billing/orders' })
}
