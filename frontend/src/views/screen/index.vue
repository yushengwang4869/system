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
const ANIMATION_KEY = 'smartquote:screen-animations'
const DESIGN_WIDTH = 1920
const DESIGN_HEIGHT = 1080

echarts.registerTheme(SCREEN_THEME, {
  color: ['#38bdf8', '#f59e0b', '#a78bfa', '#34d399', '#f472b6', '#60a5fa'],
  backgroundColor: 'transparent',
  textStyle: { color: '#bfdbfe' },
  legend: { textStyle: { color: '#bfdbfe' } },
  tooltip: {
    backgroundColor: 'rgba(7, 18, 37, 0.94)',
    borderColor: 'rgba(56, 189, 248, 0.45)',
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
const nowClock = ref(dayjs().format('YYYY-MM-DD HH:mm:ss'))
const animationsEnabled = ref(
  !isLowEndDevice() && localStorage.getItem(ANIMATION_KEY) !== 'off'
)

const viewport = ref({
  width: typeof window === 'undefined' ? DESIGN_WIDTH : window.innerWidth,
  height: typeof window === 'undefined' ? DESIGN_HEIGHT : window.innerHeight
})

const useScaledStage = computed(
  () => viewport.value.width >= 1024 && viewport.value.width <= 1520
)

const stageStyle = computed(() => {
  if (!useScaledStage.value) return {}
  const scale = Math.min(viewport.value.width / DESIGN_WIDTH, viewport.value.height / DESIGN_HEIGHT)
  const left = Math.max(0, (viewport.value.width - DESIGN_WIDTH * scale) / 2)
  const top = Math.max(0, (viewport.value.height - DESIGN_HEIGHT * scale) / 2)
  return {
    width: `${DESIGN_WIDTH}px`,
    height: `${DESIGN_HEIGHT}px`,
    transform: `translate(${left}px, ${top}px) scale(${scale})`,
    transformOrigin: 'top left'
  }
})

const trendRef = ref<HTMLDivElement>()
const categoryRef = ref<HTMLDivElement>()
const rankingRef = ref<HTMLDivElement>()
let trendChart: echarts.ECharts | null = null
let categoryChart: echarts.ECharts | null = null
let rankingChart: echarts.ECharts | null = null
let clockTimer: ReturnType<typeof setInterval> | undefined

// 大屏统计基准日，需与后端 smartquote.dashboard.anchor-date 保持一致
const STATS_TODAY = '2026-12-07'

const range = computed(() => {
  const end = dayjs(STATS_TODAY)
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
    unit: '人民币',
    value: overview.value.quoteAmount,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'blue'
  },
  {
    label: '成交金额',
    unit: '已确认+已完成',
    value: overview.value.dealAmount,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'amber'
  },
  {
    label: '报价转化率',
    unit: '转单占比',
    value: overview.value.conversionRate,
    formatter: percent,
    accent: 'violet'
  },
  {
    label: '平均客单价',
    unit: '单均成交',
    value: overview.value.avgCustomerValue,
    formatter: (value: number) => `¥${compactMoney(value)}`,
    accent: 'green'
  },
  {
    label: '审批平均时效',
    unit: '小时 (h)',
    value: overview.value.avgApprovalHours,
    formatter: (value: number) => `${value.toFixed(2)} h`,
    accent: 'cyan'
  },
  {
    label: 'AI 方案采纳率',
    unit: '智能选型转化',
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
  const months = trend.value.months
  const lastMonth = months[months.length - 1]
  const lastQuote = trend.value.quoteAmounts[trend.value.quoteAmounts.length - 1]
  const lastDeal = trend.value.dealAmounts[trend.value.dealAmounts.length - 1]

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
    grid: { left: 16, right: 24, top: 44, bottom: 8, containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: months,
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
        lineStyle: { width: 2.5, shadowBlur: 10, shadowColor: 'rgba(56, 189, 248, 0.45)' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(56, 189, 248, 0.38)' },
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
        lineStyle: { width: 2.5, shadowBlur: 10, shadowColor: 'rgba(245, 158, 11, 0.45)' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(245, 158, 11, 0.32)' },
            { offset: 1, color: 'rgba(245, 158, 11, 0)' }
          ])
        },
        data: trend.value.dealAmounts
      },
      ...(lastMonth !== undefined
        ? [
            {
              type: 'effectScatter',
              coordinateSystem: 'cartesian2d',
              silent: true,
              rippleEffect: { scale: 3.2, brushType: 'stroke' },
              symbolSize: 10,
              itemStyle: { color: '#38bdf8', shadowBlur: 14, shadowColor: '#38bdf8' },
              data: [[lastMonth, lastQuote ?? 0]]
            },
            {
              type: 'effectScatter',
              coordinateSystem: 'cartesian2d',
              silent: true,
              rippleEffect: { scale: 3.2, brushType: 'stroke' },
              symbolSize: 10,
              itemStyle: { color: '#fbbf24', shadowBlur: 14, shadowColor: '#fbbf24' },
              data: [[lastMonth, lastDeal ?? 0]]
            }
          ]
        : [])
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
        roseType: 'radius',
        radius: ['26%', '70%'],
        center: ['50%', '52%'],
        itemStyle: { borderColor: '#071225', borderWidth: 2, borderRadius: 6 },
        label: { color: '#bfdbfe', formatter: '{b}\n{d}%' },
        data: categories.value.map((item) => ({ name: item.categoryName, value: item.amount }))
      }
    ]
  }, true)

  const rankingRows = [...ranking.value].reverse()
  const totalRank = rankingRows.length
  rankingChart.setOption({
    animation: animationsEnabled.value,
    backgroundColor: 'transparent',
    grid: { left: 12, right: 56, top: 12, bottom: 8, containLabel: true },
    tooltip: { trigger: 'axis', valueFormatter: (value: number) => `¥${compactMoney(value)}` },
    xAxis: {
      type: 'value',
      axisLabel: { color: '#93c5fd', formatter: (value: number) => compactMoney(value) },
      splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.16)' } }
    },
    yAxis: {
      type: 'category',
      data: rankingRows.map((item, idx) => {
        const rank = totalRank - idx
        if (rank <= 3) return `TOP${rank} ${item.ownerName}`
        return item.ownerName
      }),
      axisLabel: { color: '#bfdbfe' },
      axisLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } }
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 18,
        itemStyle: {
          borderRadius: [0, 8, 8, 0],
          color: (params: { dataIndex: number }) => {
            const rank = totalRank - params.dataIndex
            if (rank === 1) {
              return new echarts.graphic.LinearGradient(0, 0, 1, 0, [
                { offset: 0, color: 'rgba(245, 158, 11, 0.55)' },
                { offset: 1, color: '#fbbf24' }
              ])
            }
            if (rank === 2) {
              return new echarts.graphic.LinearGradient(0, 0, 1, 0, [
                { offset: 0, color: 'rgba(148, 163, 184, 0.5)' },
                { offset: 1, color: '#e2e8f0' }
              ])
            }
            if (rank === 3) {
              return new echarts.graphic.LinearGradient(0, 0, 1, 0, [
                { offset: 0, color: 'rgba(194, 65, 12, 0.5)' },
                { offset: 1, color: '#fb923c' }
              ])
            }
            return new echarts.graphic.LinearGradient(0, 0, 1, 0, [
              { offset: 0, color: 'rgba(56, 189, 248, 0.4)' },
              { offset: 1, color: '#38bdf8' }
            ])
          }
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

function handleResize(): void {
  viewport.value = { width: window.innerWidth, height: window.innerHeight }
  void nextTick().then(() => {
    trendChart?.resize()
    categoryChart?.resize()
    rankingChart?.resize()
  })
}

async function toggleFullscreen(): Promise<void> {
  if (document.fullscreenElement) {
    await document.exitFullscreen()
  } else {
    await document.documentElement.requestFullscreen()
  }
}

function onFullscreenChange(): void {
  setTimeout(handleResize, 120)
}

function toggleAnimations(): void {
  animationsEnabled.value = !animationsEnabled.value
  localStorage.setItem(ANIMATION_KEY, animationsEnabled.value ? 'on' : 'off')
  renderCharts()
}

function startTimers(): void {
  stopTimers()
  clockTimer = setInterval(() => {
    nowClock.value = dayjs().format('YYYY-MM-DD HH:mm:ss')
  }, 1000)
}

function stopTimers(): void {
  if (clockTimer !== undefined) {
    clearInterval(clockTimer)
    clockTimer = undefined
  }
}

function onVisibilityChange(): void {
  if (document.hidden) {
    stopTimers()
  } else {
    nowClock.value = dayjs().format('YYYY-MM-DD HH:mm:ss')
    startTimers()
  }
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && document.fullscreenElement) {
    void document.exitFullscreen()
  }
}

