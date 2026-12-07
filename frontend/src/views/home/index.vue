<script setup lang="ts">
import dayjs from 'dayjs'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { dashboardApi, type MySummary } from '@/api/dashboard'
import { productApi, type ProductVO } from '@/api/product'
import PageState from '@/components/base/PageState.vue'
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

interface QuickEntry {
  key: string
  title: string
  desc: string
  path: string
  badge: string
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
    badge: 'AI',
    permission: 'ai:chat'
  },
  {
    key: 'quotation',
    title: '新建报价',
    desc: '选择商品，快速出价',
    path: '/quotations/new',
    badge: '报',
    permission: 'quotation:create'
  },
  {
    key: 'approval',
    title: '待办审批',
    desc: '处理折扣审批与超时任务',
    path: '/approvals',
    badge: '审',
    permission: 'approval:view',
    count: summary.value?.pendingApprovalCount
  },
  {
    key: 'product',
    title: '商品浏览',
    desc: '查看在售商品与阶梯价',
    path: '/admin/products',
    badge: '品',
    permission: 'product:view'
  }
].filter((entry) => permissionStore.hasPermission(entry.permission)))

const statCards = computed(() => [
  {
    key: 'quotation',
    label: '我的报价数',
    value: `${summary.value?.myQuotationCount ?? 0} 份`,
    permission: 'quotation:view'
  },
  {
    key: 'approval',
    label: '待我审批',
    value: `${summary.value?.pendingApprovalCount ?? 0} 项`,
    permission: 'approval:view'
  },
  {
    key: 'deal',
    label: '本月成交额',
    value: formatMoney(summary.value?.monthDealAmount ?? 0),
    permission: 'order:view'
  }
].filter((card) => permissionStore.hasPermission(card.permission)))

const recentQuotations = computed(() => summary.value?.recentQuotations ?? [])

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
          <el-button v-if="permissionStore.hasPermission('ai:chat')" type="primary" size="large" @click="go('/select')">
            开始智能选型
          </el-button>
          <el-button
            v-if="permissionStore.hasPermission('quotation:create')"
            size="large"
            @click="go('/quotations/new')"
          >
            新建报价
          </el-button>
          <el-button link class="home-hero__toggle" @click="toggleAnimations">
            动效{{ animationsEnabled ? '开' : '关' }}
          </el-button>
        </div>
      </div>

      <div class="home-hero__visual" :class="{ 'is-paused': !animationsEnabled }" aria-hidden="true">
        <div class="holo">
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
        <span class="stat-card__label">{{ card.label }}</span>
        <el-skeleton v-if="summaryLoading" animated>
          <template #template>
            <el-skeleton-item variant="h1" style="width: 70%; height: 28px" />
          </template>
        </el-skeleton>
        <button v-else-if="summaryError" type="button" class="stat-card__error" @click="loadSummary">
          加载失败，点击重试
        </button>
        <strong v-else class="stat-card__value">{{ card.value }}</strong>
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
          <span class="quick-card__badge">{{ entry.badge }}</span>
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
            <el-image v-if="product.imageUrl" :src="product.imageUrl" fit="cover" class="product-card__image">
              <template #error>
                <div class="product-card__placeholder">{{ product.name.slice(0, 1) }}</div>
              </template>
            </el-image>
            <div v-else class="product-card__placeholder">{{ product.name.slice(0, 1) }}</div>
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
  grid-template-columns: minmax(0, 1.4fr) minmax(220px, 0.6fr);
  align-items: center;
  padding: clamp(24px, 3vw, 44px);
  overflow: hidden;
  color: #e6f4ff;
  background:
    radial-gradient(circle at 82% 18%, rgba(56, 189, 248, 0.32), transparent 42%),
    radial-gradient(circle at 12% 90%, rgba(251, 191, 36, 0.18), transparent 36%),
    linear-gradient(130deg, #0b1e3d, #102a52 55%, #0a1730);
  border-radius: var(--sq-radius-lg);
  box-shadow: 0 18px 40px rgba(15, 52, 96, 0.22);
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
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 220px;
  perspective: 900px;
}

.holo {
  position: relative;
  width: clamp(180px, 16vw, 250px);
  height: clamp(180px, 16vw, 250px);
  transform-style: preserve-3d;
  animation: holo-float 6s ease-in-out infinite;
}

