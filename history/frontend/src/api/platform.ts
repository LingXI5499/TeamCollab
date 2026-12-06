import http from './http'
import type { PageResult } from '@/types/api'
import type { InvoiceVO, OrderVO, PlanVO, RefundVO } from '@/types/billing'

/**
 * 平台运营接口（线 3 平台域）。
 *
 * 权限码分得很细，页面按自己的动作引对应的函数：
 *   platform:order:view           看单与退款
 *   platform:order:refund:review  客服初审
 *   platform:order:refund:approve 超管终审（独有）
 *   platform:order:manage         关单、对账处理、催收干预
 *   platform:plan:manage          套餐维护
 *   platform:finance:invoice:*    发票
 */

export interface ReconDiffVO {
  id: string
  diffNo: string
  channel: string
  tradeNo: string
  orderNo?: string
  diffType: string
  amount: number
  status: string
  handlerId?: string
  handleRemark?: string
  createTime: string
}

export interface DunningTaskVO {
  id: string
  tenantId: string
  orderNo: string
  stage: string
  channel: string
  status: string
  remindCount: number
  nextRunAt?: string
  lastSentAt?: string
  note?: string
  createTime: string
}

export const platformApi = {
  // ==================== 订单 ====================
  orders: (params: {
    tenantId?: string
    status?: string
    orderType?: string
    page?: number
    size?: number
  }) => http.get<unknown, PageResult<OrderVO>>('/platform/orders', { params }),

  closeOrder: (id: string) => http.post<unknown, void>(`/platform/orders/${id}/close`, {}),

  /** 平台代租户下单：服务端固定 TEAM / ¥200 / 20 席 / 30 天 */
  createOrder: (payload: { tenantId: string; idempotencyKey?: string }) =>
    http.post<unknown, OrderVO>('/platform/orders', payload),

  // ==================== 退款工作台 ====================
  refunds: (params: { tenantId?: string; status?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<RefundVO>>('/platform/refunds', { params }),

  refundDetail: (refundNo: string) => http.get<unknown, RefundVO>(`/platform/refunds/${refundNo}`),

  /** 客服初审：核订单有效性、凭证、是否已开票，不改金额 */
  review: (refundNo: string, approved: boolean, comment?: string) =>
    http.post<unknown, RefundVO>(`/platform/refunds/${refundNo}/review`, { approved, comment }),

  /** 超管终审：可下调金额（不能超过服务端算出的上限），通过后发起原路退回 */
  approve: (refundNo: string, approved: boolean, amount?: number, comment?: string) =>
    http.post<unknown, RefundVO>(`/platform/refunds/${refundNo}/approve`, {
      approved,
      amount,
      comment
    }),

  // ==================== 套餐 ====================
  plans: () => http.get<unknown, PlanVO[]>('/platform/plans'),

  createPlan: (payload: {
    planCode: string
    planName: string
    monthlyPrice: number
    yearDiscount?: number
    seatLimit: number
    seatPrice?: number
    projectLimit?: number
    auditDays?: number
    customRoleLimit?: number
    storageGb?: number
    apiLimit?: number
    trialDays?: number
  }) => http.post<unknown, PlanVO>('/platform/plans', payload),

  /** 只改权益，不动价格（改价会生成新版本，历史订单按老版本履约） */
  updatePlan: (id: string, payload: Record<string, unknown>) =>
    http.put<unknown, PlanVO>(`/platform/plans/${id}`, payload),

  /** 改价：生成新版本并下架旧版本 */
  changePlanPrice: (
    id: string,
    payload: { monthlyPrice: number; yearDiscount: number; seatPrice: number; effectiveFrom?: string }
  ) => http.put<unknown, PlanVO>(`/platform/plans/${id}/price`, payload),

  // ==================== 发票 ====================
  invoices: (params: {
    tenantId?: string
    orderNo?: string
    status?: string
    page?: number
    size?: number
  }) => http.get<unknown, PageResult<InvoiceVO>>('/platform/invoices', { params }),

  issueInvoice: (payload: {
    orderNo: string
    invoiceType: string
    title: string
    taxNo?: string
    taxRate?: number
    invoiceNo?: string
  }) => http.post<unknown, InvoiceVO>('/platform/invoices', payload),

  voidInvoice: (id: string, reason: string) =>
    http.post<unknown, InvoiceVO>(`/platform/invoices/${id}/void`, { reason }),

  // ==================== 对账 ====================
  importBills: (payload: {
    channel: string
    bills: Array<{
      tradeNo: string
      billType: string
      amount: number
      fee?: number
      billTime: string
      rawBody?: string
    }>
  }) => http.post<unknown, { imported: number; newDiffs: number }>('/platform/reconcile', payload),

  reconDiffs: (params: { status?: string; channel?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<ReconDiffVO>>('/platform/reconcile/diffs', { params }),

  resolveDiff: (id: string, status: 'RESOLVED' | 'IGNORED', remark: string) =>
    http.patch<unknown, void>(`/platform/reconcile/diffs/${id}`, { status, remark }),

  openDiffCount: () => http.get<unknown, { open: number }>('/platform/reconcile/open-count'),

  // ==================== 催收 ====================
  dunningTasks: (params: {
    tenantId?: string
    status?: string
    stage?: string
    page?: number
    size?: number
  }) => http.get<unknown, PageResult<DunningTaskVO>>('/platform/dunning-tasks', { params }),

  remindDunning: (id: string) => http.post<unknown, void>(`/platform/dunning-tasks/${id}/reminders`, {}),

  patchDunning: (id: string, status: 'PENDING' | 'SKIPPED', note: string) =>
    http.patch<unknown, void>(`/platform/dunning-tasks/${id}`, { status, note })
}

export interface PlatformLogVO {
  id: string
  tenantId?: string
  tenantName?: string
  logType: string
  action: string
  actorType?: string
  actorId?: string
  actorName?: string
  targetType?: string
  targetId?: string
  result?: string
  ip?: string
  createTime: string
  detailJson?: string
}

export const platformLogApi = {
  // 平台操作日志 / 审计日志共用一个只读接口，靠 logType 区分
  query: (params: {
    tenantId?: string
    logType?: string
    action?: string
    actorType?: string
    from?: string
    to?: string
    page: number
    size: number
  }) => http.get<unknown, PageResult<PlatformLogVO>>('/platform/audit-logs', { params })
}

/** 平台租户元数据（不读团队业务正文） */
export interface PlatformTenantVO {
  id: string
  tenantCode: string
  tenantName: string
  industry?: string
  planCode: string
  planName: string
  seatLimit: number
  seatUsed: number
  ownerName: string
  ownerEmail?: string
  status: string
  billingStatus: string
  lifecycleStage: string
  trialEnd?: string
  renewDate?: string
  mrr: number
  activatedAt?: string
  initializedAt?: string
  firstProjectAt?: string
  createTime?: string
  updateTime?: string
}

export interface PlatformTenantApplyVO {
  id: string
  applyNo: string
  tenantId?: string
  teamName: string
  industry?: string
  ownerName: string
  ownerEmail: string
  planCode: string
  seatCount: number
  source: string
  status: string
  rejectReason?: string
  applyTime?: string
  reviewTime?: string
}

export interface PlatformDashboardVO {
  tenantTotal: number
  activeTenants: number
  trialTenants: number
  pendingTenants: number
  paidTenants: number
  seatUsed: number
  seatLimit: number
  mrr: number
  pendingOrders: number
  pendingRefunds: number
  paidOrders: number
  planDistribution: Array<{ planCode: string; planName: string; tenantCount: number }>
  lifecycle: Array<{ stage: string; tenantCount: number }>
  recentTenants: PlatformTenantVO[]
}

export interface PlatformTemplateVO {
  id: string
  tmplCode: string
  tmplName: string
  version: number
  status: number
  contentJson?: string
  publishStatus: string
  planScope?: string
  changelog?: string
  sourceVersion?: number
  publishedAt?: string
  publishedBy?: string
  createTime?: string
  updateTime?: string
}

// ==================== 平台运营：看板、租户、开通 ====================
export const platformOpsApi = {
  dashboard: () => http.get<unknown, PlatformDashboardVO>('/platform/dashboard'),

  tenants: (params: { keyword?: string; status?: string; planCode?: string; page: number; size: number }) =>
    http.get<unknown, PageResult<PlatformTenantVO>>('/platform/tenants', { params }),

  tenantDetail: (id: string) => http.get<unknown, PlatformTenantVO>(`/platform/tenants/${id}`),

  createTenant: (payload: {
    tenantName: string
    industry?: string
    ownerName: string
    ownerEmail?: string
  }) => http.post<unknown, PlatformTenantVO>('/platform/tenants', payload),

  updateTenant: (id: string, payload: {
    tenantName: string
    industry?: string
    ownerName: string
    ownerEmail?: string
  }) => http.put<unknown, PlatformTenantVO>(`/platform/tenants/${id}`, payload),

  updateTenantStatus: (id: string, status: 'ACTIVE' | 'SUSPENDED') =>
    http.put<unknown, PlatformTenantVO>(`/platform/tenants/${id}/status`, { status }),

  applies: (params: { status?: string; page: number; size: number }) =>
    http.get<unknown, PageResult<PlatformTenantApplyVO>>('/platform/tenant-applies', { params }),

  createApply: (payload: {
    teamName: string
    industry?: string
    ownerName: string
    ownerEmail: string
    planCode: string
    seatCount: number
  }) => http.post<unknown, PlatformTenantApplyVO>('/platform/tenant-applies', payload),

  approveApply: (id: string) => http.post<unknown, PlatformTenantVO>(`/platform/tenant-applies/${id}/approve`, {}),

  rejectApply: (id: string, reason: string) =>
    http.post<unknown, void>(`/platform/tenant-applies/${id}/reject`, { reason }),

  // ==================== 平台项目模板 ====================
  templates: (params: { keyword?: string; publishStatus?: string; page: number; size: number }) =>
    http.get<unknown, PageResult<PlatformTemplateVO>>('/platform/project-templates', { params }),

  templateDetail: (id: string) => http.get<unknown, PlatformTemplateVO>(`/platform/project-templates/${id}`),

  createTemplateVersion: (id: string) =>
    http.post<unknown, PlatformTemplateVO>(`/platform/project-templates/${id}/versions`, {}),

  saveTemplateDraft: (id: string, payload: { tmplName: string; contentJson: string; changelog?: string }) =>
    http.put<unknown, PlatformTemplateVO>(`/platform/project-templates/${id}`, payload),

  publishTemplate: (id: string) =>
    http.post<unknown, PlatformTemplateVO>(`/platform/project-templates/${id}/publish`, {}),

  offlineTemplate: (id: string) =>
    http.post<unknown, PlatformTemplateVO>(`/platform/project-templates/${id}/offline`, {})
}

/** 对账差异类型字典 */
export const DIFF_TYPE: Record<string, string> = {
  MISSING_ORDER: '账单有、本地无单',
  MISSING_BILL: '本地有单、账单无',
  AMOUNT_MISMATCH: '金额不一致'
}

/** 催收阶段字典 */
export const DUNNING_STAGE: Record<string, string> = {
  T7: '到期前 7 天',
  T3: '到期前 3 天',
  T1: '到期前 1 天',
  O1: '逾期 1 天',
  O7: '逾期 7 天',
  SUSPEND: '逾期 8 天（停服）'
}
