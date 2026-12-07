import type { PageResult } from '@/types/api'

import { downloadBlob, parseFilename } from '@/utils/download'
import http, { requestData } from './request'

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
  costPrice?: number
  params?: Record<string, unknown> | null
  description?: string
  version: number
  priceTiers: PriceTier[]
}

export interface ProductSaveReq {
  code: string
  categoryId: number
  name: string
  unit?: string
  basePrice: number
  costPrice?: number
  params?: Record<string, unknown> | null
  tags?: string
  description?: string
  imageUrl?: string
  minQty?: number
  maxQty?: number | null
  status?: number
  priceTiers?: PriceTier[]
}

export interface CategoryVO {
  id: number
  parentId: number
  name: string
  sort: number
  status: number
  children: CategoryVO[]
}

export interface CategorySaveReq {
  parentId: number
  name: string
  sort?: number
  status?: number
}

export interface PriceHistoryVO {
  oldPrice: number
  newPrice: number
  operatorName?: string
  reason?: string
  createdAt: string
}

export interface ImportErrorVO {
  rowNum: number
  field: string
  message: string
}

export interface ImportResultVO {
  total: number
  successCount: number
  errors: ImportErrorVO[]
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
  detail: (id: number) => requestData<ProductDetailVO>({ url: `/products/${id}`, method: 'get' }),
  create: (data: ProductSaveReq) =>
    requestData<number>({ url: '/products', method: 'post', data }),
  update: (id: number, data: ProductSaveReq) =>
    requestData<null>({ url: `/products/${id}`, method: 'put', data }),
  remove: (id: number) => requestData<null>({ url: `/products/${id}`, method: 'delete' }),
  updateStatus: (id: number, status: number) =>
    requestData<null>({ url: `/products/${id}/status`, method: 'put', data: { status } }),
  priceHistory: (id: number) =>
    requestData<PriceHistoryVO[]>({ url: `/products/${id}/price-history`, method: 'get' }),
  importProducts: (file: File) => {
    const data = new FormData()
    data.append('file', file)
    return requestData<ImportResultVO>({ url: '/products/import', method: 'post', data })
  },
  downloadTemplate: async (): Promise<void> => {
    const response = await http.get('/products/export-template', { responseType: 'blob' })
    const filename = parseFilename(response.headers['content-disposition']) ?? '商品导入模板.xlsx'
    downloadBlob(response.data as Blob, filename)
  }
}

export const categoryApi = {
  tree: () => requestData<CategoryVO[]>({ url: '/categories', method: 'get' }),
  create: (data: CategorySaveReq) =>
    requestData<number>({ url: '/categories', method: 'post', data }),
  update: (id: number, data: CategorySaveReq) =>
    requestData<null>({ url: `/categories/${id}`, method: 'put', data }),
  remove: (id: number) => requestData<null>({ url: `/categories/${id}`, method: 'delete' })
}
