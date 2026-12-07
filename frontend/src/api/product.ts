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

export interface CategoryVO {
  id: number
  parentId: number
  name: string
  sort: number
  status: number
  children: CategoryVO[]
}

export interface ProductQuery {
  keyword?: string
  categoryId?: number
  status?: number
  minPrice?: number
  maxPrice?: number
  page?: number
  size?: number
}

export const productApi = {
  page: (params: ProductQuery) =>
    requestData<PageResult<ProductVO>>({ url: '/products', method: 'get', params }),
  detail: (id: number) => requestData<ProductDetailVO>({ url: `/products/${id}`, method: 'get' })
}

export const categoryApi = {
  tree: () => requestData<CategoryVO[]>({ url: '/categories', method: 'get' })
}
