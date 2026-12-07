<script setup lang="ts">
import dayjs from 'dayjs'
import * as echarts from 'echarts'
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import {
  dashboardApi,
  type CategoryHeat,
  type DashboardOverview,
  type DashboardTrend,
  type Ranking
} from '@/api/dashboard'
import RollingNumber from '@/components/base/RollingNumber.vue'
import { formatDateTime } from '@/utils/date'
import { isLowEndDevice } from '@/utils/device'

type Preset = '30' | 'month' | '90'

const SCREEN_THEME = 'smartquote-screen'

echarts.registerTheme(SCREEN_THEME, {
  color: ['#38bdf8', '#f59e0b', '#a78bfa', '#34d399', '#f472b6', '#60a5fa'],
  backgroundColor: 'transparent',
  textStyle: { color: '#bfdbfe' },
  legend: { textStyle: { color: '#bfdbfe' } },
  tooltip: {
    backgroundColor: 'rgba(7, 18, 37, 0.92)',
    borderColor: 'rgba(56, 189, 248, 0.35)',
    textStyle: { color: '#dbeafe' }
  },
  categoryAxis: {
    axisLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } },
    axisLabel: { color: '#93c5fd' },
    splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.16)' } }
  },
  valueAxis: {
    axisLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } },
    axisLabel: { color: '#93c5fd' },
    splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.16)' } }
  }
})

const EMPTY_OVERVIEW: DashboardOverview = {
  quoteAmount: 0,
  dealAmount: 0,
  conversionRate: 0,
  avgCustomerValue: 0,
  avgApprovalHours: 0,
  aiAdoptionRate: 0
}

const router = useRouter()
const preset = ref<Preset>('30')
const overview = ref<DashboardOverview>({ ...EMPTY_OVERVIEW })
const trend = ref<DashboardTrend>({ months: [], quoteAmounts: [], dealAmounts: [] })
const categories = ref<CategoryHeat[]>([])
const ranking = ref<Ranking[]>([])
const loading = ref(false)
const error = ref('')
const updatedAt = ref('')
const animationsEnabled = ref(!isLowEndDevice())

const trendRef = ref<HTMLDivElement>()
const categoryRef = ref<HTMLDivElement>()
const rankingRef = ref<HTMLDivElement>()
let trendChart: echarts.ECharts | null = null
let categoryChart: echarts.ECharts | null = null
let rankingChart: echarts.ECharts | null = null

const range = computed(() => {
  const end = dayjs()
  if (preset.value === 'month') {
    return { start: end.startOf('month').format('YYYY-MM-DD'), end: end.format('YYYY-MM-DD') }
  }
  const days = preset.value === '90' ? 89 : 29
  return { start: end.subtract(days, 'day').format('YYYY-MM-DD'), end: end.format('YYYY-MM-DD') }
})

const rangeText = computed(() => `${range.value.start} ~ ${range.value.end}`)

const metrics = computed(() => [
  {
    label: '报价总额',
    value: overview.value.quoteAmount,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'blue'
  },
  {
    label: '成交金额',
    value: overview.value.dealAmount,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'amber'
  },
  {
    label: '报价转化率',
    value: overview.value.conversionRate,
    formatter: percent,
    accent: 'violet'
  },
  {
    label: '平均客单价',
    value: overview.value.avgCustomerValue,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'green'
  },
  {
    label: '审批平均时效',
    value: overview.value.avgApprovalHours,
    formatter: (value: number) => `${value.toFixed(2)} h`,
    accent: 'cyan'
  },
  {
    label: 'AI 方案采纳率',
    value: overview.value.aiAdoptionRate,
    formatter: percent,
    accent: 'pink'
  }
])

function compactMoney(value: number): string {
  if (!Number.isFinite(value)) return '0.00'
  if (value >= 100000000) return `${(value / 100000000).toFixed(2)} 亿`
  if (value >= 10000) return `${(value / 10000).toFixed(2)} 万`
  return value.toFixed(2)
}

function percent(value: number): string {
  return `${((value || 0) * 100).toFixed(1)}%`
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  const query = { start: range.value.start, end: range.value.end }
  try {
    const [overviewData, trendData, categoryData, rankingData] = await Promise.all([
      dashboardApi.overview(query),
      dashboardApi.trend(12),
      dashboardApi.categoryHeat(query),
      dashboardApi.ranking(10)
    ])
    overview.value = overviewData
    trend.value = trendData
    categories.value = categoryData
    ranking.value = rankingData
    updatedAt.value = formatDateTime(new Date())
    await nextTick()
    renderCharts()
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '大屏数据加载失败'
  } finally {
    loading.value = false
  }
}

