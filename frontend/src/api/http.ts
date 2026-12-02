import axios, {
  type AxiosInstance,
  type AxiosError,
  type InternalAxiosRequestConfig
} from 'axios'
import type { ApiError, LoginResult } from '@/types/api'

/**
 * HTTP 客户端：全项目唯一的请求出口。
 *
 * 三件事在这里统一做，业务代码不要重复实现：
 * 1. 注入 Authorization / X-Tenant-Id / X-Trace-Id
 * 2. 401 自动刷新：用 refresh token 换新 access，抢占式只刷一次，其余请求排队重放
 * 3. 错误统一转成 HttpError，页面只关心 message
 *
 * 注意：后端成功响应**不套壳**，所以 response 拦截器直接返回 response.data。
 */

const ACCESS_KEY = 'tc.accessToken'
const REFRESH_KEY = 'tc.refreshToken'
const TENANT_KEY = 'tc.tenantId'
const PROJECT_KEY = 'tc.activeProjectId'

export const tokenStore = {
  getAccess: () => localStorage.getItem(ACCESS_KEY) || '',
  getRefresh: () => localStorage.getItem(REFRESH_KEY) || '',
  getTenant: () => localStorage.getItem(TENANT_KEY) || '',
  getProject: () => localStorage.getItem(PROJECT_KEY) || '',
  saveProject(projectId: string) {
    localStorage.setItem(PROJECT_KEY, projectId)
  },
  save(access: string, refresh: string) {
    localStorage.setItem(ACCESS_KEY, access)
    localStorage.setItem(REFRESH_KEY, refresh)
  },
  clearProject() {
    localStorage.removeItem(PROJECT_KEY)
  },
  saveAccess(access: string) {
    localStorage.setItem(ACCESS_KEY, access)
  },
  saveTenant(tenantId: string) {
    localStorage.setItem(TENANT_KEY, tenantId)
  },
  clear() {
    localStorage.removeItem(ACCESS_KEY)
    localStorage.removeItem(REFRESH_KEY)
    localStorage.removeItem(TENANT_KEY)
    localStorage.removeItem(PROJECT_KEY)
  }
}

/** 带状态码与业务码的错误，页面 catch 后直接取 message 展示 */
export class HttpError extends Error {
  code: number
  traceId?: string

  constructor(message: string, code: number, traceId?: string) {
    super(message)
    this.name = 'HttpError'
    this.code = code
    this.traceId = traceId
  }
}

const http: AxiosInstance = axios.create({
  baseURL: '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
})

// ==================== 请求：注入认证与租户 ====================
http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const access = tokenStore.getAccess()
  if (access) {
    config.headers.Authorization = `Bearer ${access}`
  }
  const tenantId = tokenStore.getTenant()
  if (tenantId) {
    config.headers['X-Tenant-Id'] = tenantId
  }
  // 项目上下文只注入项目域接口，避免 /users/me 等全局接口被旧项目拦成 403
  const projectId = localStorage.getItem(PROJECT_KEY)
  const url = typeof config.url === 'string' ? config.url : ''
  const projectScoped = url.startsWith('/projects/')
    || url.startsWith('/channels/')
    || url.startsWith('/plans')
    || url.startsWith('/tasks')
    || url.startsWith('/files')
    || url.startsWith('/docs')
    || url.startsWith('/storage')
    || (url.startsWith('/reports/') && !url.startsWith('/reports/workbench'))
  if (projectScoped && projectId && !config.headers['X-Project-Id']) {
    config.headers['X-Project-Id'] = projectId
  }
  // 链路 ID：后端日志按它串一次请求
  config.headers['X-Trace-Id'] = randomTraceId()
  return config
})

// ==================== 401 刷新（单飞 + 排队） ====================

let refreshing = false
/** 刷新期间挂起的请求，刷新成功后统一重放 */
let waiters: Array<(token: string | null) => void> = []

function flushWaiters(token: string | null) {
  waiters.forEach((resolve) => resolve(token))
  waiters = []
}

async function doRefresh(): Promise<string | null> {
  const refreshToken = tokenStore.getRefresh()
  if (!refreshToken) return null
  try {
    // 用裸 axios，避免走自己的拦截器造成递归
    const { data } = await axios.put<LoginResult>(
      '/api/sessions/current',
      { refreshToken },
      { headers: { 'Content-Type': 'application/json' } }
    )
    tokenStore.saveAccess(data.accessToken)
    if (data.refreshToken) tokenStore.save(data.accessToken, data.refreshToken)
    return data.accessToken
  } catch {
    return null
  }
}

function redirectToLogin() {
  tokenStore.clear()
  // 用 replace 避免用户点后退又回到需要登录的页面
  if (!location.pathname.startsWith('/login')) {
    const redirect = encodeURIComponent(location.pathname + location.search)
    location.replace(`/login?redirect=${redirect}`)
  }
}

// ==================== 响应：不套壳 + 统一错误 ====================
http.interceptors.response.use(
  (response) => response.data,
  async (error: AxiosError<ApiError>) => {
    const status = error.response?.status ?? 0
    const body = error.response?.data
    const original = error.config as InternalAxiosRequestConfig & { _retried?: boolean }

    // 401：尝试刷新并重放一次；刷新失败才踢回登录页
    if (status === 401 && original && !original._retried) {
      original._retried = true

      if (refreshing) {
        // 已有请求在刷新，排队等结果
        const token = await new Promise<string | null>((resolve) => waiters.push(resolve))
        if (!token) redirectToLogin()
        if (token) original.headers.Authorization = `Bearer ${token}`
        return token ? http(original) : Promise.reject(new HttpError('登录已失效', 401))
      }

      refreshing = true
      const token = await doRefresh()
      refreshing = false
      flushWaiters(token)

      if (!token) {
        redirectToLogin()
        return Promise.reject(new HttpError('登录已失效，请重新登录', 401))
      }
      original.headers.Authorization = `Bearer ${token}`
      return http(original)
    }

    // 403：无权限，不踢人，交给页面提示
    const message = body?.message || defaultMessage(status)
    if (status === 403) {
      // 不跳转，页面自己决定是弹提示还是跳 403 页
      return Promise.reject(new HttpError(message, 403, body?.traceId))
    }

    return Promise.reject(new HttpError(message, status || 500, body?.traceId))
  }
)

function defaultMessage(status: number): string {
  switch (status) {
    case 400: return '请求参数有误'
    case 401: return '登录已失效'
    case 403: return '无权限'
    case 404: return '资源不存在'
    case 409: return '当前状态不允许该操作'
    case 429: return '操作过于频繁，请稍后再试'
    default:  return '服务异常，请稍后重试'
  }
}

function randomTraceId(): string {
  // 简单即可，只要能在日志里串起来
  return Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4)
}

export default http
