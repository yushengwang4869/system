import { describe, expect, it } from 'vitest'

import { fenToYuan, formatAmount, formatMoney, yuanToFen } from '../money'

describe('money utils', () => {
  it('元转分时四舍五入到整数', () => {
    expect(yuanToFen(19.99)).toBe(1999)
    expect(yuanToFen(0.1 + 0.2)).toBe(30)
  })

  it('分转元保留两位小数结果', () => {
    expect(fenToYuan(1999)).toBe(19.99)
  })

  it('空值格式化为 0.00', () => {
    expect(formatAmount(null)).toBe('0.00')
    expect(formatAmount(undefined)).toBe('0.00')
    expect(formatAmount(Number.NaN)).toBe('0.00')
  })

  it('金额格式化带货币符号', () => {
    expect(formatMoney(229333.5)).toBe('¥229333.50')
  })
})
