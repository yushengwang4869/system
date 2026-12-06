<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import { computed, onMounted, reactive, ref } from 'vue'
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
const loading = ref(false)
const error = ref('')
const copyingId = ref<number>()
const exporting = ref('')
const shareVisible = ref(false)
const shareId = ref<number | null>(null)
const pagination = reactive({ page: 1, size: 10, total: 0 })
const canCompare = computed(() => selected.value.length >= 2 && selected.value.length <= 4)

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

onMounted(() => {
  void load()
  void customerApi.page({ page: 1, size: 100 }).then((result) => { customers.value = result.records }).catch(() => undefined)
})
</script>

<template>
  <div class="quotation-list">
    <div class="quotation-list__heading">
      <div><h1>报价列表</h1><p>管理报价方案、版本与客户分享</p></div>
      <div>
        <el-button :disabled="!canCompare" @click="compare">对比所选（{{ selected.length }}）</el-button>
        <el-button v-if="canCreate" type="primary" @click="router.push('/quotations/new')">新建报价</el-button>
      </div>
    </div>

    <el-card shadow="never" class="quotation-list__filters">
      <el-form inline @submit.prevent>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" clearable placeholder="单号 / 方案 / 客户" style="width: 210px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部状态" style="width: 135px">
            <el-option v-for="item in QUOTATION_STATUS_OPTIONS" :key="item.value" v-bind="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="客户">
          <el-select v-model="filters.customerId" clearable filterable placeholder="全部客户" style="width: 190px">
            <el-option v-for="item in customers" :key="item.id" :value="item.id" :label="item.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker v-model="filters.dates" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <PageState :loading="loading" :error="error" :empty="!records.length" empty-text="暂无报价" @retry="load">
        <template #empty-action><el-button @click="reset">清空筛选</el-button></template>
        <el-table :data="records" row-key="id" @selection-change="selected = $event">
          <el-table-column type="selection" width="45" />
          <el-table-column prop="quoteNo" label="报价单号" min-width="165" show-overflow-tooltip />
          <el-table-column prop="title" label="方案名称" min-width="190" show-overflow-tooltip />
          <el-table-column prop="customerName" label="客户" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><el-tag :type="QUOTATION_STATUS_TAG[row.status]">{{ QUOTATION_STATUS[row.status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="含税总价" width="125" align="right">
            <template #default="{ row }">{{ formatMoney(row.finalAmount) }}</template>
          </el-table-column>
          <el-table-column prop="ownerName" label="归属人" width="90" />
          <el-table-column label="更新时间" width="155">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="225" fixed="right">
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
    <ShareDialog v-model="shareVisible" :quotation-id="shareId" />
  </div>
</template>

<style scoped>
.quotation-list__heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20px; }
.quotation-list__heading h1 { font-size: 24px; }
.quotation-list__heading p { margin-top: 6px; color: var(--sq-color-text-secondary); }
.quotation-list__filters { margin-bottom: 16px; }
.quotation-list__filters :deep(.el-form-item) { margin-bottom: 8px; }
.quotation-list__pagination { justify-content: flex-end; margin-top: 18px; }
.el-dropdown { margin-left: 12px; vertical-align: middle; }
</style>
