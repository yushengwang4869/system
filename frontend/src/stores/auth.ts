import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import type { UserInfo } from '@/types/user'
import { clearToken, getToken, setToken as persistToken } from '@/utils/storage'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken())
  const user = ref<UserInfo | null>(null)

  const isLoggedIn = computed(() => Boolean(token.value))

  function setToken(value: string): void {
    token.value = value
    persistToken(value)
  }

  function setUser(value: UserInfo | null): void {
    user.value = value
  }

  function logout(): void {
    token.value = ''
    user.value = null
    clearToken()
  }

  return {
    token,
    user,
    isLoggedIn,
    setToken,
    setUser,
    logout
  }
})
