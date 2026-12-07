<script setup lang="ts">
import {
  Box,
  Document,
  DocumentAdd,
  MagicStick,
  Stamp,
  TrendCharts
} from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { type Component, computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { dashboardApi, type MySummary } from '@/api/dashboard'
import { productApi, type ProductVO } from '@/api/product'
import PageState from '@/components/base/PageState.vue'
import RollingNumber from '@/components/base/RollingNumber.vue'
import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'
import { isLowEndDevice } from '@/utils/device'
import { formatMoney } from '@/utils/money'
import { QUOTATION_STATUS, QUOTATION_STATUS_TAG } from '@/utils/quotation'

const ROLE_LABEL: Record<string, string> = {
  ADMIN: '系统管理员',
  MANAGER: '销售主管',
  SALES: '销售顾问',
  CUSTOMER: '客户',
  VIEWER: '只读访客'
}
const ANIMATION_KEY = 'smartquote:home-animations'
const CATEGORY_GRADIENTS = [
  'linear-gradient(135deg, #1d4ed8 0%, #38bdf8 100%)',
  'linear-gradient(135deg, #0f766e 0%, #2dd4bf 100%)',
  'linear-gradient(135deg, #6d28d9 0%, #a78bfa 100%)',
  'linear-gradient(135deg, #b45309 0%, #fbbf24 100%)'
]

interface QuickEntry {
  key: string
  title: string
  desc: string
  path: string
  icon: Component
  gradient: string
  permission: string
  count?: number
}

const router = useRouter()
const authStore = useAuthStore()
const permissionStore = usePermissionStore()

const summary = ref<MySummary | null>(null)
const summaryLoading = ref(false)
const summaryError = ref('')
const products = ref<ProductVO[]>([])
const productsLoading = ref(false)
const productsError = ref('')

const animationsEnabled = ref(
  !isLowEndDevice() && localStorage.getItem(ANIMATION_KEY) !== 'off'
)

const user = computed(() => authStore.user)
const roleLabel = computed(() => ROLE_LABEL[user.value?.roleCode ?? ''] ?? user.value?.roleCode ?? '用户')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return '上午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
const today = computed(() => dayjs().format('YYYY年M月D日'))

const quickEntries = computed<QuickEntry[]>(() => [
  {
    key: 'select',
    title: 'AI 智能选型',
    desc: '描述需求，生成推荐方案',
    path: '/select',
    icon: MagicStick,
    gradient: 'linear-gradient(135deg, #2563eb, #0ea5e9)',
    permission: 'ai:chat'
  },
  {
    key: 'quotation',
    title: '新建报价',
    desc: '选择商品，快速出价',
    path: '/quotations/new',
    icon: DocumentAdd,
    gradient: 'linear-gradient(135deg, #059669, #34d399)',
    permission: 'quotation:create'
  },
  {
    key: 'approval',
    title: '待办审批',
    desc: '处理折扣审批与超时任务',
    path: '/approvals',
    icon: Stamp,
    gradient: 'linear-gradient(135deg, #d97706, #fbbf24)',
    permission: 'approval:view',
    count: summary.value?.pendingApprovalCount
  },
  {
    key: 'product',
    title: '商品浏览',
    desc: '查看在售商品与阶梯价',
    path: '/admin/products',
    icon: Box,
    gradient: 'linear-gradient(135deg, #4f46e5, #818cf8)',
    permission: 'product:view'
  }
].filter((entry) => permissionStore.hasPermission(entry.permission)))

const statCards = computed(() => [
  {
    key: 'quotation',
    label: '我的报价数',
    value: summary.value?.myQuotationCount ?? 0,
    formatter: (v: number) => `${Math.round(v)} 份`,
    icon: Document,
    accent: 'linear-gradient(180deg, #2563eb, #38bdf8)',
    permission: 'quotation:view'
  },
  {
    key: 'approval',
    label: '待我审批',
    value: summary.value?.pendingApprovalCount ?? 0,
    formatter: (v: number) => `${Math.round(v)} 项`,
    icon: Stamp,
    accent: 'linear-gradient(180deg, #d97706, #fbbf24)',
    permission: 'approval:view'
  },
  {
    key: 'deal',
    label: '本月成交额',
    value: summary.value?.monthDealAmount ?? 0,
    formatter: (v: number) => formatMoney(v),
    icon: TrendCharts,
    accent: 'linear-gradient(180deg, #059669, #34d399)',
    permission: 'order:view'
  }
].filter((card) => permissionStore.hasPermission(card.permission)))

const recentQuotations = computed(() => summary.value?.recentQuotations ?? [])

function productGradient(product: ProductVO): string {
  const idx = Math.abs(product.categoryId || product.id) % CATEGORY_GRADIENTS.length
  return CATEGORY_GRADIENTS[idx]
}

async function loadSummary(): Promise<void> {
  summaryLoading.value = true
  summaryError.value = ''
  try {
    summary.value = await dashboardApi.mySummary()
  } catch (reason) {
    summaryError.value = reason instanceof Error ? reason.message : '个人数据加载失败'
  } finally {
    summaryLoading.value = false
  }
}

async function loadProducts(): Promise<void> {
  if (!permissionStore.hasPermission('product:view')) {
    return
  }
  productsLoading.value = true
  productsError.value = ''
  try {
    const result = await productApi.page({ status: 1, page: 1, size: 6 })
    products.value = result.records
  } catch (reason) {
    productsError.value = reason instanceof Error ? reason.message : '推荐商品加载失败'
  } finally {
    productsLoading.value = false
  }
}

function toggleAnimations(): void {
  animationsEnabled.value = !animationsEnabled.value
  localStorage.setItem(ANIMATION_KEY, animationsEnabled.value ? 'on' : 'off')
}

function go(path: string): void {
  void router.push(path)
}

onMounted(() => {
  void loadSummary()
  void loadProducts()
})
</script>

<template>
  <div class="home">
    <section class="home-hero">
      <div class="home-hero__content">
        <p class="home-hero__date">{{ today }} · {{ roleLabel }}</p>
        <h1>{{ greeting }}，{{ user?.name ?? user?.username ?? '用户' }}</h1>
        <p class="home-hero__desc">
          今天可以从智能选型开始，快速生成报价；有审批待办时也别忘了及时处理。
        </p>
        <div class="home-hero__actions">
          <el-button
            v-if="permissionStore.hasPermission('ai:chat')"
            type="primary"
            size="large"
            @click="go('/select')"
          >
            <el-icon><MagicStick /></el-icon>
            开始智能选型
          </el-button>
          <el-button
            v-if="permissionStore.hasPermission('quotation:create')"
            size="large"
            @click="go('/quotations/new')"
          >
            <el-icon><DocumentAdd /></el-icon>
            新建报价
          </el-button>
          <el-button link class="home-hero__toggle" @click="toggleAnimations">
            动效{{ animationsEnabled ? '开' : '关' }}
          </el-button>
        </div>
      </div>

      <div class="home-hero__visual" :class="{ 'is-paused': !animationsEnabled }" aria-hidden="true">
        <div class="holo">
          <span class="holo__scan" />
          <span class="holo__ring holo__ring--x" />
          <span class="holo__ring holo__ring--y" />
          <span class="holo__orbit"><i /></span>
          <div class="holo__core">
            <strong>AI</strong>
            <small>智能报价引擎</small>
          </div>
        </div>
      </div>
    </section>

    <section class="home-stats">
      <article v-for="card in statCards" :key="card.key" class="stat-card">
        <span class="stat-card__bar" :style="{ background: card.accent }" aria-hidden="true" />
        <div class="stat-card__head">
          <span class="stat-card__label">{{ card.label }}</span>
          <span class="stat-card__icon">
            <el-icon><component :is="card.icon" /></el-icon>
          </span>
        </div>
        <el-skeleton v-if="summaryLoading" animated>
          <template #template>
            <el-skeleton-item variant="h1" style="width: 70%; height: 28px" />
          </template>
        </el-skeleton>
        <button v-else-if="summaryError" type="button" class="stat-card__error" @click="loadSummary">
          加载失败，点击重试
        </button>
        <strong v-else class="stat-card__value">
          <RollingNumber
            :value="card.value"
            :animate="animationsEnabled"
            :formatter="card.formatter"
          />
        </strong>
      </article>
    </section>

    <section class="home-section">
      <div class="home-section__header">
        <h2>快捷入口</h2>
      </div>
      <div class="quick-grid">
        <button
          v-for="entry in quickEntries"
          :key="entry.key"
          type="button"
          class="quick-card"
          @click="go(entry.path)"
        >
          <span class="quick-card__badge" :style="{ background: entry.gradient }">
            <el-icon><component :is="entry.icon" /></el-icon>
          </span>
          <span class="quick-card__body">
            <strong>{{ entry.title }}</strong>
            <small>{{ entry.desc }}</small>
          </span>
          <el-badge v-if="entry.count" :value="entry.count" class="quick-card__count" />
        </button>
        <p v-if="quickEntries.length === 0" class="home-empty">当前角色暂无可用入口</p>
      </div>
    </section>

    <section class="home-section">
      <div class="home-section__header">
        <h2>推荐商品</h2>
        <el-button link type="primary" @click="go('/admin/products')">查看全部</el-button>
      </div>
      <PageState
        :loading="productsLoading"
        :error="productsError"
        :empty="!productsLoading && !productsError && products.length === 0"
        empty-text="暂无推荐，去商品库看看"
        @retry="loadProducts"
      >
        <div class="product-grid">
          <article
            v-for="product in products"
            :key="product.id"
            class="product-card"
            @click="go('/select')"
          >
            <div class="product-card__media">
              <el-image v-if="product.imageUrl" :src="product.imageUrl" fit="cover" class="product-card__image">
                <template #error>
                  <div class="product-card__placeholder" :style="{ background: productGradient(product) }">
                    <el-icon class="product-card__placeholder-icon"><Box /></el-icon>
                    <span>{{ product.name.slice(0, 2) }}</span>
                  </div>
                </template>
              </el-image>
              <div v-else class="product-card__placeholder" :style="{ background: productGradient(product) }">
                <el-icon class="product-card__placeholder-icon"><Box /></el-icon>
                <span>{{ product.name.slice(0, 2) }}</span>
              </div>
            </div>
            <div class="product-card__body">
              <strong class="product-card__name">{{ product.name }}</strong>
              <span class="product-card__category">{{ product.categoryName }}</span>
              <span class="product-card__price">{{ formatMoney(product.basePrice) }} / {{ product.unit }}</span>
            </div>
          </article>
        </div>
      </PageState>
    </section>

    <section class="home-section">
      <div class="home-section__header">
        <h2>最近报价</h2>
        <el-button link type="primary" @click="go('/quotations')">查看全部</el-button>
      </div>
      <PageState
        :loading="summaryLoading"
        :error="summaryError"
        :empty="!summaryLoading && !summaryError && recentQuotations.length === 0"
        empty-text="还没有报价，创建第一份"
        @retry="loadSummary"
      >
        <div class="recent-list">
          <button
            v-for="quotation in recentQuotations"
            :key="quotation.id"
            type="button"
            class="recent-row"
            @click="go(`/quotations/${quotation.id}`)"
          >
            <span class="recent-row__main">
              <strong>{{ quotation.title }}</strong>
              <small>{{ quotation.quoteNo }} · {{ quotation.customerName || '未关联客户' }}</small>
            </span>
            <span class="recent-row__amount">{{ formatMoney(quotation.finalAmount) }}</span>
            <el-tag :type="QUOTATION_STATUS_TAG[quotation.status] ?? 'info'" size="small">
              {{ QUOTATION_STATUS[quotation.status] ?? quotation.status }}
            </el-tag>
            <span class="recent-row__time">{{ formatDateTime(quotation.createdAt) }}</span>
          </button>
        </div>
      </PageState>
    </section>
  </div>
</template>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  gap: var(--sq-space-lg);
}

