export interface ApiResult<T> {
  code: number
  msg: string
  data: T
  traceId: string
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
  pages: number
}
