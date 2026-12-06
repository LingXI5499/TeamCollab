import request, { downloadFile } from './request'

export const authApi = {
  platformLogin: (data: any) => request.post<any, any>('/platform/auth/login', data),
  login: (data: any) => request.post<any, any>('/auth/login', data),
  register: (data: any) => request.post<any, any>('/auth/register', data),
  me: () => request.get<any, any>('/auth/me'),
  changePassword: (data: any) => request.post<any, any>('/auth/password', data)
}

export const platformApi = {
  stats: () => request.get<any, any>('/platform/stats'),
  tenants: (params: any) => request.get<any, any>('/platform/tenants', { params }),
  tenantDetail: (id: number) => request.get<any, any>(`/platform/tenants/${id}`),
  createTenant: (data: any) => request.post<any, any>('/platform/tenants', data),
  updateTenant: (id: number, data: any) => request.put<any, any>(`/platform/tenants/${id}`, data),
  updateTenantStatus: (id: number, status: string) =>
    request.post<any, any>(`/platform/tenants/${id}/status`, null, { params: { status } }),
  packages: () => request.get<any, any>('/platform/packages'),
  createPackage: (data: any) => request.post<any, any>('/platform/packages', data),
  updatePackage: (id: number, data: any) => request.put<any, any>(`/platform/packages/${id}`, data),
  disablePackage: (id: number) => request.delete<any, any>(`/platform/packages/${id}`),
  orders: (params: any) => request.get<any, any>('/platform/orders', { params }),
  refunds: (params: any) => request.get<any, any>('/platform/refunds', { params }),
  auditRefund: (id: number, data: any) => request.post<any, any>(`/platform/refunds/${id}/audit`, data)
}