onMounted(async () => {
  await nextTick()
  initCharts()
  window.addEventListener('resize', handleResize)
  document.addEventListener('fullscreenchange', onFullscreenChange)
  document.addEventListener('visibilitychange', onVisibilityChange)
  document.addEventListener('keydown', onKeydown)
  startTimers()
  void load()
})

onBeforeUnmount(() => {
  stopTimers()
  window.removeEventListener('resize', handleResize)
  document.removeEventListener('fullscreenchange', onFullscreenChange)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  document.removeEventListener('keydown', onKeydown)
  trendChart?.dispose()
  categoryChart?.dispose()
  rankingChart?.dispose()
})
</script>

<template>
  <div class="screen-viewport" :class="{ 'is-scaled': useScaledStage }">
    <div class="screen" :style="stageStyle">
      <div class="screen__ambient" :class="{ 'is-paused': !animationsEnabled }" aria-hidden="true">
        <span class="ambient__ring ambient__ring--a">
          <i v-for="n in 6" :key="`a-${n}`" class="ambient__tick" :style="{ '--tick-idx': n }" />
        </span>
        <span class="ambient__ring ambient__ring--b">
          <i v-for="n in 6" :key="`b-${n}`" class="ambient__tick" :style="{ '--tick-idx': n }" />
        </span>
        <span class="ambient__grid" />
      </div>

      <header class="screen__header">
        <div>
          <div class="screen__title-row">
            <h1>智选报价云 · 经营大屏</h1>
            <span class="screen__clock">{{ nowClock }}</span>
          </div>
          <p>{{ rangeText }} · 数据更新于 {{ updatedAt || '—' }} · 点击「刷新」手动更新</p>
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
        <svg class="screen__flowline" viewBox="0 0 1200 10" preserveAspectRatio="none" aria-hidden="true">
          <path d="M0 5 L420 5 L440 2 L760 2 L780 5 L1200 5" stroke="rgba(56,189,248,0.22)" stroke-width="1" fill="none" />
          <path
            class="screen__flowline-beam"
            :class="{ 'is-paused': !animationsEnabled }"
            d="M0 5 L420 5 L440 2 L760 2 L780 5 L1200 5"
            stroke="#38bdf8"
            stroke-width="2"
            fill="none"
          />
        </svg>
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
            <span class="metric__unit">{{ item.unit }}</span>
          </article>
        </section>

        <section class="screen__panels">
          <article class="panel panel--trend">
            <header class="panel__title">近 12 个月报价与成交趋势</header>
            <div ref="trendRef" class="panel__chart" />
          </article>
          <article class="panel panel--category">
            <header class="panel__title">品类热力（玫瑰图）</header>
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
  </div>
