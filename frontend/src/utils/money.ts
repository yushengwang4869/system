/**
 * 金额工具：前端预览统一按整数分计算，最终金额以后端为准。
 */

export function yuanToFen(yuan: number): number {
  return Math.round(yuan * 100)
}

export function fenToYuan(fen: number): number {
  return fen / 100
}

export function formatAmount(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return '0.00'
  }
  return value.toFixed(2)
}

export function formatMoney(value: number | null | undefined): string {
  return `¥${formatAmount(value)}`
}
