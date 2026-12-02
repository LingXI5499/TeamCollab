import http from './http'

/**
 * 线 3 项目文件接口（目录 + 文件 + 上传）。
 *
 * 上传是"三步直传"：
 *   1. 秒传预检 POST /files/check-hash（命中就直接建好记录，0 字节传输）
 *   2. 取凭证  POST /files/projects/{projectId}/upload-tickets
 *   3. PUT 二进制到凭证地址 → POST /files/upload-confirmations 落元数据
 * 二进制不经过业务接口：PUT 用的是凭证上的地址，与业务鉴权无关（签名即凭证）。
 */

export interface FolderVO {
  id: string
  parentId: string
  folderName: string
  sortNo: number
  updateTime?: string
  fileCount: number
}

export interface FileVO {
  id: string
  projectId: string
  folderId: string
  fileName: string
  fileExt: string
  mimeType?: string
  fileSize: number
  fileHash?: string
  versionNo: number
  uploaderId?: string
  status: string
  updateTime: string
}

export interface UploadTicketVO {
  key: string
  uploadUrl: string
  method: string
  expiresInSeconds: number
}

export interface FileVersionVO {
  versionNo: number
  fileSize: number
  fileHash?: string
  uploaderId?: string
  changeNote?: string
  createTime: string
}

export interface FileCheckResultVO {
  hit: boolean
  file?: FileVO
  message?: string
}

export const fileApi = {
  folders: (projectId: string) => http.get<unknown, FolderVO[]>(`/projects/${projectId}/folders`),

  createFolder: (projectId: string, payload: { parentId: number | string; folderName: string }) =>
    http.post<unknown, FolderVO>(`/projects/${projectId}/folders`, payload),

  files: (projectId: string, folderId: string) =>
    http.get<unknown, FileVO[]>(`/folders/${folderId}/files`, { params: { projectId } }),

  checkHash: (payload: {
    projectId: string
    folderId: string
    fileName: string
    fileHash: string
    fileSize: number
    mimeType?: string
  }) => http.post<unknown, FileCheckResultVO>('/files/check-hash', payload),

  uploadTicket: (projectId: string, folderId: string, fileName: string) =>
    http.post<unknown, UploadTicketVO>(`/files/projects/${projectId}/upload-tickets`, null, {
      params: { folderId, fileName }
    }),

  confirmUpload: (payload: {
    projectId: string
    folderId: string
    fileName: string
    fileSize: number
    fileHash: string
    mimeType?: string
    storageKey: string
    changeNote?: string
  }) => http.post<unknown, FileVO>('/files/upload-confirmations', payload),

  downloadUrl: (fileId: string, versionNo?: number) =>
    http.get<unknown, { url: string; expiresInSeconds: string }>(`/files/${fileId}/download-url`, {
      params: { versionNo }
    }),

  previewUrl: (fileId: string) =>
    http.get<unknown, { url?: string; previewable: boolean; converting: boolean; message?: string }>(
      `/files/${fileId}/preview-url`
    ),

  versions: (fileId: string) => http.get<unknown, FileVersionVO[]>(`/files/${fileId}/versions`),

  rollback: (fileId: string, versionNo: number) =>
    http.post<unknown, FileVO>(`/files/${fileId}/versions/${versionNo}/rollback`, {}),

  remove: (fileId: string) => http.delete<unknown, void>(`/files/${fileId}`)
}