</template>

<style scoped>
.screen-viewport {
  width: 100%;
  min-height: 100vh;
  background: #050b1a;
}

.screen-viewport.is-scaled {
  height: 100vh;
  overflow: hidden;
}

.screen {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100vh;
  padding: clamp(14px, 1.8vh, 26px) clamp(18px, 2vw, 40px);
  box-sizing: border-box;
  overflow: hidden;
  color: #dbeafe;
  background:
    radial-gradient(circle at 12% 8%, rgba(37, 99, 235, 0.28), transparent 46%),
    radial-gradient(circle at 88% 92%, rgba(14, 165, 233, 0.2), transparent 42%),
    #050b1a;
  font-family: var(--sq-font-family);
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
  width: min(72vw, 1080px);
  aspect-ratio: 1;
  border-radius: 50%;
  background: conic-gradient(
    from 0deg,
    rgba(56, 189, 248, 0.35) 0deg,
    rgba(56, 189, 248, 0.05) 70deg,
    transparent 160deg,
    rgba(56, 189, 248, 0.22) 220deg,
    transparent 360deg
  );
  mask-image: radial-gradient(circle, transparent 67.5%, #000 68%, #000 69.2%, transparent 69.7%);
  transform: translate(-50%, -50%) rotateX(68deg);
  animation: ambient-spin 22s linear infinite;
}

.ambient__ring--b {
  width: min(50vw, 760px);
  background: conic-gradient(
    from 180deg,
    rgba(251, 191, 36, 0.32) 0deg,
    transparent 110deg,
    rgba(56, 189, 248, 0.2) 220deg,
    transparent 360deg
  );
  animation-duration: 16s;
  animation-direction: reverse;
}

.ambient__tick {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 8px;
  height: 8px;
  margin: -4px 0 0 -4px;
  border-radius: 50%;
  background: #38bdf8;
  box-shadow: 0 0 12px #38bdf8;
  transform: rotate(calc(var(--tick-idx) * 60deg)) translateY(-50%);
}

.ambient__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.07) 1px, transparent 1px);
  background-size: 64px 64px;
  mask-image: radial-gradient(circle at 50% 42%, #000 0%, transparent 72%);
  opacity: 0.55;
}

