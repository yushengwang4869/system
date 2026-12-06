import type { PageResult } from '@/types/api'

import http, { requestData } from './request'

export interface QuotationListItem {
  id: number
  quoteNo: string
  title: string
  customerName: string
  status: string
  finalAmount: number
  ownerName: string
  updatedAt: string
}

export interface QuotationItem {
  id?: number
  productId: number
  productName: string
  unit: string
  qty: number
  listPrice: number
  discountRate: number
  unitPrice: number
  subtotal: number
}

export interface QuotationDetail {
  id: number
  quoteNo: string
  title: string
  status: string
  customerId: number
  customerName: string
  ownerId: number
  ownerName: string
  discountRate: number
  taxRate: number
  totalAmount: number
  finalAmount: number
  validUntil: string | null
  currentVersion: number
  lockedAt: string | null
  updatedAt: string
  items: QuotationItem[]
}

export interface QuotationQuery {
  status?: string
  customerId?: number
  keyword?: string
  start?: string
  end?: string
  page: number
  size: number
}

export interface QuotationSaveReq {
  title: string
  customerId: number
  discountRate: number
  taxRate: number
  validUntil?: string
  items: Array<{ productId: number; qty: number; discountRate: number }>
}

export interface ShareVO {
  token: string
  url: string
  expiresAt: string
  maxVisits: number
}

export interface VersionVO {
  id: number
  quotationId: number
  versionNo: number
  versionType: string
  changeSummary?: string
  createdByName: string
  createdAt: string
}

export interface FieldChange {
  field: string
  from: unknown
  to: unknown
}

export interface VersionDiff {
  from: number
  to: number
  fields: FieldChange[]
  items: Array<{ productId: number; productName: string; type: string; fields: FieldChange[] }>
}

export interface CompareQuotation {
  id: number
  quoteNo: string
  title: string
  status: string
  discountRate: number
  taxRate: number
  totalAmount: number
  finalAmount: number
  itemCount: number
  validUntil: string | null
}

export interface CompareItem {
  productId: number
  productName: string
  unit: string
  different: boolean
  cells: Array<{
    quotationId: number
    present: boolean
    qty: number | null
    listPrice: number | null
    discountRate: number | null
    unitPrice: number | null
    subtotal: number | null
  }>
}

export const quotationApi = {
  page: (params: QuotationQuery) =>
    requestData<PageResult<QuotationListItem>>({ url: '/quotations', method: 'get', params }),
  detail: (id: number) => requestData<QuotationDetail>({ url: `/quotations/${id}`, method: 'get' }),
  create: (data: QuotationSaveReq) => requestData<QuotationDetail>({ url: '/quotations', method: 'post', data }),
  update: (id: number, data: QuotationSaveReq) =>
    requestData<QuotationDetail>({ url: `/quotations/${id}`, method: 'put', data }),
  remove: (id: number) => requestData<null>({ url: `/quotations/${id}`, method: 'delete' }),
  copy: (id: number) => requestData<QuotationDetail>({ url: `/quotations/${id}/copy`, method: 'post' }),
  exportFile: (id: number, format: 'excel' | 'pdf') =>
    http.get<Blob>(`/quotations/${id}/export`, { params: { format }, responseType: 'blob' }),
  share: (id: number, data: { expiresInHours: number; maxVisits: number }) =>
    requestData<ShareVO>({ url: `/quotations/${id}/share`, method: 'post', data }),
  versions: (id: number) => requestData<VersionVO[]>({ url: `/quotations/${id}/versions`, method: 'get' }),
  createVersion: (id: number, changeSummary: string) =>
    requestData<VersionVO>({ url: `/quotations/${id}/versions`, method: 'post', data: { changeSummary } }),
  compareVersions: (id: number, from: number, to: number) =>
    requestData<VersionDiff>({ url: `/quotations/${id}/versions/compare`, method: 'get', params: { from, to } }),
  rollback: (id: number, versionNo: number) =>
    requestData<QuotationDetail>({ url: `/quotations/${id}/versions/${versionNo}/rollback`, method: 'post' }),
  compare: (ids: number[]) => requestData<{ quotations: CompareQuotation[]; items: CompareItem[] }>({
    url: '/quotations/compare', method: 'get', params: { ids: ids.join(',') }
  })
}
