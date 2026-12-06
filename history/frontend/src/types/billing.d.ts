/**
 * 线 3（商业化）的契约类型。
 *
 * 与后端 VO 一一对应，字段名不改写——改名的代价是每处都要人肉对照。
 * 金额统一是 number（后端 BigDecimal 直出，页面只做展示与格式化）；
 * ID 统一是 string（雪花 ID 超出 JS 安全整数，后端已序列化成字符串）。
 */

/** 套餐（在售版本） */
export interface PlanVO {
  id: string
  planCode: string
  planName: string
  monthlyPrice: number
  /** 年付折扣系数，0.8 表示八折；1 表示不打折 */
  yearDiscount: number
  seatLimit: number
  seatPrice: number
  projectLimit: number
  auditDays: number
  customRoleLimit: number
  storageGb: number
  apiLimit: number
  trialDays: number
  planVersion: number
  /** 1 在售 0 下架 */
  status: number
  effectiveFrom?: string
}

/** 当前权益（tenant_subscription 最新 ACTIVE 快照） */
export interface SubscriptionVO {
  id: string
  planCode: string
  planVersion: number
  seatLimit: number
  projectLimit: number
  featureJson?: string
  periodStart: string
  periodEnd: string
  status: string
  /** 距到期天数，负数表示已过期 */
  daysToExpire?: number
  sourceOrderNo?: string
}

/** 订单 */
export interface OrderVO {
  id: string
  orderNo: string
  tenantId: string
  orderType: 'NEW' | 'RENEW' | 'SEAT_EXPAND'
  planCode: string
  planVersion: number
  billingMonths: number
  seatCount: number
  extraSeatCount: number
  subtotal: number
  discount: number
  couponAmount: number
  payableAmount: number
  currency: string
  channel: string
  status: string
  grantStatus: string
  periodStart: string
  periodEnd: string
  paidTime?: string
  createTime: string
  refundedAmount?: number
}

/** 退款单 */
export interface RefundVO {
  id: string
  refundNo: string
  orderNo: string
  amount: number
  refundAmount: number
  usedAmount: number
  discountBack: number
  /** 券抵扣部分：记录在案但不退给客户 */
  couponAmount: number
  /** 渠道手续费，当前恒为 0 */
  fee?: number
  reason: string
  reasonCode?: string
  note?: string
  way: 'ORIGINAL' | 'BANK'
  status: string
  applicantType: string
  reviewerId?: string
  approverId?: string
  rejectReason?: string
  appliedTime: string
  reviewedTime?: string
  approvedTime?: string
  refundedTime?: string
}

/** 发票 */
export interface InvoiceVO {
  id: string
  orderNo: string
  invoiceNo?: string
  invoiceType: string
  title: string
  taxNo?: string
  amount: number
  taxRate: number
  taxAmount: number
  status: string
  redOfInvoiceId?: string
  issuedTime?: string
  createTime: string
}

/** 下单请求体：金额不在里面——服务端重算，前端传金额没有意义也不安全 */
export interface OrderCreatePayload {
  // MVP 固定单套餐，前端只传幂等键；其余字段由后端固定
  idempotencyKey: string
}

export interface TenantAccessVO {
  canUse: boolean
  reason?: 'TENANT_DISABLED' | 'NO_SUBSCRIPTION' | 'EXPIRED'
  tenantStatus?: string
  billingStatus?: string
  planCode?: string
  seatLimit?: number
  periodStart?: string
  periodEnd?: string
  daysToExpire?: number
  hasPendingOrder: boolean
  pendingOrderNo?: string
  message?: string
}

/** 退款申请 */
export interface RefundApplyPayload {
  orderNo: string
  way: 'ORIGINAL' | 'BANK'
  reasonCode?: string
  reason: string
  note?: string
  evidence?: string
}

/** 导出任务 */
export interface ExportTaskVO {
  id: string
  taskNo: string
  exportType: string
  format: string
  status: string
  fileSize?: number
  rowCount?: number
  errorMsg?: string
  requestedAt: string
  expireAt?: string
}