.home-hero {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(200px, 0.6fr);
  align-items: center;
  padding: clamp(24px, 3vw, 44px);
  overflow: hidden;
  color: #e6f4ff;
  background:
    radial-gradient(circle at 82% 18%, rgba(56, 189, 248, 0.34), transparent 44%),
    radial-gradient(circle at 12% 90%, rgba(251, 191, 36, 0.18), transparent 36%),
    linear-gradient(130deg, #0b1e3d, #102a52 55%, #0a1730);
  border-radius: var(--sq-radius-lg);
  box-shadow: 0 18px 40px rgba(15, 52, 96, 0.22);
}

.home-hero__content {
  position: relative;
  z-index: 2;
}

.home-hero__date {
  margin: 0 0 10px;
  color: #8fc7ee;
  font-size: 13px;
  letter-spacing: 1px;
}

.home-hero h1 {
  margin: 0;
  font-size: clamp(24px, 2.2vw, 34px);
  font-weight: 700;
  letter-spacing: 1px;
}

.home-hero__desc {
  max-width: 560px;
  margin: 14px 0 22px;
  color: #a9c9e6;
  line-height: 1.8;
}

.home-hero__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.home-hero__toggle {
  color: #8fc7ee;
}

.home-hero__visual {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 210px;
  perspective: 900px;
}

.holo {
  position: relative;
  width: clamp(168px, 15vw, 238px);
  height: clamp(168px, 15vw, 238px);
  transform-style: preserve-3d;
  animation: holo-float 6s ease-in-out infinite;
}

.holo__scan {
  position: absolute;
  inset: -6%;
  border-radius: 50%;
  background: conic-gradient(from 0deg, rgba(56, 189, 248, 0.42), transparent 34%, transparent 100%);
  mask-image: radial-gradient(circle, transparent 58%, #000 62%, #000 98%, transparent 100%);
  transform: translateZ(-20px);
  animation: holo-spin 5.5s linear infinite;
}

.holo__ring {
  position: absolute;
  inset: 0;
  border: 1.5px solid rgba(56, 189, 248, 0.58);
  border-radius: 50%;
  box-shadow: 0 0 24px rgba(56, 189, 248, 0.28) inset;
}

.holo__ring--x {
  transform: translateZ(-36px) rotateX(68deg) scale(1.04);
  animation: holo-pulse 4s ease-in-out infinite;
}

.holo__ring--y {
  border-color: rgba(251, 191, 36, 0.48);
  transform: translateZ(28px) rotateY(66deg) scale(0.92);
  animation: holo-pulse 5s ease-in-out infinite reverse;
}

.holo__orbit {
  position: absolute;
  inset: 10%;
  border: 1px dashed rgba(125, 211, 252, 0.45);
  border-radius: 50%;
  transform: translateZ(42px);
  animation: holo-orbit-spin 12s linear infinite;
}

.holo__orbit i {
  position: absolute;
  top: -4px;
  left: 50%;
  width: 9px;
  height: 9px;
  margin-left: -4.5px;
  background: #fbbf24;
  border-radius: 50%;
  box-shadow: 0 0 14px #fbbf24;
}

.holo__core {
  position: absolute;
  top: 50%;
  left: 50%;
  display: flex;
  width: 44%;
  height: 44%;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #e0f2fe;
  background: linear-gradient(155deg, rgba(14, 165, 233, 0.56), rgba(15, 23, 42, 0.9));
  border: 1px solid rgba(125, 211, 252, 0.68);
  border-radius: 18px;
  box-shadow: 0 10px 34px rgba(56, 189, 248, 0.42);
  transform: translate(-50%, -50%) translateZ(60px) rotateX(10deg) rotateY(-12deg);
}

.holo__core strong {
  font-size: clamp(22px, 2vw, 32px);
  letter-spacing: 2px;
}

.holo__core small {
  margin-top: 4px;
  color: #bae6fd;
  font-size: 10px;
  letter-spacing: 1px;
}

.home-hero__visual.is-paused .holo,
.home-hero__visual.is-paused .holo__scan,
.home-hero__visual.is-paused .holo__ring,
.home-hero__visual.is-paused .holo__orbit {
  animation: none;
}

@keyframes holo-float {
  0%, 100% { transform: translateY(-6px); }
  50% { transform: translateY(8px); }
}

@keyframes holo-pulse {
  0%, 100% { opacity: 0.72; }
  50% { opacity: 1; }
}

@keyframes holo-spin {
  to { transform: translateZ(-20px) rotate(360deg); }
}

@keyframes holo-orbit-spin {
  to { transform: translateZ(42px) rotate(360deg); }
}

.home-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--sq-space-md);
}

