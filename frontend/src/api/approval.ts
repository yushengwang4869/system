import type { PageResult } from '@/types/api'

import { requestData } from './request'

export interface ApprovalTask {
  id: number
  flowId: number
  quotationId: number
  quoteNo: string
  customerName: string
  applicantName: string
  discountRate: number
  finalAmount: number
  action: string
  comment?: string
  deadline?: string
  createdAt: string
}

export interface ApprovalFlowTask {
  id: number
  stepNo: number
  approverRole: string
  approverId: number
  approverName?: string
  action: string
  comment?: string
  deadline?: string
  actedAt?: string
  createdAt: string
}

export interface ApprovalFlowDetail {
  flowId: number
  status: string
  totalSteps: number
  currentStep: number
  quotationId: number
  quoteNo: string
  title: string
  customerName: string
  applicantName: string
  discountRate: number
  finalAmount: number
  tasks: ApprovalFlowTask[]
}

export const approvalApi = {
  todo: (page: number, size: number) =>
    requestData<PageResult<ApprovalTask>>({ url: '/approvals/todo', method: 'get', params: { page, size } }),
  done: (page: number, size: number) =>
    requestData<PageResult<ApprovalTask>>({ url: '/approvals/done', method: 'get', params: { page, size } }),
  approve: (taskId: number, comment?: string) =>
    requestData<null>({ url: `/approvals/${taskId}/approve`, method: 'post', data: { comment } }),
  reject: (taskId: number, comment: string) =>
    requestData<null>({ url: `/approvals/${taskId}/reject`, method: 'post', data: { comment } }),
  flow: (flowId: number) =>
    requestData<ApprovalFlowDetail>({ url: `/approvals/flows/${flowId}`, method: 'get' })
}
