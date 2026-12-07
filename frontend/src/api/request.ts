import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

import type { ApiResult } from '@/types/api'
import { clearToken, getToken } from '@/utils/storage'

/**
 * 业务错误，code 与后端 ErrorCode 对应。
 */
export class ApiError extends Error {
  readonly code: number
  readonly traceId: string

  constructor(code: number, message: string, traceId = '') {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.traceId = traceId
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 30000
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  config.headers['X-Request-Id'] = crypto.randomUUID().replace(/-/g, '').slice(0, 8)
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResult<unknown> | undefined
    if (body && typeof body.code === 'number' && body.code !== 1) {
      ElMessage.error(body.msg || '请求失败')
      throw new ApiError(body.code, body.msg, body.traceId)
    }
    return response
  },
  (error: AxiosError<ApiResult<unknown>>) => {
    const status = error.response?.status
    const body = error.response?.data

    if (status === 401) {
      if (error.config?.url?.includes('/auth/login')) {
        // 登录失败属于正常校验结果，不触发全局跳转
        ElMessage.error(body?.msg || '用户名或密码错误')
      } else {
        clearToken()
        if (!window.location.pathname.startsWith('/login')) {
          const redirect = encodeURIComponent(`${window.location.pathname}${window.location.search}`)
          window.location.href = `/login?redirect=${redirect}`
        }
      }
    } else if (status === 403) {
      const method = (error.config?.method ?? 'get').toUpperCase()
      const path = error.config?.url ?? ''
      ElMessage.error(`${body?.msg || '无权限访问'}（${method} ${path}）`)
    } else if (status === 429) {
      ElMessage.error('请求过于频繁，请稍后再试')
    } else if (status && status >= 500) {
      ElMessage.error(`服务异常${body?.traceId ? `（${body.traceId}）` : ''}`)
    } else if (!error.response) {
      ElMessage.error('网络异常，请检查连接')
    } else {
      ElMessage.error(body?.msg || '请求失败')
    }
    return Promise.reject(error)
  }
)

/**
 * 统一解包 Result<T>，业务代码只拿 data。
 */
export async function requestData<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await http.request<ApiResult<T>>(config)
  return response.data.data
}

export default http
