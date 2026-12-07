<script setup lang="ts">
import { Tickets } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'

import { customerApi, type CustomerVO } from '@/api/customer'
import { orderApi, type OrderDetail, type OrderListItem } from '@/api/order'
import PageState from '@/components/base/PageState.vue'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'
import { downloadBlob, parseFilename } from '@/utils/download'
import { formatMoney } from '@/utils/money'

const ORDER_STATUS: Record<string, string> = {
  PENDING: '待确认',
  CONFIRMED: '已确认',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
}
const ORDER_STATUS_TAG: Record<string, 'warning' | 'primary' | 'info' | 'success' | 'danger'> = {
  PENDING: 'warning',
  CONFIRMED: 'primary',
  SHIPPED: 'info',
  COMPLETED: 'success',
  CANCELLED: 'danger'
}
const TIMELINE_TYPE: Record<string, 'primary' | 'success' | 'danger' | 'warning' | 'info'> = {
  PENDING: 'warning',
  CONFIRMED: 'primary',
  SHIPPED: 'info',
  COMPLETED: 'success',
  CANCELLED: 'danger'
}
const STATUS_OPTIONS = Object.entries(ORDER_STATUS).map(([value, label]) => ({ value, label }))
const STEP_INDEX: Record<string, number> = {
  PENDING: 0,
  CONFIRMED: 1,
  SHIPPED: 2,
  COMPLETED: 3
}

const permissionStore = usePermissionStore()
const canUpdate = computed(() => permissionStore.hasPermission('order:update'))
const canExport = computed(() => permissionStore.hasPermission('order:export'))
const canViewCustomer = computed(() => permissionStore.hasPermission('customer:view'))
const compactViewport = ref(typeof window !== 'undefined' && window.innerWidth <= 1380)

function onResize(): void {
  compactViewport.value = window.innerWidth <= 1380
}

const filters = reactive({
  status: '',
  customerId: undefined as number | undefined,
  dates: [] as string[]
})
const records = ref<OrderListItem[]>([])
const customers = ref<CustomerVO[]>([])
const loading = ref(false)
const error = ref('')
const pagination = reactive({ page: 1, size: 10, total: 0 })
const exportingId = ref<number>()

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const detail = ref<OrderDetail | null>(null)

const orderStep = computed(() => (detail.value ? (STEP_INDEX[detail.value.status] ?? 0) : 0))

const visibleTimeline = computed(() => {
  if (!detail.value) return []
  const occurred = detail.value.statusTimeline.filter((item) => Boolean(item.time))
  const nextPending = detail.value.statusTimeline.find((item) => !item.time)
  return nextPending ? [...occurred, nextPending] : occurred
})

const executableActions = computed(() => {
  if (!canUpdate.value || !detail.value) return []
  const status = detail.value.status
  const actions: Array<{ toStatus: string; label: string; type: 'primary' | 'success' | 'danger'; plain?: boolean }> = []
  if (status === 'PENDING') {
    actions.push({ toStatus: 'CONFIRMED', label: '确认订单', type: 'primary' })
    actions.push({ toStatus: 'CANCELLED', label: '取消订单', type: 'danger', plain: true })
  } else if (status === 'CONFIRMED') {
    actions.push({ toStatus: 'SHIPPED', label: '确认发货', type: 'primary' })
    actions.push({ toStatus: 'CANCELLED', label: '取消订单', type: 'danger', plain: true })
  } else if (status === 'SHIPPED') {
    actions.push({ toStatus: 'COMPLETED', label: '完成订单', type: 'success' })
  }
  return actions
})

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = await orderApi.page({
      status: filters.status || undefined,
      customerId: filters.customerId,
      start: filters.dates[0],
      end: filters.dates[1],
      page: pagination.page,
      size: pagination.size
    })
    records.value = result.records
    pagination.total = result.total
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '订单列表加载失败'
  } finally {
    loading.value = false
  }
}

function search(): void {
  pagination.page = 1
  void load()
}

function reset(): void {
  Object.assign(filters, { status: '', customerId: undefined, dates: [] })
  search()
}

async function openDetail(row: OrderListItem): Promise<void> {
  detailVisible.value = true
  detail.value = null
  await loadDetail(row.id)
}

async function loadDetail(id: number): Promise<void> {
  detailLoading.value = true
  detailError.value = ''
  try {
    detail.value = await orderApi.detail(id)
  } catch (reason) {
    detailError.value = reason instanceof Error ? reason.message : '订单详情加载失败'
  } finally {
    detailLoading.value = false
  }
}

async function changeStatus(toStatus: string): Promise<void> {
  if (!detail.value) return
  const label = ORDER_STATUS[toStatus] ?? toStatus
  try {
    await ElMessageBox.confirm(
      `确认将订单 ${detail.value.orderNo} 变更为「${label}」？`,
      '订单状态流转',
      { type: toStatus === 'CANCELLED' ? 'warning' : 'info' }
    )
  } catch {
    return
  }
  const orderId = detail.value.id
  try {
    await orderApi.updateStatus(orderId, toStatus)
    ElMessage.success(`订单已变更为${label}`)
    await Promise.all([load(), loadDetail(orderId)])
  } catch {
    // 全局拦截器已提示
  }
}

async function exportOrder(row: OrderListItem): Promise<void> {
  exportingId.value = row.id
  try {
    const response = await orderApi.exportFile(row.id)
    const fallback = `${row.orderNo}.xlsx`
    downloadBlob(response.data, parseFilename(response.headers['content-disposition']) ?? fallback)
  } catch {
    // 全局拦截器已提示
  } finally {
    exportingId.value = undefined
  }
}

