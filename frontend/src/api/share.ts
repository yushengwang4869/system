import http, { requestData } from './request'

export interface SharedQuotationItem {
  id: number
  productId: number
  productName: string
  unit: string
  qty: number
  listPrice: number
  discountRate: number
  unitPrice: number
  subtotal: number
}

export interface SharedQuotationVO {
  quoteNo: string
  title: string
  companyName: string
  companyPhone: string
  customerName: string
  items: SharedQuotationItem[]
  discountRate: number
  finalAmount: number
  validUntil: string | null
}

export const shareApi = {
  detail: (token: string) =>
    requestData<SharedQuotationVO>({ url: `/share/${encodeURIComponent(token)}`, method: 'get' }),
  exportPdf: (token: string) =>
    http.get<Blob>(`/share/${encodeURIComponent(token)}/export`, { responseType: 'blob' })
}
