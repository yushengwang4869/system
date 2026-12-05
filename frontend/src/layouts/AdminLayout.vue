<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import type { RoleCode } from '@/types/user'

interface MenuItem {
  title: string
  path: string
  roles?: RoleCode[]
}

const menus: MenuItem[] = [
  { title: '首页', path: '/home' },
  { title: '智能选型', path: '/select' },
  { title: '报价列表', path: '/quotations' },
  { title: '审批中心', path: '/approvals', roles: ['MANAGER', 'ADMIN'] },
  { title: '客户与商机', path: '/customers', roles: ['SALES', 'MANAGER', 'ADMIN'] },
  { title: '订单', path: '/orders' },
  { title: '商品管理', path: '/admin/products', roles: ['ADMIN'] },
  { title: '知识库与评测', path: '/admin/kb', roles: ['ADMIN'] },
  { title: '用户与权限', path: '/admin/users', roles: ['ADMIN'] },
  { title: '经营大屏', path: '/screen', roles: ['MANAGER', 'ADMIN'] }
]

const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()

const visibleMenus = computed(() => {
  const currentUser = authStore.user
  return menus.filter((item) => {
    if (!item.roles || !currentUser) {
      return true
    }
    return item.roles.includes(currentUser.roleCode)
  })
})

const activeMenu = computed(() => {
  if (route.path.startsWith('/quotations')) {
    return '/quotations'
  }
  return route.path
})

const currentTitle = computed(() => route.meta.title ?? '智选报价云')
const displayName = computed(() => authStore.user?.name ?? '未登录用户')

function handleCommand(command: string): void {
  if (command === 'logout') {
    authStore.logout()
    router.push('/login')
  }
}
</script>

<template>
  <el-container class="admin-layout">
    <el-aside width="220px" class="admin-layout__aside">
      <div class="admin-layout__logo">智选报价云</div>
      <el-menu :default-active="activeMenu" router class="admin-layout__menu">
        <el-menu-item v-for="item in visibleMenus" :key="item.path" :index="item.path">
          {{ item.title }}
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="admin-layout__header">
        <span class="admin-layout__title">{{ currentTitle }}</span>
        <el-dropdown @command="handleCommand">
          <span class="admin-layout__user">{{ displayName }}</span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <el-main class="admin-layout__main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin-layout {
  min-height: 100vh;
}

.admin-layout__aside {
  background: #0f172a;
  color: #e2e8f0;
}

.admin-layout__logo {
  height: 60px;
  line-height: 60px;
  padding: 0 20px;
  font-size: 18px;
  font-weight: 600;
  color: #ffffff;
}

.admin-layout__menu {
  border-right: none;
  background: transparent;
  --el-menu-text-color: #cbd5e1;
  --el-menu-hover-bg-color: rgba(37, 99, 235, 0.16);
  --el-menu-active-color: #ffffff;
}

.admin-layout__header {
  display: flex;
  height: 60px;
  align-items: center;
  justify-content: space-between;
  background: var(--sq-color-surface);
  border-bottom: 1px solid var(--sq-color-border);
}

.admin-layout__title {
  font-size: 16px;
  font-weight: 600;
}

.admin-layout__user {
  cursor: pointer;
  color: var(--sq-color-text-secondary);
}

.admin-layout__main {
  background: var(--sq-color-bg);
  padding: 24px;
}
</style>
