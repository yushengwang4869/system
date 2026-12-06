import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { authApi, type LoginReq, type LoginVO } from '@/api/auth'
import type { UserInfo } from '@/types/user'
import { clearToken, getToken, setToken as persistToken } from '@/utils/storage'

import { usePermissionStore } from './permission'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken())
  const user = ref<UserInfo | null>(null)
  const loadingUser = ref(false)
  let loadingUserPromise: Promise<UserInfo> | null = null

  const isLoggedIn = computed(() => Boolean(token.value))

  function setToken(value: string): void {
    token.value = value
    persistToken(value)
  }

  function setUser(value: UserInfo | null): void {
    user.value = value
    usePermissionStore().setPermissions(value?.permissions ?? [])
  }

  function reset(): void {
    token.value = ''
    setUser(null)
    clearToken()
  }

  async function login(payload: LoginReq): Promise<LoginVO> {
    const result = await authApi.login(payload)
    setToken(result.token)
    setUser(result.user)
    return result
  }

  /**
   * 刷新页面后恢复用户信息与权限码，并发调用共享同一个请求。
   */
  async function fetchMe(): Promise<UserInfo> {
    if (user.value) {
      return user.value
    }
    if (loadingUserPromise) {
      return loadingUserPromise
    }
    loadingUser.value = true
    loadingUserPromise = authApi
      .me()
      .then((info) => {
        setUser(info)
        return info
      })
      .finally(() => {
        loadingUser.value = false
        loadingUserPromise = null
      })
    return loadingUserPromise
  }

  async function logout(): Promise<void> {
    try {
      if (token.value) {
        await authApi.logout()
      }
    } catch {
      // 登出接口失败不阻塞前端清理本地登录态
    } finally {
      reset()
    }
  }

  return {
    token,
    user,
    loadingUser,
    isLoggedIn,
    login,
    fetchMe,
    logout,
    reset,
    setToken,
    setUser
  }
})
