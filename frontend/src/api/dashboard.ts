import { requestData } from './request'

export interface DashboardOverview {
  quoteAmount: number
  dealAmount: number
  conversionRate: number
  avgCustomerValue: number
  avgApprovalHours: number
  aiAdoptionRate: number
}

export interface RecentQuotation {
  id: number
  quoteNo: string
  title: string
  customerName: string
  status: string
  finalAmount: number
  createdAt: string
}

export interface MySummary {
  myQuotationCount: number
  pendingApprovalCount: number
  monthDealAmount: number
  recentQuotations: RecentQuotation[]
}

export interface DashboardTrend {
  months: string[]
  quoteAmounts: number[]
  dealAmounts: number[]
}

export interface CategoryHeat {
  categoryId: number
  categoryName: string
  amount: number
  ratio: number
}

export interface Ranking {
  ownerId: number
  ownerName: string
  dealAmount: number
  orderCount: number
}

export interface RangeQuery {
  start?: string
  end?: string
}

export const dashboardApi = {
  overview: (params: RangeQuery) =>
    requestData<DashboardOverview>({ url: '/dashboard/overview', method: 'get', params }),
  mySummary: () => requestData<MySummary>({ url: '/dashboard/my-summary', method: 'get' }),
  trend: (months = 12) =>
    requestData<DashboardTrend>({ url: '/dashboard/trend', method: 'get', params: { months } }),
  categoryHeat: (params: RangeQuery) =>
    requestData<CategoryHeat[]>({ url: '/dashboard/category-heat', method: 'get', params }),
  ranking: (limit = 10) =>
    requestData<Ranking[]>({ url: '/dashboard/ranking', method: 'get', params: { limit } })
}
