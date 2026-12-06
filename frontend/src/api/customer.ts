import type { PageResult } from '@/types/api'

import { requestData } from './request'

export interface CustomerVO {
  id: number
  name: string
  contactName: string
  phone: string
  region?: string
  level: string
  tags?: string
  ownerId: number
  ownerName?: string
  lastFollowAt?: string
}

export interface CustomerSaveReq {
  name: string
  contactName: string
  phone: string
  region?: string
  level?: string
  tags?: string
  remark?: string
  ownerId?: number
}

export interface CustomerQuotationVO {
  id: number
  quoteNo: string
  title: string
  status: string
  finalAmount?: number
  updatedAt?: string
}

export interface CustomerOrderVO {
  id: number
  orderNo: string
  totalAmount?: number
  status: string
  createdAt?: string
}

export interface FollowUpVO {
  id: number
  type: string
  content: string
  nextTime?: string
  userName?: string
  createdAt?: string
}

export interface FollowUpSaveReq {
  type: string
  content: string
  nextTime?: string
}

export interface OpportunityVO {
  id: number
  customerId: number
  name: string
  stage: string
  estimatedAmount?: number
  expectedDate?: string
  ownerId: number
  createdAt?: string
}

export interface OpportunitySaveReq {
  customerId: number
  name: string
  stage?: string
  estimatedAmount?: number
  expectedDate?: string
  remark?: string
}

export interface Customer360VO {
  customer: CustomerVO
  quotations: CustomerQuotationVO[]
  orders: CustomerOrderVO[]
  followUps: FollowUpVO[]
  opportunities: OpportunityVO[]
  dealAmount: number
}

export interface CustomerQuery {
  keyword?: string
  level?: string
  ownerId?: number
  page?: number
  size?: number
}

export interface OpportunityQuery {
  customerId?: number
  stage?: string
  ownerId?: number
  page?: number
  size?: number
}

export const customerApi = {
  page: (params: CustomerQuery) =>
    requestData<PageResult<CustomerVO>>({ url: '/customers', method: 'get', params }),
  create: (data: CustomerSaveReq) =>
    requestData<number>({ url: '/customers', method: 'post', data }),
  update: (id: number, data: CustomerSaveReq) =>
    requestData<null>({ url: `/customers/${id}`, method: 'put', data }),
  remove: (id: number) => requestData<null>({ url: `/customers/${id}`, method: 'delete' }),
  view360: (id: number) => requestData<Customer360VO>({ url: `/customers/${id}/360`, method: 'get' }),
  followUps: (customerId: number, page = 1, size = 20) =>
    requestData<PageResult<FollowUpVO>>({
      url: `/customers/${customerId}/follow-ups`,
      method: 'get',
      params: { page, size }
    }),
  createFollowUp: (customerId: number, data: FollowUpSaveReq) =>
    requestData<number>({ url: `/customers/${customerId}/follow-ups`, method: 'post', data }),
  opportunities: (params: OpportunityQuery) =>
    requestData<PageResult<OpportunityVO>>({ url: '/opportunities', method: 'get', params }),
  createOpportunity: (data: OpportunitySaveReq) =>
    requestData<number>({ url: '/opportunities', method: 'post', data }),
  updateOpportunityStage: (id: number, stage: string) =>
    requestData<null>({ url: `/opportunities/${id}/stage`, method: 'put', data: { stage } })
}