.stat-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 20px 22px 20px 24px;
  overflow: hidden;
  background: var(--sq-color-surface);
  border: 1px solid #e7edf6;
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--sq-shadow-hover);
}

.stat-card__bar {
  position: absolute;
  top: 12px;
  bottom: 12px;
  left: 0;
  width: 3px;
  border-radius: 0 3px 3px 0;
}

.stat-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-card__label {
  color: var(--sq-color-text-secondary);
  font-size: 13px;
  font-weight: 500;
}

.stat-card__icon {
  display: inline-flex;
  width: 32px;
  height: 32px;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: var(--sq-color-primary-soft);
  color: var(--sq-color-primary);
  font-size: 16px;
}

.stat-card__value {
  font-size: clamp(22px, 1.8vw, 30px);
  font-weight: 700;
  color: #0f172a;
}

.stat-card__error {
  align-self: flex-start;
  padding: 0;
  color: var(--sq-color-danger);
  background: none;
  border: none;
  font-size: 13px;
  cursor: pointer;
}

.home-section {
  display: flex;
  flex-direction: column;
  gap: var(--sq-space-md);
}

.home-section__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.home-section__header h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  color: #0f172a;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--sq-space-md);
}

.quick-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px;
  overflow: hidden;
  text-align: left;
  background: var(--sq-color-surface);
  border: 1px solid #e7edf6;
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.quick-card::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(120deg, transparent 30%, rgba(56, 189, 248, 0.16) 50%, transparent 70%);
  transform: translateX(-120%);
  transition: transform 0.6s ease;
  pointer-events: none;
}

