import { describe, expect, it } from 'vitest'

import {
  calculateItem,
  calculateTotals,
  isQuotationEditable,
  resolveProductPrice
} from '../quotation'

describe('报价前端试算', () => {
  it('按行折扣、整单折扣和税率计算，舍入与后端一致', () => {
    expect(calculateItem(33.33, 3, 0.95).subtotal).toBe(94.99)
    expect(calculateItem(100, 1, 0.95)).toEqual({ unitPrice: 95, subtotal: 95 })
    expect(calculateTotals([{ listPrice: 33.33, qty: 3, discountRate: 0.95 }], 0.95, 0.13))
      .toEqual({ totalAmount: 90.24, finalAmount: 101.97 })
  })

  it('数量命中阶梯价，否则回落基础价', () => {
    const product = {
      basePrice: 100,
      priceTiers: [
        { minQty: 1, maxQty: 4, price: 100 },
        { minQty: 5, maxQty: 19, price: 90 },
        { minQty: 20, maxQty: null, price: 80 }
      ]
    }
    expect(resolveProductPrice(product, 4)).toBe(100)
    expect(resolveProductPrice(product, 5)).toBe(90)
    expect(resolveProductPrice(product, 20)).toBe(80)
    expect(resolveProductPrice({ basePrice: 100 }, 1000)).toBe(100)
  })

  it('仅草稿、驳回和超时状态可编辑', () => {
    expect(['DRAFT', 'REJECTED', 'TIMEOUT'].every(isQuotationEditable)).toBe(true)
    expect(['PENDING', 'APPROVED', 'CONVERTED', 'EXPIRED'].some(isQuotationEditable)).toBe(false)
  })
})
