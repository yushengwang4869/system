<script setup lang="ts">
import { Document, Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type TableInstance } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { customerApi, type CustomerVO } from '@/api/customer'
import { quotationApi, type QuotationListItem } from '@/api/quotation'
import PageState from '@/components/base/PageState.vue'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'
import { downloadBlob, parseFilename } from '@/utils/download'
import { formatMoney } from '@/utils/money'
import { QUOTATION_STATUS, QUOTATION_STATUS_OPTIONS, QUOTATION_STATUS_TAG } from '@/utils/quotation'
import ShareDialog from '../components/ShareDialog.vue'

const router = useRouter()
const permissionStore = usePermissionStore()
const canCreate = computed(() => permissionStore.hasPermission('quotation:create'))
const canDelete = computed(() => permissionStore.hasPermission('quotation:delete'))
const canExport = computed(() => permissionStore.hasPermission('quotation:export'))
const canShare = computed(() => permissionStore.hasPermission('quotation:share'))
const filters = reactive({ status: '', customerId: undefined as number | undefined, keyword: '', dates: [] as string[] })
const records = ref<QuotationListItem[]>([])
const customers = ref<CustomerVO[]>([])
const selected = ref<QuotationListItem[]>([])
const tableRef = ref<TableInstance>()
const loading = ref(false)
const error = ref('')
const copyingId = ref<number>()
const exporting = ref('')
const shareVisible = ref(false)
const shareId = ref<number | null>(null)
const pagination = reactive({ page: 1, size: 10, total: 0 })
const canCompare = computed(() => selected.value.length >= 2 && selected.value.length <= 4)
const compactViewport = ref(typeof window !== 'undefined' && window.innerWidth <= 1440)

function onResize(): void {
  compactViewport.value = window.innerWidth <= 1440
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = await quotationApi.page({
      status: filters.status || undefined,
      customerId: filters.customerId,
      keyword: filters.keyword || undefined,
      start: filters.dates[0],
      end: filters.dates[1],
      page: pagination.page,
      size: pagination.size
    })
    records.value = result.records
    pagination.total = result.total
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '报价列表加载失败'
  } finally {
    loading.value = false
  }
}

function search(): void {
  pagination.page = 1
  void load()
}

function reset(): void {
  Object.assign(filters, { status: '', customerId: undefined, keyword: '', dates: [] })
  search()
}

async function copy(row: QuotationListItem): Promise<void> {
  copyingId.value = row.id
  try {
    const detail = await quotationApi.copy(row.id)
    ElMessage.success(`已生成新草稿 ${detail.quoteNo}`)
    await router.push(`/quotations/${detail.id}`)
  } catch {
    // 全局拦截器已提示
  } finally {
    copyingId.value = undefined
  }
}

