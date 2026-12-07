<script setup lang="ts">
import {
  Box,
  Collection,
  DataAnalysis,
  Document,
  House,
  MagicStick,
  Stamp,
  SwitchButton,
  Tickets,
  User,
  UserFilled
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { type Component as IconComponent, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'

interface MenuItem {
  title: string
  path: string
  icon: IconComponent
  permission?: string
}

const menus: MenuItem[] = [
  { title: '首页', path: '/home', icon: House },
  { title: '智能选型', path: '/select', icon: MagicStick, permission: 'ai:chat' },
  { title: '报价列表', path: '/quotations', icon: Document, permission: 'quotation:view' },
  { title: '审批中心', path: '/approvals', icon: Stamp, permission: 'approval:view' },
  { title: '客户与商机', path: '/customers', icon: User, permission: 'customer:view' },
  { title: '订单', path: '/orders', icon: Tickets, permission: 'order:view' },
  { title: '商品管理', path: '/admin/products', icon: Box, permission: 'product:view' },
  { title: '知识库', path: '/admin/kb', icon: Collection, permission: 'ai:kb' },
  { title: '用户与权限', path: '/admin/users', icon: UserFilled, permission: 'system:user' },
  { title: '经营大屏', path: '/screen', icon: DataAnalysis, permission: 'dashboard:view' }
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
const avatarChar = computed(() => displayName.value.slice(0, 1).toUpperCase())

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
    <el-aside width="224px" class="admin-layout__aside">
      <div class="admin-layout__logo" @click="router.push('/home')">
        <span class="admin-layout__logo-mark">
          <el-icon><MagicStick /></el-icon>
        </span>
        <div class="admin-layout__logo-text">
          <strong>智选报价云</strong>
          <small>SMARTQUOTE CLOUD</small>
        </div>
      </div>

      <el-menu :default-active="activeMenu" router class="admin-layout__menu">
        <el-menu-item v-for="item in visibleMenus" :key="item.path" :index="item.path">
          <el-icon class="admin-layout__menu-icon">
            <component :is="item.icon" />
          </el-icon>
          <span>{{ item.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container class="admin-layout__shell">
      <el-header class="admin-layout__header">
        <div class="admin-layout__header-left">
          <span class="admin-layout__accent-dot" />
          <span class="admin-layout__title">{{ currentTitle }}</span>
        </div>
        <el-dropdown @command="handleCommand">
          <span class="admin-layout__user">
            <span class="admin-layout__avatar">{{ avatarChar }}</span>
            <span class="admin-layout__user-name">{{ displayName }}</span>
            <em v-if="displayAccount" class="admin-layout__account">{{ displayAccount }}</em>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">
                <el-icon><SwitchButton /></el-icon>
                退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <el-main class="admin-layout__main">
        <router-view v-slot="{ Component, route: viewRoute }">
          <transition name="fade-slide" mode="out-in">
            <component :is="Component" :key="viewRoute.fullPath" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin-layout {
  min-height: 100vh;
}

.admin-layout__aside {
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #0b1222 0%, #0f172a 100%);
  color: #e2e8f0;
  border-right: 1px solid rgba(148, 163, 184, 0.1);
}

.admin-layout__logo {
  display: flex;
  align-items: center;
  gap: 11px;
  height: 64px;
  padding: 0 18px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.1);
  cursor: pointer;
}

.admin-layout__logo-mark {
  display: flex;
  width: 34px;
  height: 34px;
  flex: none;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: var(--sq-gradient-primary);
  color: #ffffff;
  font-size: 18px;
  box-shadow: 0 6px 16px rgba(37, 99, 235, 0.38);
}

.admin-layout__logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.admin-layout__logo-text strong {
  font-size: 15px;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 0.5px;
}

.admin-layout__logo-text small {
  margin-top: 2px;
  font-size: 9px;
  letter-spacing: 1.5px;
  color: #7dd3fc;
  opacity: 0.85;
}

.admin-layout__menu {
  flex: 1;
  padding: 10px 8px;
  border-right: none;
  background: transparent;
  --el-menu-text-color: #cbd5e1;
  --el-menu-hover-bg-color: rgba(56, 189, 248, 0.12);
  --el-menu-active-color: #ffffff;
}

.admin-layout__menu :deep(.el-menu-item) {
  height: 42px;
  margin-bottom: 4px;
  border-radius: 8px;
  font-size: 14px;
  transition: background-color 0.18s ease, color 0.18s ease;
}

.admin-layout__menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.92), rgba(14, 165, 233, 0.78));
  font-weight: 600;
  box-shadow: 0 4px 14px rgba(37, 99, 235, 0.28);
}

.admin-layout__menu-icon {
  margin-right: 8px;
  font-size: 16px;
}

.admin-layout__shell {
  min-width: 0;
}

.admin-layout__header {
  display: flex;
  height: 60px;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  background: var(--sq-color-surface);
  border-bottom: 1px solid #e9eef5;
}

.admin-layout__header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.admin-layout__accent-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--sq-gradient-primary);
  box-shadow: 0 0 8px rgba(37, 99, 235, 0.45);
}

.admin-layout__title {
  font-size: 16px;
  font-weight: 600;
  color: #0f172a;
}

.admin-layout__user {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 5px;
  border-radius: 999px;
  background: var(--sq-color-bg-soft);
  border: 1px solid #e6ecf5;
  cursor: pointer;
  color: var(--sq-color-text);
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.admin-layout__user:hover {
  border-color: #bfdbfe;
  background: #eff6ff;
}

.admin-layout__avatar {
  display: inline-flex;
  width: 26px;
  height: 26px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--sq-gradient-primary);
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
}

.admin-layout__user-name {
  font-size: 13px;
  font-weight: 500;
}

.admin-layout__account {
  font-style: normal;
  font-size: 11px;
  color: var(--sq-color-text-secondary);
}

.admin-layout__main {
  background: var(--sq-color-bg);
  padding: 22px 24px;
}
</style>
