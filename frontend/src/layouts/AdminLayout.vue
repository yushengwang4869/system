<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'

interface MenuItem {
  title: string
  path: string
  permission?: string
}

const menus: MenuItem[] = [
  { title: '首页', path: '/home' },
  { title: '智能选型', path: '/select', permission: 'ai:chat' },
  { title: '报价列表', path: '/quotations', permission: 'quotation:view' },
  { title: '审批中心', path: '/approvals', permission: 'approval:view' },
  { title: '客户与商机', path: '/customers', permission: 'customer:view' },
  { title: '订单', path: '/orders', permission: 'order:view' },
  { title: '商品管理', path: '/admin/products', permission: 'product:view' },
  { title: '知识库与评测', path: '/admin/kb', permission: 'ai:kb' },
  { title: '用户与权限', path: '/admin/users', permission: 'system:user' },
  { title: '经营大屏', path: '/screen', permission: 'dashboard:view' }
]

const authStore = useAuthStore()
const permissionStore = usePermissionStore()
const route = useRoute()
const router = useRouter()

const visibleMenus = computed(() =>
  menus.filter((item) => !item.permission || permissionStore.hasPermission(item.permission))
)

const activeMenu = computed(() => {
  if (route.path.startsWith('/quotations')) {
    return '/quotations'
  }
  return route.path
})

const currentTitle = computed(() => route.meta.title ?? '智选报价云')
const displayName = computed(() => authStore.user?.name ?? '未登录用户')
const displayAccount = computed(() => authStore.user?.username ?? '')

async function handleCommand(command: string): Promise<void> {
  if (command === 'logout') {
    await authStore.logout()
    ElMessage.success('已退出登录')
    await router.replace('/login')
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
          <span class="admin-layout__user">
            {{ displayName }}
            <em v-if="displayAccount" class="admin-layout__account">（{{ displayAccount }}）</em>
          </span>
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

.admin-layout__account {
  font-style: normal;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}

.admin-layout__main {
  background: var(--sq-color-bg);
  padding: 24px;
}
</style>
