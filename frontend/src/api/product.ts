import type { PageResult } from '@/types/api'

import { requestData } from './request'

export interface PriceTier {
  minQty: number
  maxQty: number | null
  price: number
}

export interface ProductVO {
  id: number
  code: string
  name: string
  categoryId: number
  categoryName: string
  unit: string
  basePrice: number
  tags?: string
  imageUrl?: string
  minQty: number
  maxQty: number | null
  status: number
}

export interface ProductDetailVO extends ProductVO {
  description?: string
  version: number
  priceTiers: PriceTier[]
}

export const productApi = {
  page: (params: { keyword?: string; status?: number; page?: number; size?: number }) =>
    requestData<PageResult<ProductVO>>({ url: '/products', method: 'get', params }),
  detail: (id: number) => requestData<ProductDetailVO>({ url: `/products/${id}`, method: 'get' })
}
