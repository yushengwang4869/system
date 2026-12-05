import type { UserInfo } from '@/types/user'

import { requestData } from './request'

export interface CaptchaVO {
  captchaKey: string
  imageBase64: string
}

export interface LoginReq {
  username: string
  password: string
  captcha: string
  captchaKey: string
}

export interface LoginVO {
  token: string
  expiresIn: number
  user: UserInfo
}

export const authApi = {
  captcha: () => requestData<CaptchaVO>({ url: '/auth/captcha', method: 'get' }),
  login: (data: LoginReq) => requestData<LoginVO>({ url: '/auth/login', method: 'post', data }),
  me: () => requestData<UserInfo>({ url: '/auth/me', method: 'get' }),
  logout: () => requestData<null>({ url: '/auth/logout', method: 'post' })
}
