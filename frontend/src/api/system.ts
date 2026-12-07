import type { PageResult } from '@/types/api'

import { requestData } from './request'

export interface SysUserVO {
  id: number
  username: string
  name: string
  phone?: string
  roleCode: string
  status: number
  permissions: string[]
}

export interface SysUserSaveReq {
  username: string
  password?: string
  name: string
  phone?: string
  roleCode: string
  status?: number
}

export interface SysUserQuery {
  keyword?: string
  roleCode?: string
  status?: number
  page?: number
  size?: number
}

export interface RoleVO {
  id: number
  code: string
  name: string
  description?: string
  status: number
  permissions: string[]
}

export interface OperationLogVO {
  id: number
  userId?: number
  username?: string
  module?: string
  action?: string
  method?: string
  path?: string
  ip?: string
  costMs?: number
  resultCode?: number
  createdAt: string
}

export interface LogQuery {
  module?: string
  userId?: number
  start?: string
  end?: string
  page?: number
  size?: number
}

export const userApi = {
  page: (params: SysUserQuery) =>
    requestData<PageResult<SysUserVO>>({ url: '/users', method: 'get', params }),
  create: (data: SysUserSaveReq) => requestData<number>({ url: '/users', method: 'post', data }),
  update: (id: number, data: SysUserSaveReq) =>
    requestData<null>({ url: `/users/${id}`, method: 'put', data }),
  resetPassword: (id: number, password: string) =>
    requestData<null>({ url: `/users/${id}/password`, method: 'put', data: { password } })
}

export const roleApi = {
  list: () => requestData<RoleVO[]>({ url: '/roles', method: 'get' })
}

export const logApi = {
  page: (params: LogQuery) =>
    requestData<PageResult<OperationLogVO>>({ url: '/logs', method: 'get', params })
}
