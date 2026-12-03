import http from './http'
import type { PageResult } from '@/types/api'
import type {
  InvoiceVO,
  OrderCreatePayload,
  OrderVO,
  PlanVO,
  RefundApplyPayload,
  RefundVO,
  SubscriptionVO,
  TenantAccessVO
} from '@/types/billing'

/**
 * 线 3 商业化接口。
 *
 * 路径与 docs/api-design.md §5/§8 + §12.1/§12.2 对齐。
 * 页面里不写 URL 字符串，一律从这里引——后端改路径时只改这一个文件。
 */

export const billingApi = {
  // ==================== 套餐与权益 ====================

  /** 在售套餐（租户视角，只读） */
  plans: () => http.get<unknown, PlanVO[]>('/billing/plans'),

  /** 当前权益；未订阅时后端返回空字符串/null，页面按"未订阅"渲染 */
  subscription: () => http.get<unknown, SubscriptionVO | ''>('/billing/subscription'),

  /** 租户可用性：未充值/停用/过期时 canUse=false */
  access: () => http.get<unknown, TenantAccessVO>('/billing/access'),

  /** 权益变更历史 */
  subscriptionHistory: (limit = 20) =>
    http.get<unknown, SubscriptionVO[]>('/billing/subscription/history', { params: { limit } }),

  // ==================== 订单 ====================

  createOrder: (payload: OrderCreatePayload) =>
    http.post<unknown, OrderVO>('/billing/orders', payload),

  orders: (params: { status?: string; orderType?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<OrderVO>>('/billing/orders', { params }),

  orderDetail: (orderNo: string) => http.get<unknown, OrderVO>(`/billing/orders/${orderNo}`),

  /** MVP 演示支付：没有真实渠道，支付后立即生效 */
  payOrder: (orderNo: string) => http.post<unknown, OrderVO>(`/billing/orders/${orderNo}/pay`, {}),

  // ==================== 退款 ====================

  /** 该订单当前可退上限（已退与在途之后剩余），申请前先展示 */
  refundable: (orderNo: string) =>
    http.get<unknown, number>('/billing/refunds/refundable', { params: { orderNo } }),

  applyRefund: (payload: RefundApplyPayload) =>
    http.post<unknown, RefundVO>('/billing/refunds', payload),

  refunds: (params: { status?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<RefundVO>>('/billing/refunds', { params }),

  refundDetail: (refundNo: string) => http.get<unknown, RefundVO>(`/billing/refunds/${refundNo}`),

  // ==================== 发票 ====================

  invoices: (params: { status?: string; page?: number; size?: number }) =>
    http.get<unknown, PageResult<InvoiceVO>>('/billing/invoices', { params })
}
