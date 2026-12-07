/**
 * 商品阶梯价前端校验，规则与后端 normalizeTiers 保持一致。
 */

export interface PriceTierInput {
  minQty?: number | null
  maxQty?: number | null
  price?: number | null
}

export function validatePriceTiers(tiers: PriceTierInput[]): string | null {
  if (!tiers.length) {
    return null
  }
  const sorted = [...tiers].sort((left, right) => (left.minQty ?? 0) - (right.minQty ?? 0))
  for (let index = 0; index < sorted.length; index += 1) {
    const tier = sorted[index]
    if (tier.minQty === null || tier.minQty === undefined || tier.minQty < 1) {
      return '阶梯价起始数量必须大于 0'
    }
    if (tier.price === null || tier.price === undefined || tier.price < 0) {
      return '阶梯价不能小于 0'
    }
    if (tier.maxQty !== null && tier.maxQty !== undefined && tier.maxQty < tier.minQty) {
      return '阶梯价结束数量不能小于起始数量'
    }
    if (index > 0) {
      const previous = sorted[index - 1]
      if (previous.maxQty === null || previous.maxQty === undefined || previous.maxQty >= tier.minQty) {
        return '阶梯价区间不能重叠'
      }
    }
  }
  return null
}