.quick-card:hover {
  border-color: #93c5fd;
  box-shadow: var(--sq-shadow-hover);
  transform: translateY(-2px);
}

.quick-card:hover::after {
  transform: translateX(120%);
}

.quick-card__badge {
  display: flex;
  width: 44px;
  height: 44px;
  flex: none;
  align-items: center;
  justify-content: center;
  color: #ffffff;
  border-radius: 12px;
  font-size: 20px;
  box-shadow: 0 6px 14px rgba(37, 99, 235, 0.22);
}

.quick-card__body {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
}

.quick-card__body strong {
  font-size: 15px;
  color: #0f172a;
}

.quick-card__body small {
  color: var(--sq-color-text-secondary);
  font-size: 12px;
}

.quick-card__count {
  position: absolute;
  top: 10px;
  right: 12px;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: var(--sq-space-md);
}

.product-card {
  overflow: hidden;
  background: var(--sq-color-surface);
  border: 1px solid #e7edf6;
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.product-card:hover {
  border-color: #93c5fd;
  box-shadow: var(--sq-shadow-hover);
  transform: translateY(-3px);
}

.product-card__media {
  overflow: hidden;
  height: 108px;
}

.product-card__image,
.product-card__placeholder {
  display: flex;
  width: 100%;
  height: 108px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #ffffff;
  font-size: 16px;
  font-weight: 700;
  transition: transform 0.3s ease;
}

.product-card:hover .product-card__image,
.product-card:hover .product-card__placeholder {
  transform: scale(1.06);
}

.product-card__placeholder-icon {
  font-size: 24px;
  opacity: 0.9;
}

.product-card__body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
}