async function remove(row: QuotationListItem): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除草稿 ${row.quoteNo}？`, '删除报价', { type: 'warning' })
  } catch {
    return
  }
  try {
    await quotationApi.remove(row.id)
    ElMessage.success('草稿已删除')
    if (records.value.length === 1 && pagination.page > 1) pagination.page -= 1
    await load()
  } catch {
    // 全局拦截器已提示
  }
}

async function exportFile(row: QuotationListItem, format: 'excel' | 'pdf'): Promise<void> {
  exporting.value = `${row.id}-${format}`
  try {
    const response = await quotationApi.exportFile(row.id, format)
    const fallback = `${row.customerName}-${row.quoteNo}.${format === 'excel' ? 'xlsx' : 'pdf'}`
    downloadBlob(response.data, parseFilename(response.headers['content-disposition']) ?? fallback)
  } catch {
    // 全局拦截器已提示
  } finally {
    exporting.value = ''
  }
}

function command(row: QuotationListItem, action: string): void {
  if (action === 'excel' || action === 'pdf') void exportFile(row, action)
  if (action === 'share') {
    shareId.value = row.id
    shareVisible.value = true
  }
  if (action === 'delete') void remove(row)
}

function compare(): void {
  if (!canCompare.value) return
  void router.push({ path: '/quotations/compare', query: { ids: selected.value.map((item) => item.id).join(',') } })
}

function clearSelection(): void {
  tableRef.value?.clearSelection()
}

onMounted(() => {
  window.addEventListener('resize', onResize)
  void load()
  void customerApi.page({ page: 1, size: 100 }).then((result) => { customers.value = result.records }).catch(() => undefined)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
})
</script>

<template>
  <div class="quotation-list">
    <div class="quotation-list__heading">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Document /></el-icon></span>
          报价列表
        </h1>
        <p>管理报价方案、版本与客户分享；勾选 2–4 份即可横向对比</p>
      </div>
      <div>
        <el-button v-if="canCreate" type="primary" @click="router.push('/quotations/new')">
          <el-icon><Plus /></el-icon>
          新建报价
        </el-button>
      </div>
    </div>

    <el-card shadow="never" class="quotation-list__filters">
      <el-form inline @submit.prevent>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" clearable placeholder="单号 / 方案 / 客户" style="width: 200px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部状态" style="width: 130px">
            <el-option v-for="item in QUOTATION_STATUS_OPTIONS" :key="item.value" v-bind="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="客户">
          <el-select v-model="filters.customerId" clearable filterable placeholder="全部客户" style="width: 180px">
            <el-option v-for="item in customers" :key="item.id" :value="item.id" :label="item.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker v-model="filters.dates" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 240px" />
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <PageState :loading="loading" :error="error" :empty="!records.length" empty-text="暂无报价" @retry="load">
        <template #empty-action>
          <el-button v-if="canCreate" type="primary" @click="router.push('/quotations/new')">新建报价</el-button>
          <el-button @click="reset">清空筛选</el-button>
        </template>
        <el-table ref="tableRef" :data="records" size="small" row-key="id" @selection-change="selected = $event">
          <el-table-column type="selection" width="42" />
          <el-table-column prop="quoteNo" label="报价单号" min-width="145" show-overflow-tooltip />
          <el-table-column prop="title" label="方案名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="customerName" label="客户" min-width="135" show-overflow-tooltip />
          <el-table-column label="状态" width="96">
            <template #default="{ row }">
              <span class="sq-status-dot" :class="`sq-status-dot--${QUOTATION_STATUS_TAG[row.status] ?? 'info'}`">
                <i class="sq-status-dot__circle" :class="{ 'is-pulsing': row.status === 'PENDING' }" />
                {{ QUOTATION_STATUS[row.status] ?? row.status }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="含税总价" width="120" align="right">
            <template #default="{ row }">
              <strong class="quotation-list__amount">{{ formatMoney(row.finalAmount) }}</strong>
            </template>
          </el-table-column>
          <el-table-column v-if="!compactViewport" prop="ownerName" label="归属人" width="84" show-overflow-tooltip />
          <el-table-column v-if="!compactViewport" label="更新时间" width="146">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="188" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="router.push(`/quotations/${row.id}`)">查看/编辑</el-button>
              <el-button v-if="canCreate" link type="primary" :loading="copyingId === row.id" @click="copy(row)">复制</el-button>
              <el-dropdown @command="command(row, $event)">
                <el-button link type="primary">更多</el-button>
                <template #dropdown><el-dropdown-menu>
                  <el-dropdown-item v-if="canExport" command="excel">导出 Excel</el-dropdown-item>
                  <el-dropdown-item v-if="canExport" command="pdf">导出 PDF</el-dropdown-item>
                  <el-dropdown-item v-if="canShare && ['DRAFT','APPROVED'].includes(row.status)" command="share">分享</el-dropdown-item>
                  <el-dropdown-item v-if="canDelete && row.status === 'DRAFT'" command="delete" divided>删除草稿</el-dropdown-item>
                </el-dropdown-menu></template>
              </el-dropdown>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size" class="quotation-list__pagination" :total="pagination.total" :page-sizes="[10,20,50]" layout="total, sizes, prev, pager, next, jumper" @change="load" />
      </PageState>
    </el-card>

    <transition name="fade-slide">
      <div v-if="selected.length > 0" class="compare-float">
        <span class="compare-float__info">
          已选择 <strong>{{ selected.length }}</strong> 份方案
          <small v-if="!canCompare">（请选择 2–4 份进行对比）</small>
        </span>
        <div class="compare-float__actions">
          <el-button size="small" @click="clearSelection">清空</el-button>
          <el-button type="primary" size="small" :disabled="!canCompare" @click="compare">
            开始方案对比
          </el-button>
        </div>
      </div>
    </transition>

    <ShareDialog v-model="shareVisible" :quotation-id="shareId" />
  </div>
</template>

<style scoped>
.quotation-list__heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 18px; }
.quotation-list__heading h1 { font-size: 22px; }
.quotation-list__heading p { margin-top: 6px; color: var(--sq-color-text-secondary); font-size: 13px; }
.quotation-list__filters { margin-bottom: 16px; }
.quotation-list__filters :deep(.el-form-item) { margin-bottom: 8px; }
.quotation-list__amount { font-variant-numeric: tabular-nums; color: #0f172a; }
.quotation-list__pagination { justify-content: flex-end; margin-top: 18px; }
.el-dropdown { margin-left: 10px; vertical-align: middle; }

.compare-float {
  position: fixed;
  left: 50%;
  bottom: 24px;
  z-index: 50;
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 10px 18px;
  color: #ffffff;
  background: rgba(15, 23, 42, 0.92);
  border: 1px solid rgba(56, 189, 248, 0.38);
  border-radius: 999px;
  box-shadow: 0 14px 32px rgba(15, 23, 42, 0.28);
  transform: translateX(-50%);
}

.compare-float__info {
  font-size: 13px;
}

.compare-float__info strong {
  color: #38bdf8;
}

.compare-float__info small {
  color: #94a3b8;
}

.compare-float__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
