import { describe, expect, it } from 'vitest'

import { validatePriceTiers } from '@/utils/product'

describe('validatePriceTiers', () => {
  it('空阶梯价直接通过', () => {
    expect(validatePriceTiers([])).toBeNull()
  })

  it('合法的连续阶梯价通过', () => {
    expect(
      validatePriceTiers([
        { minQty: 1, maxQty: 9, price: 100 },
        { minQty: 10, maxQty: null, price: 90 }
      ])
    ).toBeNull()
  })

  it('区间重叠时提示', () => {
    expect(
      validatePriceTiers([
        { minQty: 1, maxQty: 20, price: 100 },
        { minQty: 10, maxQty: 30, price: 90 }
      ])
    ).toBe('阶梯价区间不能重叠')
  })

  it('结束数量小于起始数量时提示', () => {
    expect(validatePriceTiers([{ minQty: 10, maxQty: 5, price: 90 }])).toBe(
      '阶梯价结束数量不能小于起始数量'
    )
  })

  it('缺少价格或数量时提示', () => {
    expect(validatePriceTiers([{ minQty: 0, price: 90 }])).toBe('阶梯价起始数量必须大于 0')
    expect(validatePriceTiers([{ minQty: 1, maxQty: null }])).toBe('阶梯价不能小于 0')
  })
})