.screen__ambient.is-paused .ambient__ring {
  animation: none;
}

@keyframes ambient-spin {
  from { transform: translate(-50%, -50%) rotateX(68deg) rotate(0deg); }
  to { transform: translate(-50%, -50%) rotateX(68deg) rotate(360deg); }
}

.screen__header {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  margin-bottom: 6px;
}

.screen__title-row {
  display: flex;
  align-items: center;
  gap: 16px;
}

.screen__header h1 {
  margin: 0;
  font-size: clamp(22px, 1.6vw, 30px);
  font-weight: 700;
  letter-spacing: 2px;
  background: linear-gradient(90deg, #7dd3fc, #f0f9ff 60%, #fbbf24);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.screen__clock {
  padding: 4px 12px;
  border: 1px solid rgba(56, 189, 248, 0.32);
  border-radius: 999px;
  background: rgba(15, 34, 61, 0.72);
  color: #7dd3fc;
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.5px;
}

.screen__header p {
  margin: 6px 0 0;
  color: #7f9cc0;
  font-size: 13px;
}

.screen__flowline {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: 10px;
  pointer-events: none;
}

.screen__flowline-beam {
  stroke-dasharray: 140 1100;
  stroke-dashoffset: 1240;
  animation: flow-dash 4.5s linear infinite;
}

.screen__flowline-beam.is-paused {
  animation: none;
}

@keyframes flow-dash {
  to { stroke-dashoffset: 0; }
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
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.screen__select:focus,
.screen__btn:hover {
  border-color: rgba(125, 211, 252, 0.85);
  box-shadow: 0 0 12px rgba(56, 189, 248, 0.28);
}

.screen__body {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}

.screen__metrics {
  display: grid;
  flex: 0 0 auto;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 16px;
}

.metric {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  overflow: hidden;
  background: linear-gradient(160deg, rgba(17, 38, 68, 0.92), rgba(7, 18, 37, 0.92));
  border: 1px solid rgba(56, 189, 248, 0.2);
  border-radius: 10px;
  transition: transform 0.2s ease, border-color 0.2s ease;
}

.metric:hover {
  transform: translateY(-2px);
  border-color: rgba(125, 211, 252, 0.5);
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

.metric::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(120deg, transparent 30%, rgba(125, 211, 252, 0.14) 50%, transparent 70%);
  transform: translateX(-120%);
  transition: transform 0.6s ease;
  pointer-events: none;
}

.metric:hover::after {
  transform: translateX(120%);
}

.metric--blue { --metric-accent: #38bdf8; }
.metric--amber { --metric-accent: #f59e0b; }
.metric--violet { --metric-accent: #a78bfa; }
.metric--green { --metric-accent: #34d399; }
.metric--cyan { --metric-accent: #22d3ee; }
.metric--pink { --metric-accent: #f472b6; }

.metric__label {
  color: #8fb2d4;
  font-size: 13px;
  letter-spacing: 1px;
}

.metric__value {
  color: #f0f9ff;
  font-size: clamp(20px, 1.5vw, 28px);
  font-weight: 700;
  text-shadow: 0 0 18px var(--metric-accent);
}

.metric__unit {
  color: #6b8eb3;
  font-size: 11px;
}

.screen__panels {
  display: grid;
  flex: 1 1 auto;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  grid-template-rows: minmax(0, 1.15fr) minmax(0, 1fr);
  gap: 16px;
  min-height: 0;
}

.panel {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 14px 18px;
  overflow: hidden;
  background: linear-gradient(150deg, rgba(13, 32, 58, 0.9), rgba(6, 15, 31, 0.92));
  border: 1px solid rgba(56, 189, 248, 0.2);
  border-radius: 10px;
}

.panel--trend {
  grid-column: 1 / -1;
}

.panel__title {
  flex: 0 0 auto;
  margin-bottom: 6px;
  color: #bfe3ff;
  font-size: 16px;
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
  background: rgba(4, 10, 22, 0.78);
  font-size: 15px;
}

@media (max-width: 1023px) {
  .screen {
    height: auto;
    min-height: 100vh;
    overflow: auto;
  }

  .screen__header {
    flex-direction: column;
    align-items: flex-start;
  }

  .screen__metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .screen__panels {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: repeat(3, 300px);
  }

  .panel--trend {
    grid-column: auto;
  }
}
</style>
