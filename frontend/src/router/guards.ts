import type { Router } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'

export function setupGuards(router: Router): void {
  router.beforeEach(async (to) => {
    const appTitle = import.meta.env.VITE_APP_TITLE
    document.title = to.meta.title ? `${to.meta.title} - ${appTitle}` : appTitle

    const authStore = useAuthStore()

    if (to.meta.public) {
      if (to.name === 'Login' && authStore.isLoggedIn) {
        return { path: '/home' }
      }
      return true
    }

    if (!authStore.isLoggedIn) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }

    // 刷新后 Token 仍在，但用户信息与权限码需要重新拉取
    if (!authStore.user) {
      try {
        await authStore.fetchMe()
      } catch {
        authStore.reset()
        return { path: '/login', query: { redirect: to.fullPath } }
      }
    }

    const permissionStore = usePermissionStore()
    if (to.meta.permission && !permissionStore.hasPermission(to.meta.permission)) {
      return { path: '/403' }
    }

    return true
  })
}