.holo__ring {
  position: absolute;
  inset: 0;
  border: 1px solid rgba(56, 189, 248, 0.55);
  border-radius: 50%;
  box-shadow: 0 0 24px rgba(56, 189, 248, 0.25) inset;
}

.holo__ring--x {
  transform: rotateX(68deg) scale(1.02);
  animation: holo-pulse 4s ease-in-out infinite;
}

.holo__ring--y {
  border-color: rgba(251, 191, 36, 0.42);
  transform: rotateY(66deg) scale(0.92);
  animation: holo-pulse 5s ease-in-out infinite reverse;
}

.holo__orbit {
  position: absolute;
  inset: 12%;
  border: 1px dashed rgba(125, 211, 252, 0.35);
  border-radius: 50%;
  animation: holo-spin 14s linear infinite;
}

.holo__orbit i {
  position: absolute;
  top: -4px;
  left: 50%;
  width: 8px;
  height: 8px;
  margin-left: -4px;
  background: #fbbf24;
  border-radius: 50%;
  box-shadow: 0 0 14px #fbbf24;
}

.holo__core {
  position: absolute;
  top: 50%;
  left: 50%;
  display: flex;
  width: 42%;
  height: 42%;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #e0f2fe;
  background: linear-gradient(160deg, rgba(14, 165, 233, 0.5), rgba(15, 23, 42, 0.86));
  border: 1px solid rgba(125, 211, 252, 0.55);
  border-radius: 18px;
  box-shadow: 0 0 34px rgba(56, 189, 248, 0.35);
  transform: translate(-50%, -50%) rotateX(10deg) rotateY(-12deg);
}

.holo__core strong {
  font-size: clamp(22px, 2vw, 32px);
  letter-spacing: 2px;
}

.holo__core small {
  margin-top: 4px;
  color: #93c5fd;
  font-size: 10px;
  letter-spacing: 1px;
}

.home-hero__visual.is-paused .holo,
.home-hero__visual.is-paused .holo__ring,
.home-hero__visual.is-paused .holo__orbit {
  animation: none;
}

@keyframes holo-float {
  0%, 100% { transform: translateY(-6px); }
  50% { transform: translateY(8px); }
}

@keyframes holo-pulse {
  0%, 100% { opacity: 0.75; }
  50% { opacity: 1; }
}

@keyframes holo-spin {
  to { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .holo,
  .holo__ring,
  .holo__orbit {
    animation: none !important;
  }
}

.home-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--sq-space-md);
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 20px 22px;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
}

.stat-card__label {
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.stat-card__value {
  font-size: clamp(22px, 1.8vw, 30px);
  font-weight: 700;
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
  text-align: left;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s, border-color 0.2s;
}

.quick-card:hover {
  border-color: var(--sq-color-primary);
  box-shadow: 0 10px 24px rgba(37, 99, 235, 0.12);
  transform: translateY(-2px);
}

.quick-card__badge {
  display: flex;
  width: 42px;
  height: 42px;
  flex: none;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(140deg, #2563eb, #0ea5e9);
  border-radius: 12px;
  font-weight: 700;
}

.quick-card__body {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
}

.quick-card__body strong {
  font-size: 15px;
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
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
}

.product-card:hover {
  box-shadow: 0 10px 24px rgba(37, 99, 235, 0.12);
  transform: translateY(-2px);
}

.product-card__image,
.product-card__placeholder {
  display: flex;
  width: 100%;
  height: 104px;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(140deg, #1d4ed8, #38bdf8);
  font-size: 30px;
  font-weight: 700;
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
  font-weight: 600;
}

.recent-list {
  overflow: hidden;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
}

.recent-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 120px 90px 160px;
  gap: 12px;
  align-items: center;
  width: 100%;
  padding: 14px 18px;
  text-align: left;
  background: none;
  border: none;
  border-bottom: 1px solid var(--sq-color-border);
  cursor: pointer;
}

.recent-row:last-child {
  border-bottom: none;
}

.recent-row:hover {
  background: rgba(37, 99, 235, 0.04);
}

.recent-row__main {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 3px;
}

.recent-row__main strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-row__main small {
  color: var(--sq-color-text-secondary);
}

.recent-row__amount {
  font-weight: 600;
  text-align: right;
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
  .home-hero {
    grid-template-columns: minmax(0, 1fr);
  }

  .home-hero__visual {
    display: none;
  }

  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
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
