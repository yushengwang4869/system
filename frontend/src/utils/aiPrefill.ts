import { productApi } from '@/api/product'
import { resolveProductPrice, type EditableQuotationItem } from '@/utils/quotation'

const STORAGE_KEY = 'smartquote:ai-plan'

export interface AiPlanDraft {
  productId: number
  qty: number
}

export function saveAiPlan(items: AiPlanDraft[]): void {
  sessionStorage.setItem(STORAGE_KEY, JSON.stringify(items))
}

export async function consumeAiPlan(): Promise<EditableQuotationItem[]> {
  const raw = sessionStorage.getItem(STORAGE_KEY)
  if (!raw) return []
  sessionStorage.removeItem(STORAGE_KEY)
  let drafts: AiPlanDraft[] = []
  try {
    drafts = JSON.parse(raw) as AiPlanDraft[]
  } catch {
    return []
  }
  const rows: EditableQuotationItem[] = []
  for (const draft of drafts) {
    try {
      const product = await productApi.detail(draft.productId)
      const listPrice = resolveProductPrice(product, draft.qty)
      rows.push({
        key: globalThis.crypto?.randomUUID?.() ?? `ai-${draft.productId}-${draft.qty}`,
        productId: product.id,
        productName: product.name,
        unit: product.unit,
        qty: draft.qty,
        listPrice,
        discountRate: 1,
        unitPrice: listPrice,
        subtotal: Math.round(listPrice * draft.qty * 100) / 100
      })
    } catch {
      // 商品已下架时跳过该条
    }
  }
  return rows
}