onMounted(() => {
  window.addEventListener('resize', onResize)
  void load()
  if (canViewCustomer.value) {
    customerApi.page({ page: 1, size: 100 })
      .then((result) => { customers.value = result.records })
      .catch(() => undefined)
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
})
</script>

<template>
  <div class="order-page">
    <div class="order-page__heading">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Tickets /></el-icon></span>
          订单
        </h1>
        <p>查看转单结果，按状态机推进订单流转</p>
      </div>
    </div>

    <el-card shadow="never" class="order-page__filters">
      <el-form inline @submit.prevent>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部状态" style="width: 140px">
            <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="canViewCustomer" label="客户">
          <el-select
            v-model="filters.customerId"
            clearable
            filterable
            placeholder="全部客户"
            style="width: 200px"
          >
            <el-option v-for="item in customers" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="filters.dates"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 245px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <PageState
        :loading="loading"
        :error="error"
        :empty="!loading && !error && records.length === 0"
        empty-text="暂无订单"
        @retry="load"
      >
        <el-table :data="records" size="small" row-key="id" stripe>
          <el-table-column prop="orderNo" label="订单号" min-width="150" show-overflow-tooltip />
          <el-table-column prop="quoteNo" label="报价单号" min-width="140" show-overflow-tooltip />
          <el-table-column prop="customerName" label="客户" min-width="140" show-overflow-tooltip />
          <el-table-column label="订单金额" width="120" align="right">
            <template #default="{ row }">
              <strong>{{ formatMoney(row.totalAmount) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="98">
            <template #default="{ row }">
              <span class="sq-status-dot" :class="`sq-status-dot--${ORDER_STATUS_TAG[row.status] ?? 'info'}`">
                <i class="sq-status-dot__circle" :class="{ 'is-pulsing': row.status === 'PENDING' }" />
                {{ ORDER_STATUS[row.status] ?? row.status }}
              </span>
            </template>
          </el-table-column>
          <el-table-column v-if="!compactViewport" label="创建时间" width="150">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="canExport"
                link
                type="primary"
                :loading="exportingId === row.id"
                @click="exportOrder(row)"
              >
                导出
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </PageState>

      <div class="order-page__pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          :page-size="pagination.size"
          :total="pagination.total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="订单详情" size="680px">
      <PageState
        :loading="detailLoading"
        :error="detailError"
        @retry="detail && loadDetail(detail.id)"
      >
        <template v-if="detail">
          <div class="order-page__steps">
            <el-alert v-if="detail.status === 'CANCELLED'" type="error" :closable="false" title="该订单已取消" />
            <el-steps v-else :active="orderStep" finish-status="success" simple>
              <el-step title="待确认" />
              <el-step title="已确认" />
              <el-step title="已发货" />
              <el-step title="已完成" />
            </el-steps>
          </div>

          <el-descriptions :column="2" border class="order-page__detail-meta">
            <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="报价单号">{{ detail.quoteNo }}</el-descriptions-item>
            <el-descriptions-item label="客户">{{ detail.customerName }}</el-descriptions-item>
            <el-descriptions-item label="订单金额">{{ formatMoney(detail.totalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="ORDER_STATUS_TAG[detail.status] ?? 'info'">
                {{ ORDER_STATUS[detail.status] ?? detail.status }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
          </el-descriptions>

          <h3 class="order-page__section-title">订单明细</h3>
          <el-table :data="detail.items" size="small" border>
            <el-table-column prop="productName" label="商品" min-width="160" />
            <el-table-column prop="unit" label="单位" width="70" />
            <el-table-column prop="qty" label="数量" width="70" align="right" />
            <el-table-column label="单价" width="100" align="right">
              <template #default="{ row }">{{ formatMoney(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="小计" width="110" align="right">
              <template #default="{ row }">{{ formatMoney(row.subtotal) }}</template>
            </el-table-column>
          </el-table>

          <h3 class="order-page__section-title">状态时间线</h3>
          <el-timeline class="order-page__timeline">
            <el-timeline-item
              v-for="item in visibleTimeline"
              :key="item.status"
              :type="TIMELINE_TYPE[item.status] ?? 'info'"
              :hollow="!item.time"
              :timestamp="item.time ? formatDateTime(item.time) : '当前待推进'"
              placement="top"
            >
              <span class="order-page__timeline-label">{{ ORDER_STATUS[item.status] ?? item.status }}</span>
            </el-timeline-item>
          </el-timeline>

          <template v-if="executableActions.length > 0">
            <h3 class="order-page__section-title">推进订单</h3>
            <div class="order-page__actions">
              <el-button
                v-for="action in executableActions"
                :key="action.toStatus"
                :type="action.type"
                :plain="action.plain"
                @click="changeStatus(action.toStatus)"
              >
                {{ action.label }}
              </el-button>
            </div>
          </template>
        </template>
      </PageState>
    </el-drawer>
  </div>
</template>

<style scoped>
.order-page__heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: var(--sq-space-lg);
}

.order-page__heading h1 {
  margin: 0 0 4px;
  font-size: 22px;
}

.order-page__heading p {
  margin: 0;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.order-page__filters {
  margin-bottom: var(--sq-space-md);
}

.order-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--sq-space-md);
}

.order-page__steps {
  margin-bottom: 16px;
}

.order-page__detail-meta {
  margin-bottom: var(--sq-space-lg);
}

.order-page__section-title {
  margin: var(--sq-space-lg) 0 var(--sq-space-sm);
  font-size: 15px;
}

.order-page__timeline {
  padding-left: 4px;
}

.order-page__timeline-label {
  font-weight: 600;
}

.order-page__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
</style>
