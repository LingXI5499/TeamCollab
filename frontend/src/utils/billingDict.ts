/**
 * 商业化域的状态字典。
 *
 * 为什么集中一份：状态字符串是后端契约，前端分散写 switch 迟早写错一个字符，
 * 表现是"某状态永远显示英文"。标签颜色也在这里定，避免同一状态两种颜色。
 */

export interface DictItem {
  label: string
  /** el-tag 的 type */
  type: 'success' | 'warning' | 'danger' | 'info' | 'primary'
}

const ORDER_STATUS: Record<string, DictItem> = {
  CREATED: { label: '已创建', type: 'info' },
  PENDING: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'primary' },
  EFFECTIVE: { label: '已生效', type: 'success' },
  REFUNDING: { label: '退款中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' },
  CLOSED: { label: '已关闭', type: 'info' }
}

const REFUND_STATUS: Record<string, DictItem> = {
  APPLIED: { label: '待初审', type: 'warning' },
  REVIEWING: { label: '待终审', type: 'warning' },
  APPROVED: { label: '待退款', type: 'primary' },
  REFUNDING: { label: '退款中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  FAILED: { label: '退款失败', type: 'danger' }
}

const INVOICE_STATUS: Record<string, DictItem> = {
  PENDING: { label: '待开具', type: 'warning' },
  ISSUED: { label: '已开具', type: 'success' },
  RED: { label: '已红冲', type: 'danger' },
  VOID: { label: '已作废', type: 'info' }
}

const ORDER_TYPE: Record<string, string> = {
  NEW: '新购',
  RENEW: '续费',
  SEAT_EXPAND: '扩席'
}

const CHANNEL: Record<string, string> = {
  WECHAT: '微信支付',
  ALIPAY: '支付宝',
  BANK: '对公转账',
  FREE: '免费/赠送'
}

/** 退款环节的进度节点，详情页按这个顺序渲染步骤条 */
export const REFUND_STEPS = ['APPLIED', 'REVIEWING', 'APPROVED', 'REFUNDED'] as const

export function orderStatus(code?: string): DictItem {
  return ORDER_STATUS[code || ''] || { label: code || '未知', type: 'info' }
}

export function refundStatus(code?: string): DictItem {
  return REFUND_STATUS[code || ''] || { label: code || '未知', type: 'info' }
}

export function invoiceStatus(code?: string): DictItem {
  return INVOICE_STATUS[code || ''] || { label: code || '未知', type: 'info' }
}

export function orderTypeLabel(code?: string): string {
  return ORDER_TYPE[code || ''] || code || '-'
}

export function channelLabel(code?: string): string {
  return CHANNEL[code || ''] || code || '-'
}

/** 金额展示：统一两位小数 + 千分位，避免 2294.4 这种显示 */
export function money(value?: number | string | null): string {
  const num = Number(value ?? 0)
  if (Number.isNaN(num)) return '0.00'
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

/** 退款进度：返回当前处于第几步（0 起），已驳回/失败返回 -1 表示流程中断 */
export function refundStepIndex(status?: string): number {
  if (status === 'REJECTED' || status === 'FAILED') return -1
  const index = REFUND_STEPS.indexOf((status || 'APPLIED') as (typeof REFUND_STEPS)[number])
  return index < 0 ? 0 : index
}