function initCharts(): void {
  if (trendRef.value) trendChart = echarts.init(trendRef.value, SCREEN_THEME)
  if (categoryRef.value) categoryChart = echarts.init(categoryRef.value, SCREEN_THEME)
  if (rankingRef.value) rankingChart = echarts.init(rankingRef.value, SCREEN_THEME)
}

function renderCharts(): void {
  if (!trendChart || !categoryChart || !rankingChart) return
  trendChart.setOption({
    animation: animationsEnabled.value,
    backgroundColor: 'transparent',
    color: ['#38bdf8', '#f59e0b'],
    tooltip: { trigger: 'axis' },
    legend: {
      right: 10,
      top: 0,
      textStyle: { color: '#bfdbfe' },
      data: ['报价额', '成交额']
    },
    grid: { left: 16, right: 20, top: 44, bottom: 8, containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.value.months,
      axisLabel: { color: '#93c5fd', formatter: (value: string) => value.slice(2) },
      axisLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } }
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: '#93c5fd', formatter: (value: number) => compactMoney(value) },
      splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.16)' } }
    },
    series: [
      {
        name: '报价额',
        type: 'line',
        smooth: true,
        symbolSize: 6,
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(56, 189, 248, 0.35)' },
            { offset: 1, color: 'rgba(56, 189, 248, 0)' }
          ])
        },
        data: trend.value.quoteAmounts
      },
      {
        name: '成交额',
        type: 'line',
        smooth: true,
        symbolSize: 6,
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(245, 158, 11, 0.3)' },
            { offset: 1, color: 'rgba(245, 158, 11, 0)' }
          ])
        },
        data: trend.value.dealAmounts
      }
    ]
  }, true)

  categoryChart.setOption({
    animation: animationsEnabled.value,
    backgroundColor: 'transparent',
    color: ['#38bdf8', '#a78bfa', '#f59e0b', '#34d399', '#f472b6', '#60a5fa'],
    tooltip: {
      trigger: 'item',
      valueFormatter: (value: number) => `¥${compactMoney(value)}`
    },
    series: [
      {
        type: 'pie',
        radius: ['38%', '68%'],
        center: ['50%', '52%'],
        itemStyle: { borderColor: '#071225', borderWidth: 2 },
        label: { color: '#bfdbfe', formatter: '{b}\n{d}%' },
        data: categories.value.map((item) => ({ name: item.categoryName, value: item.amount }))
      }
    ]
  }, true)

  const rankingRows = [...ranking.value].reverse()
  rankingChart.setOption({
    animation: animationsEnabled.value,
    backgroundColor: 'transparent',
    grid: { left: 12, right: 48, top: 12, bottom: 8, containLabel: true },
    tooltip: { trigger: 'axis', valueFormatter: (value: number) => `¥${compactMoney(value)}` },
    xAxis: {
      type: 'value',
      axisLabel: { color: '#93c5fd', formatter: (value: number) => compactMoney(value) },
      splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.16)' } }
    },
    yAxis: {
      type: 'category',
      data: rankingRows.map((item) => item.ownerName),
      axisLabel: { color: '#bfdbfe' },
      axisLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } }
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 18,
        itemStyle: {
          borderRadius: [0, 8, 8, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: 'rgba(56, 189, 248, 0.45)' },
            { offset: 1, color: '#38bdf8' }
          ])
        },
        label: {
          show: true,
          position: 'right',
          color: '#fbbf24',
          formatter: (params: { value: number }) => compactMoney(params.value)
        },
        data: rankingRows.map((item) => item.dealAmount)
      }
    ]
  }, true)
}

function resizeCharts(): void {
  trendChart?.resize()
  categoryChart?.resize()
  rankingChart?.resize()
}

async function toggleFullscreen(): Promise<void> {
  if (document.fullscreenElement) {
    await document.exitFullscreen()
  } else {
    await document.documentElement.requestFullscreen()
  }
}

function onFullscreenChange(): void {
  setTimeout(resizeCharts, 120)
}

function toggleAnimations(): void {
  animationsEnabled.value = !animationsEnabled.value
  renderCharts()
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && document.fullscreenElement) {
    void document.exitFullscreen()
  }
}

let refreshTimer: ReturnType<typeof setInterval> | undefined