export const tenantApi = {
  current: () => request.get<any, any>('/tenant'),
  updateTenant: (data: any) => request.put<any, any>('/tenant', data),
  subscription: () => request.get<any, any>('/tenant/subscription'),

  members: () => request.get<any, any>('/members'),
  createMember: (data: any) => request.post<any, any>('/members', data),
  updateMember: (id: number, data: any) => request.put<any, any>(`/members/${id}`, data),
  disableMember: (id: number) => request.delete<any, any>(`/members/${id}`),
  inviteMember: (data: any) => request.post<any, any>('/members/invite', data),
  invites: () => request.get<any, any>('/members/invites'),

  departments: () => request.get<any, any>('/departments'),
  createDepartment: (data: any) => request.post<any, any>('/departments', data),
  updateDepartment: (id: number, data: any) => request.put<any, any>(`/departments/${id}`, data),
  deleteDepartment: (id: number) => request.delete<any, any>(`/departments/${id}`),

  positions: () => request.get<any, any>('/positions'),
  createPosition: (data: any) => request.post<any, any>('/positions', data),
  updatePosition: (id: number, data: any) => request.put<any, any>(`/positions/${id}`, data),
  deletePosition: (id: number) => request.delete<any, any>(`/positions/${id}`),

  dictTypes: () => request.get<any, any>('/dicts/types'),
  createDictType: (data: any) => request.post<any, any>('/dicts/types', data),
  updateDictType: (id: number, data: any) => request.put<any, any>(`/dicts/types/${id}`, data),
  deleteDictType: (id: number) => request.delete<any, any>(`/dicts/types/${id}`),
  dictItems: (params: any) => request.get<any, any>('/dicts/items', { params }),
  createDictItem: (data: any) => request.post<any, any>('/dicts/items', data),
  updateDictItem: (id: number, data: any) => request.put<any, any>(`/dicts/items/${id}`, data),
  deleteDictItem: (id: number) => request.delete<any, any>(`/dicts/items/${id}`),

  projects: (params: any) => request.get<any, any>('/projects', { params }),
  projectDetail: (id: number) => request.get<any, any>(`/projects/${id}`),
  createProject: (data: any) => request.post<any, any>('/projects', data),
  updateProject: (id: number, data: any) => request.put<any, any>(`/projects/${id}`, data),
  archiveProject: (id: number) => request.delete<any, any>(`/projects/${id}`),
  projectMembers: (id: number) => request.get<any, any>(`/projects/${id}/members`),
  addProjectMember: (id: number, data: any) => request.post<any, any>(`/projects/${id}/members`, data),
  removeProjectMember: (id: number, userId: number) =>
    request.delete<any, any>(`/projects/${id}/members/${userId}`),

  tasks: (params: any) => request.get<any, any>('/tasks', { params }),
  myTasks: (params: any) => request.get<any, any>('/tasks/my', { params }),
  taskDetail: (id: number) => request.get<any, any>(`/tasks/${id}`),
  createTask: (data: any) => request.post<any, any>('/tasks', data),
  updateTask: (id: number, data: any) => request.put<any, any>(`/tasks/${id}`, data),
  assignTask: (id: number, data: any) => request.post<any, any>(`/tasks/${id}/assign`, data),
  startTask: (id: number) => request.post<any, any>(`/tasks/${id}/start`, {}),
  completeTask: (id: number) => request.post<any, any>(`/tasks/${id}/complete`, {}),
  archiveTask: (id: number) => request.post<any, any>(`/tasks/${id}/archive`, {}),
  comments: (id: number) => request.get<any, any>(`/tasks/${id}/comments`),
  addComment: (id: number, data: any) => request.post<any, any>(`/tasks/${id}/comments`, data),
  logs: (id: number) => request.get<any, any>(`/tasks/${id}/logs`),

  kanban: (params: any) => request.get<any, any>('/kanban', { params }),
  myKanban: (params: any) => request.get<any, any>('/kanban/my', { params }),

  statsOverview: () => request.get<any, any>('/stats/overview'),
  projectStats: () => request.get<any, any>('/stats/projects'),
  memberStats: () => request.get<any, any>('/stats/members'),

  chatChannels: () => request.get<any, any>('/chat/channels'),
  chatMessages: (id: number, size = 50) =>
    request.get<any, any>(`/chat/channels/${id}/messages`, { params: { size } }),
  sendMessage: (id: number, data: any) => request.post<any, any>(`/chat/channels/${id}/messages`, data),
  markRead: (id: number) => request.post<any, any>(`/chat/channels/${id}/read`),

  folders: (projectId: number) => request.get<any, any>(`/projects/${projectId}/folders`),
  createFolder: (projectId: number, data: any) =>
    request.post<any, any>(`/projects/${projectId}/folders`, data),
  deleteFolder: (projectId: number, folderId: number) =>
    request.delete<any, any>(`/projects/${projectId}/folders/${folderId}`),
  files: (projectId: number, folderId?: number) =>
    request.get<any, any>(`/projects/${projectId}/files`, { params: folderId ? { folderId } : {} }),
  uploadFile: (projectId: number, folderId: number | null, file: File) => {
    const form = new FormData()
    form.append('file', file)
    const query = folderId ? `?folderId=${folderId}` : ''
    return request.post<any, any>(`/projects/${projectId}/files${query}`, form)
  },
  downloadFile: (id: number, name: string) => downloadFile(id, name),
  deleteFile: (id: number) => request.delete<any, any>(`/files/${id}`),
  summaries: (projectId: number) => request.get<any, any>(`/projects/${projectId}/summaries`),
  createSummary: (projectId: number, data: any) =>
    request.post<any, any>(`/projects/${projectId}/summaries`, data),
  updateSummary: (id: number, data: any) => request.put<any, any>(`/summaries/${id}`, data),
  deleteSummary: (id: number) => request.delete<any, any>(`/summaries/${id}`),

  notifications: (unreadOnly?: boolean) =>
    request.get<any, any>('/notifications', { params: unreadOnly ? { unreadOnly } : {} }),
  unreadCount: () => request.get<any, any>('/notifications/unread-count'),
  readNotification: (id: number) => request.post<any, any>(`/notifications/${id}/read`),
  readAllNotifications: () => request.post<any, any>('/notifications/read-all'),

  billingPackages: () => request.get<any, any>('/billing/packages'),
  billingSubscription: () => request.get<any, any>('/billing/subscription'),
  billingOrders: () => request.get<any, any>('/billing/orders'),
  createOrder: (data: any) => request.post<any, any>('/billing/orders', data),
  payOrder: (id: number) => request.post<any, any>(`/billing/orders/${id}/pay`),
  billingRefunds: () => request.get<any, any>('/billing/refunds'),
  createRefund: (data: any) => request.post<any, any>('/billing/refunds', data)
}