.product-card__name {
  overflow: hidden;
  font-size: 13px;
  color: #0f172a;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__category {
  color: var(--sq-color-text-secondary);
  font-size: 11px;
}

.product-card__price {
  color: var(--sq-color-primary);
  font-size: 13px;
  font-weight: 700;
}

.recent-list {
  overflow: hidden;
  background: var(--sq-color-surface);
  border: 1px solid #e7edf6;
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
}

.recent-row {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 120px 90px 160px;
  gap: 12px;
  align-items: center;
  width: 100%;
  padding: 14px 18px;
  text-align: left;
  background: none;
  border: none;
  border-bottom: 1px solid #eef2f7;
  cursor: pointer;
  transition: background-color 0.18s ease;
}

.recent-row::before {
  content: '';
  position: absolute;
  top: 6px;
  bottom: 6px;
  left: 0;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--sq-color-primary);
  transform: scaleY(0);
  transition: transform 0.18s ease;
}

.recent-row:last-child {
  border-bottom: none;
}

.recent-row:hover {
  background: var(--sq-color-primary-soft);
}

.recent-row:hover::before {
  transform: scaleY(1);
}

.recent-row__main {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 3px;
}

.recent-row__main strong {
  overflow: hidden;
  color: #0f172a;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-row__main small {
  color: var(--sq-color-text-secondary);
}

.recent-row__amount {
  font-weight: 700;
  color: #0f172a;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.recent-row__time {
  color: var(--sq-color-text-secondary);
  font-size: 12px;
  text-align: right;
}

.home-empty {
  margin: 0;
  color: var(--sq-color-text-secondary);
}

@media (max-width: 1280px) {
  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1040px) {
  .home-hero {
    grid-template-columns: minmax(0, 1fr);
  }

  .home-hero__visual {
    position: absolute;
    right: 16px;
    top: 50%;
    transform: translateY(-50%);
    opacity: 0.28;
    pointer-events: none;
  }
}

@media (max-width: 900px) {
  .home-stats,
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .recent-row {
    grid-template-columns: minmax(0, 1fr) 100px;
  }

  .recent-row__time {
    display: none;
  }
}
</style>