onMounted(async () => {
  await nextTick()
  initCharts()
  window.addEventListener('resize', resizeCharts)
  document.addEventListener('fullscreenchange', onFullscreenChange)
  document.addEventListener('keydown', onKeydown)
  refreshTimer = setInterval(() => {
    if (!loading.value) {
      void load()
    }
  }, 5 * 60 * 1000)
  void load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  document.removeEventListener('fullscreenchange', onFullscreenChange)
  document.removeEventListener('keydown', onKeydown)
  if (refreshTimer) clearInterval(refreshTimer)
  trendChart?.dispose()
  categoryChart?.dispose()
  rankingChart?.dispose()
})
</script>

<template>
  <div class="screen">
    <div class="screen__ambient" :class="{ 'is-paused': !animationsEnabled }" aria-hidden="true">
      <span class="ambient__ring ambient__ring--a" />
      <span class="ambient__ring ambient__ring--b" />
      <span class="ambient__grid" />
    </div>

    <header class="screen__header">
      <div>
        <h1>智选报价云 · 经营大屏</h1>
        <p>{{ rangeText }} · 数据更新于 {{ updatedAt || '—' }} · 每 5 分钟自动刷新</p>
      </div>
      <div class="screen__controls">
        <select v-model="preset" class="screen__select" @change="load">
          <option value="30">近 30 天</option>
          <option value="month">本月</option>
          <option value="90">近 90 天</option>
        </select>
        <button type="button" class="screen__btn" @click="load">刷新</button>
        <button type="button" class="screen__btn" @click="toggleAnimations">
          动效{{ animationsEnabled ? '开' : '关' }}
        </button>
        <button type="button" class="screen__btn" @click="toggleFullscreen">全屏</button>
        <button type="button" class="screen__btn" @click="router.push('/home')">返回</button>
      </div>
    </header>

    <main class="screen__body">
      <section class="screen__metrics">
        <article v-for="item in metrics" :key="item.label" class="metric" :class="`metric--${item.accent}`">
          <span class="metric__label">{{ item.label }}</span>
          <strong class="metric__value">
            <RollingNumber
              :value="item.value"
              :animate="animationsEnabled"
              :formatter="item.formatter"
            />
          </strong>
        </article>
      </section>

      <section class="screen__panels">
        <article class="panel panel--trend">
          <header class="panel__title">近 12 个月报价与成交趋势</header>
          <div ref="trendRef" class="panel__chart" />
        </article>
        <article class="panel panel--category">
          <header class="panel__title">品类热力</header>
          <div ref="categoryRef" class="panel__chart" />
          <div v-if="!categories.length" class="panel__empty">暂无品类数据</div>
        </article>
        <article class="panel panel--ranking">
          <header class="panel__title">销售成交排行 Top10</header>
          <div ref="rankingRef" class="panel__chart" />
          <div v-if="!ranking.length" class="panel__empty">暂无成交数据</div>
        </article>
      </section>
    </main>

    <div v-if="loading" class="screen__overlay">数据加载中…</div>
    <div v-else-if="error" class="screen__overlay">
      <span>{{ error }}</span>
      <button type="button" class="screen__btn" @click="load">重新加载</button>
    </div>
  </div>
</template>

<style scoped>
.screen {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100vh;
  padding: clamp(12px, 1.8vh, 26px) clamp(16px, 2vw, 40px);
  box-sizing: border-box;
  overflow: hidden;
  color: #dbeafe;
  background:
    radial-gradient(circle at 12% 8%, rgba(37, 99, 235, 0.28), transparent 46%),
    radial-gradient(circle at 88% 92%, rgba(14, 165, 233, 0.2), transparent 42%),
    #050b1a;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
}

.screen__ambient {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.ambient__ring {
  position: absolute;
  top: 50%;
  left: 50%;
  width: min(72vw, 1100px);
  aspect-ratio: 1;
  border: 1px solid rgba(56, 189, 248, 0.14);
  border-radius: 50%;
  transform: translate(-50%, -50%) rotateX(72deg);
  animation: ambient-spin 32s linear infinite;
}

.ambient__ring--b {
  width: min(48vw, 760px);
  border-color: rgba(251, 191, 36, 0.12);
  animation-duration: 24s;
  animation-direction: reverse;
}

.ambient__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.07) 1px, transparent 1px);
  background-size: 64px 64px;
  mask-image: radial-gradient(circle at 50% 42%, #000 0%, transparent 72%);
  opacity: 0.5;
}

.screen__ambient.is-paused .ambient__ring {
  animation: none;
}

