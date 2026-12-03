import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    perm?: string | string[]
    requiresAuth?: boolean
    layout?: string
    logType?: 'OPERATION' | 'AUDIT'
  }
}
