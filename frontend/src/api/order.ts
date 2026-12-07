import type { PageResult } from '@/types/api'

import http, { requestData } from './request'

export interface OrderListItem {
  id: number
  orderNo: string
  customerName: string
  quoteNo: string
  totalAmount: number
  status: string
  createdAt: string
}

export interface OrderItem {
  id: number
  productId: number
  productName: string
  unit: string
  qty: number
  unitPrice: number
  subtotal: number
}

export interface OrderStatusTimeline {
  status: string
  time?: string
}

export interface OrderDetail extends OrderListItem {
  quotationVersionId: number
  items: OrderItem[]
  statusTimeline: OrderStatusTimeline[]
  remark?: string
}

export interface OrderQuery {
  status?: string
  customerId?: number
  start?: string
  end?: string
  page: number
  size: number
}

export const orderApi = {
  page: (params: OrderQuery) =>
    requestData<PageResult<OrderListItem>>({ url: '/orders', method: 'get', params }),
  detail: (id: number) => requestData<OrderDetail>({ url: `/orders/${id}`, method: 'get' }),
  updateStatus: (id: number, toStatus: string, remark?: string) =>
    requestData<null>({ url: `/orders/${id}/status`, method: 'put', data: { toStatus, remark } }),
  exportFile: (id: number) => http.get<Blob>(`/orders/${id}/export`, { responseType: 'blob' })
}