@keyframes ambient-spin {
  from { rotate: 0deg; }
  to { rotate: 360deg; }
}

.screen__header {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: clamp(8px, 1vh, 16px);
}

.screen__header h1 {
  margin: 0;
  font-size: clamp(20px, 1.6vw, 30px);
  font-weight: 700;
  letter-spacing: 2px;
  background: linear-gradient(90deg, #7dd3fc, #f0f9ff 60%, #fbbf24);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.screen__header p {
  margin: 6px 0 0;
  color: #7f9cc0;
  font-size: clamp(11px, 0.72vw, 14px);
}

.screen__controls {
  display: flex;
  align-items: center;
  gap: 10px;
}

.screen__select,
.screen__btn {
  height: 34px;
  padding: 0 14px;
  color: #cfe7ff;
  background: rgba(15, 34, 61, 0.78);
  border: 1px solid rgba(56, 189, 248, 0.35);
  border-radius: 6px;
  font-size: 13px;
  cursor: pointer;
  outline: none;
}

.screen__select:focus,
.screen__btn:hover {
  border-color: rgba(125, 211, 252, 0.85);
  box-shadow: 0 0 12px rgba(56, 189, 248, 0.25);
}

.screen__body {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: clamp(10px, 1.2vh, 18px);
  min-height: 0;
}

.screen__metrics {
  display: grid;
  flex: 0 0 auto;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: clamp(8px, 0.9vw, 18px);
}

.metric {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: clamp(12px, 1.5vh, 20px) clamp(12px, 1vw, 22px);
  overflow: hidden;
  background: linear-gradient(160deg, rgba(17, 38, 68, 0.92), rgba(7, 18, 37, 0.92));
  border: 1px solid rgba(56, 189, 248, 0.18);
  border-radius: 10px;
}

.metric::before {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 3px;
  content: '';
  background: linear-gradient(90deg, transparent, var(--metric-accent), transparent);
}

.metric--blue { --metric-accent: #38bdf8; }
.metric--amber { --metric-accent: #f59e0b; }
.metric--violet { --metric-accent: #a78bfa; }
.metric--green { --metric-accent: #34d399; }
.metric--cyan { --metric-accent: #22d3ee; }
.metric--pink { --metric-accent: #f472b6; }

.metric__label {
  color: #8fb2d4;
  font-size: clamp(11px, 0.72vw, 14px);
  letter-spacing: 1px;
}

.metric__value {
  color: #f0f9ff;
  font-size: clamp(18px, 1.5vw, 30px);
  font-weight: 700;
  text-shadow: 0 0 18px var(--metric-accent);
}

.screen__panels {
  display: grid;
  flex: 1 1 auto;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  grid-template-rows: minmax(0, 1.25fr) minmax(0, 1fr);
  gap: clamp(10px, 1.2vh, 18px);
  min-height: 0;
}

.panel {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: clamp(10px, 1.1vh, 18px) clamp(14px, 1vw, 22px);
  overflow: hidden;
  background: linear-gradient(150deg, rgba(13, 32, 58, 0.9), rgba(6, 15, 31, 0.92));
  border: 1px solid rgba(56, 189, 248, 0.18);
  border-radius: 10px;
}

.panel--trend {
  grid-column: 1 / -1;
}

.panel__title {
  flex: 0 0 auto;
  margin-bottom: 6px;
  color: #bfe3ff;
  font-size: clamp(13px, 0.9vw, 18px);
  font-weight: 600;
  letter-spacing: 1px;
}

.panel__title::before {
  display: inline-block;
  width: 4px;
  height: 14px;
  margin-right: 8px;
  vertical-align: -2px;
  content: '';
  background: #38bdf8;
  border-radius: 2px;
}

.panel__chart {
  flex: 1 1 auto;
  width: 100%;
  min-height: 0;
}

.panel__empty {
  position: absolute;
  inset: 40px 0 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #64809f;
  font-size: 13px;
}

.screen__overlay {
  position: fixed;
  inset: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  color: #cfe7ff;
  background: rgba(4, 10, 22, 0.72);
  backdrop-filter: blur(2px);
  font-size: 15px;
}

@media (prefers-reduced-motion: reduce) {
  .ambient__ring {
    animation: none !important;
  }
}

@media (max-width: 1280px) {
  .screen {
    height: auto;
    min-height: 100vh;
    overflow: auto;
  }

  .screen__metrics {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .screen__panels {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: repeat(3, 320px);
  }

  .panel--trend {
    grid-column: auto;
  }
}
</style>
