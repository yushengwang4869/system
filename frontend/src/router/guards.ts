import type { Router } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

export function setupGuards(router: Router): void {
  router.beforeEach((to) => {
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

    // 刷新后用户信息尚未恢复时先放行，具体数据权限由后端校验
    const currentUser = authStore.user
    if (to.meta.roles?.length && currentUser && !to.meta.roles.includes(currentUser.roleCode)) {
      return { path: '/403' }
    }

    return true
  })
}
