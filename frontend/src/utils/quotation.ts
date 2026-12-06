import type { PriceTier } from '@/api/product'
import type { QuotationItem } from '@/api/quotation'

export interface EditableQuotationItem extends QuotationItem {
  key: string
}

export interface PricingItem {
  qty: number
  listPrice: number
  discountRate: number
}

export const QUOTATION_STATUS: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待审批',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  TIMEOUT: '超时',
  CONVERTED: '已转单',
  EXPIRED: '已过期'
}

export const QUOTATION_STATUS_TAG: Record<string, 'info' | 'warning' | 'success' | 'danger' | 'primary'> = {
  DRAFT: 'info',
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  TIMEOUT: 'warning',
  CONVERTED: 'primary',
  EXPIRED: 'info'
}

export const QUOTATION_STATUS_OPTIONS = Object.entries(QUOTATION_STATUS).map(([value, label]) => ({ value, label }))

export function isQuotationEditable(status: string): boolean {
  return ['DRAFT', 'REJECTED', 'TIMEOUT'].includes(status)
}

export function round2(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100
}

export function calculateItem(listPrice: number, qty: number, discountRate: number) {
  return {
    unitPrice: round2(listPrice * discountRate),
    subtotal: round2(listPrice * qty * discountRate)
  }
}

export function calculateTotals(items: PricingItem[], discountRate: number, taxRate: number) {
  const subtotal = items.reduce((sum, item) =>
    sum + calculateItem(item.listPrice, item.qty, item.discountRate).subtotal, 0)
  const totalAmount = round2(subtotal * discountRate)
  return { totalAmount, finalAmount: round2(totalAmount * (1 + taxRate)) }
}

export function resolveProductPrice(
  product: { basePrice: number; priceTiers?: PriceTier[] },
  qty: number
): number {
  const tier = product.priceTiers?.find((item) =>
    qty >= item.minQty && (item.maxQty === null || qty <= item.maxQty))
  return tier?.price ?? product.basePrice
}
