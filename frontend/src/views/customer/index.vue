<script setup lang="ts">
import { User } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'

import {
  customerApi,
  type Customer360VO,
  type CustomerQuery,
  type CustomerSaveReq,
  type CustomerVO,
  type FollowUpSaveReq,
  type OpportunitySaveReq,
  type OpportunityVO
} from '@/api/customer'
import { ApiError } from '@/api/request'
import PageState from '@/components/base/PageState.vue'
import { usePermissionStore } from '@/stores/permission'
import { formatDate, formatDateTime } from '@/utils/date'
import { formatMoney } from '@/utils/money'

const LEVEL_OPTIONS = [
  { value: 'A', label: 'A 重点' },
  { value: 'B', label: 'B 普通' },
  { value: 'C', label: 'C 潜在' }
]
const LEVEL_TAG: Record<string, 'danger' | 'warning' | 'info'> = {
  A: 'danger',
  B: 'warning',
  C: 'info'
}
const LEVEL_COLOR: Record<string, string> = {
  A: '#ef4444',
  B: '#f59e0b',
  C: '#64748b'
}
const LEVEL_LABEL: Record<string, string> = { A: '重点', B: '普通', C: '潜在' }

const FOLLOW_TYPES = [
  { value: 'PHONE', label: '电话' },
  { value: 'VISIT', label: '拜访' },
  { value: 'WECHAT', label: '微信' },
  { value: 'EMAIL', label: '邮件' },
  { value: 'OTHER', label: '其他' }
]
const FOLLOW_TYPE_LABEL = Object.fromEntries(FOLLOW_TYPES.map((item) => [item.value, item.label]))

const STAGES = [
  { value: 'INITIAL', label: '初步接触' },
  { value: 'NEED_CONFIRMED', label: '需求确认' },
  { value: 'QUOTING', label: '报价中' },
  { value: 'WON', label: '赢单' },
  { value: 'LOST', label: '输单' }
]
const STAGE_LABEL = Object.fromEntries(STAGES.map((item) => [item.value, item.label]))
const FINAL_STAGES = ['WON', 'LOST']

const QUOTATION_STATUS: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待审批',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  TIMEOUT: '超时',
  CONVERTED: '已转单',
  EXPIRED: '已过期'
}
const ORDER_STATUS: Record<string, string> = {
  PENDING: '待确认',
  CONFIRMED: '已确认',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
}

const permissionStore = usePermissionStore()
const canCreate = computed(() => permissionStore.hasPermission('customer:create'))
const canUpdate = computed(() => permissionStore.hasPermission('customer:update'))
const canDelete = computed(() => permissionStore.hasPermission('customer:delete'))
const canFollow = computed(() => permissionStore.hasPermission('customer:follow'))
const canOpportunity = computed(() => permissionStore.hasPermission('customer:opportunity'))

const viewportWidth = ref(window.innerWidth)
const compactViewport = computed(() => viewportWidth.value <= 1380)
const dialogWidth = computed(() => (viewportWidth.value < 640 ? '92%' : '560px'))
const drawerSize = computed(() => (viewportWidth.value < 768 ? '100%' : '760px'))

const filters = reactive<{ keyword: string; level: string }>({ keyword: '', level: '' })
const records = ref<CustomerVO[]>([])
const loading = ref(false)
const loadError = ref('')
const pagination = reactive({ page: 1, size: 10, total: 0 })

async function loadCustomers(): Promise<void> {
  loading.value = true
  loadError.value = ''
  const query: CustomerQuery = {
    keyword: filters.keyword || undefined,
    level: filters.level || undefined,
    page: pagination.page,
    size: pagination.size
  }
  try {
    const result = await customerApi.page(query)
    records.value = result.records
    pagination.total = result.total
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '客户列表加载失败'
  } finally {
    loading.value = false
  }
}

function handleSearch(): void {
  pagination.page = 1
  void loadCustomers()
}

function resetSearch(): void {
  filters.keyword = ''
  filters.level = ''
  handleSearch()
}

function handlePageChange(page: number): void {
  pagination.page = page
  void loadCustomers()
}

function handleSizeChange(size: number): void {
  pagination.size = size
  pagination.page = 1
  void loadCustomers()
}

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const submitting = ref(false)
const duplicateMessage = ref('')
const form = reactive<CustomerSaveReq>({
  name: '',
  contactName: '',
  phone: '',
  region: '',
  level: 'B',
  tags: '',
  remark: ''
})
const formRules: FormRules = {
  name: [
    { required: true, message: '请输入单位名称', trigger: 'blur' },
    { max: 128, message: '单位名称不能超过 128 字', trigger: 'blur' }
  ],
  contactName: [
    { required: true, message: '请输入联系人', trigger: 'blur' },
    { max: 64, message: '联系人不能超过 64 字', trigger: 'blur' }
  ],
  phone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { max: 20, message: '联系电话不能超过 20 字', trigger: 'blur' }
  ]
}

function resetForm(): void {
  Object.assign(form, {
    name: '',
    contactName: '',
    phone: '',
    region: '',
    level: 'B',
    tags: '',
    remark: ''
  })
  duplicateMessage.value = ''
  formRef.value?.clearValidate()
}

function openCreate(): void {
  formMode.value = 'create'
  editingId.value = null
  resetForm()
  formVisible.value = true
}

function openEdit(row: CustomerVO): void {
  formMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    name: row.name,
    contactName: row.contactName,
    phone: row.phone,
    region: row.region ?? '',
    level: row.level,
    tags: row.tags ?? '',
    remark: ''
  })
  duplicateMessage.value = ''
  formRef.value?.clearValidate()
  formVisible.value = true
}

async function submitCustomer(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  duplicateMessage.value = ''
  try {
    if (formMode.value === 'create') {
      await customerApi.create({ ...form })
      ElMessage.success('客户创建成功')
    } else if (editingId.value) {
      await customerApi.update(editingId.value, { ...form })
      ElMessage.success('客户已更新')
    }
    formVisible.value = false
    await loadCustomers()
  } catch (error) {
    const code = error instanceof ApiError
      ? error.code
      : (error as { response?: { data?: { code?: number } } })?.response?.data?.code
    if (code === 40901) {
      duplicateMessage.value = '该单位与电话已存在，请勿重复创建'
    }
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: CustomerVO): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除客户「${row.name}」？删除后历史报价与订单仍会保留。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await customerApi.remove(row.id)
    ElMessage.success('客户已删除')
    if (pagination.page > 1 && records.value.length === 1) {
      pagination.page -= 1
    }
    await loadCustomers()
  } catch {
    // 全局请求层已提示错误
  }
}

const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerError = ref('')
const detail = ref<Customer360VO | null>(null)
const activeTab = ref('follow')

const followDaysAgo = computed(() => {
  const last = detail.value?.customer.lastFollowAt
  if (!last) return '未跟进'
  const days = Math.max(0, dayjs().diff(dayjs(last), 'day'))
  return `${days} 天`
})

const opportunityColumns = computed(() => {
  const list = detail.value?.opportunities ?? []
  return STAGES.map((stage) => ({
    ...stage,
    items: list.filter((item) => item.stage === stage.value)
  }))
})

async function loadDetail(customerId: number): Promise<void> {
  drawerLoading.value = true
  drawerError.value = ''
  try {
    detail.value = await customerApi.view360(customerId)
  } catch (error) {
    drawerError.value = error instanceof Error ? error.message : '客户 360 视图加载失败'
  } finally {
    drawerLoading.value = false
  }
}

function openDetail(row: CustomerVO): void {
  drawerVisible.value = true
  activeTab.value = 'follow'
  detail.value = null
  void loadDetail(row.id)
}

const followVisible = ref(false)
const followSubmitting = ref(false)
const followForm = reactive<FollowUpSaveReq>({ type: 'PHONE', content: '', nextTime: '' })

function openFollow(): void {
  Object.assign(followForm, { type: 'PHONE', content: '', nextTime: '' })
  followVisible.value = true
}

async function submitFollowUp(): Promise<void> {
  const customerId = detail.value?.customer.id
  if (!customerId) {
    return
  }
  if (!followForm.content.trim()) {
    ElMessage.warning('请输入跟进内容')
    return
  }
  followSubmitting.value = true
  try {
    await customerApi.createFollowUp(customerId, {
      type: followForm.type,
      content: followForm.content.trim(),
      nextTime: followForm.nextTime || undefined
    })
    ElMessage.success('跟进已记录')
    followVisible.value = false
    await loadDetail(customerId)
    await loadCustomers()
  } catch {
    // 全局请求层已提示错误
  } finally {
    followSubmitting.value = false
  }
}

const opportunityVisible = ref(false)
const opportunitySubmitting = ref(false)
const opportunityForm = reactive<Omit<OpportunitySaveReq, 'customerId'>>({
  name: '',
  stage: 'INITIAL',
  estimatedAmount: undefined,
  expectedDate: '',
  remark: ''
})

function openOpportunity(): void {
  Object.assign(opportunityForm, {
    name: '',
    stage: 'INITIAL',
    estimatedAmount: undefined,
    expectedDate: '',
    remark: ''
  })
  opportunityVisible.value = true
}

async function submitOpportunity(): Promise<void> {
  const customerId = detail.value?.customer.id
  if (!customerId) {
    return
  }
  if (!opportunityForm.name.trim()) {
    ElMessage.warning('请输入商机名称')
    return
  }
  opportunitySubmitting.value = true
  try {
    await customerApi.createOpportunity({
      ...opportunityForm,
      customerId,
      name: opportunityForm.name.trim(),
      expectedDate: opportunityForm.expectedDate || undefined
    })
    ElMessage.success('商机已创建')
    opportunityVisible.value = false
    await loadDetail(customerId)
  } catch {
    // 全局请求层已提示错误
  } finally {
    opportunitySubmitting.value = false
  }
}

async function handleStageChange(row: OpportunityVO, stage: string): Promise<void> {
  try {
    await customerApi.updateOpportunityStage(row.id, stage)
    ElMessage.success(`商机阶段已更新为「${STAGE_LABEL[stage] ?? stage}」`)
  } catch {
    // 全局请求层已提示错误
  } finally {
    const customerId = detail.value?.customer.id
    if (customerId) {
      await loadDetail(customerId)
    }
  }
}

function isFinalStage(stage: string): boolean {
  return FINAL_STAGES.includes(stage)
}

function handleResize(): void {
  viewportWidth.value = window.innerWidth
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  void loadCustomers()
})

onBeforeUnmount(() => window.removeEventListener('resize', handleResize))
</script>

<template>
  <div class="customer-page">
    <div class="customer-page__heading">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><User /></el-icon></span>
          客户与商机
        </h1>
        <p>客户分层档案、跟进时间线与五阶段商机看板</p>
      </div>
    </div>

    <el-card shadow="never" class="customer-page__filters">
      <el-form inline :model="filters" @submit.prevent>
        <el-form-item label="关键字">
          <el-input
            v-model="filters.keyword"
            placeholder="单位名称 / 联系人 / 电话"
            clearable
            style="width: 210px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="客户等级">
          <el-select v-model="filters.level" placeholder="全部等级" clearable style="width: 130px">
            <el-option v-for="item in LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="resetSearch">重置</el-button>
          <el-button v-if="canCreate" type="success" @click="openCreate">新增客户</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="customer-page__table-card">
      <PageState
        :loading="loading"
        :error="loadError"
        :empty="!records.length"
        empty-text="暂无客户，点击上方新增客户"
        @retry="loadCustomers"
      >
        <template #empty-action>
          <el-button v-if="canCreate" type="primary" @click="openCreate">新增客户</el-button>
        </template>

        <el-table :data="records" size="small" row-key="id" class="customer-page__table">
          <el-table-column label="单位名称" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="customer-cell">
                <span class="customer-cell__bar" :style="{ background: LEVEL_COLOR[row.level] || '#94a3b8' }" />
                <span class="customer-cell__avatar">{{ (row.name || '客').slice(0, 1) }}</span>
                <span class="customer-cell__name">{{ row.name }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="contactName" label="联系人" width="88" show-overflow-tooltip />
          <el-table-column prop="phone" label="联系电话" width="122" />
          <el-table-column prop="region" label="地区" width="94" show-overflow-tooltip>
            <template #default="{ row }">{{ row.region || '-' }}</template>
          </el-table-column>
          <el-table-column label="等级" width="76">
            <template #default="{ row }">
              <el-tag :type="LEVEL_TAG[row.level] || 'info'" size="small">
                {{ LEVEL_LABEL[row.level] || row.level }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="ownerName" label="负责人" width="84" show-overflow-tooltip>
            <template #default="{ row }">{{ row.ownerName || '-' }}</template>
          </el-table-column>
          <el-table-column v-if="!compactViewport" label="最近跟进" width="148">
            <template #default="{ row }">{{ formatDateTime(row.lastFollowAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="152" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">360</el-button>
              <el-button v-if="canUpdate" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="canDelete" link type="danger" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="customer-page__pagination">
          <el-pagination
            :current-page="pagination.page"
            :page-size="pagination.size"
            :total="pagination.total"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            background
            small
            @current-change="handlePageChange"
            @size-change="handleSizeChange"
          />
        </div>
      </PageState>
    </el-card>

    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增客户' : '编辑客户'"
      :width="dialogWidth"
      destroy-on-close
      @closed="duplicateMessage = ''"
    >
      <el-alert
        v-if="duplicateMessage"
        :title="duplicateMessage"
        type="warning"
        show-icon
        :closable="false"
        class="customer-page__duplicate"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="92px">
        <el-form-item label="单位名称" prop="name">
          <el-input v-model="form.name" maxlength="128" show-word-limit placeholder="请输入客户单位名称" />
        </el-form-item>
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" maxlength="64" placeholder="请输入联系人" />
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model="form.phone" maxlength="20" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="地区">
          <el-input v-model="form.region" maxlength="64" placeholder="如：华东 / 上海市" />
        </el-form-item>
        <el-form-item label="客户等级">
          <el-select v-model="form.level" style="width: 100%">
            <el-option v-for="item in LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" maxlength="255" placeholder="多个标签用逗号分隔" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="512" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCustomer">
          {{ formMode === 'create' ? '创建' : '保存' }}
        </el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawerVisible" :size="drawerSize" title="客户 360 视图" destroy-on-close>
      <PageState
        :loading="drawerLoading"
        :error="drawerError"
        :skeleton-rows="6"
        @retry="detail && loadDetail(detail.customer.id)"
      >
        <template v-if="detail">
          <section class="customer-profile">
            <div class="customer-profile__top">
              <span class="customer-profile__avatar">{{ (detail.customer.name || '客').slice(0, 1) }}</span>
              <div class="customer-profile__info">
                <div class="customer-profile__name-row">
                  <h3>{{ detail.customer.name }}</h3>
                  <el-tag :type="LEVEL_TAG[detail.customer.level] || 'info'" size="small">
                    {{ detail.customer.level }}级 · {{ LEVEL_LABEL[detail.customer.level] || detail.customer.level }}
                  </el-tag>
                </div>
                <p>
                  联系人：{{ detail.customer.contactName }}（{{ detail.customer.phone }}） ·
                  地区：{{ detail.customer.region || '-' }} ·
                  负责人：{{ detail.customer.ownerName || '-' }}
                </p>
              </div>
            </div>
            <div class="customer-profile__kpis">
              <div>
                <span>成交额</span>
                <strong>{{ formatMoney(detail.dealAmount ?? 0) }}</strong>
              </div>
              <div>
                <span>报价数</span>
                <strong>{{ detail.quotations.length }} 份</strong>
              </div>
              <div>
                <span>订单数</span>
                <strong>{{ detail.orders.length }} 单</strong>
              </div>
              <div>
                <span>距上次跟进</span>
                <strong>{{ followDaysAgo }}</strong>
              </div>
            </div>
          </section>

          <el-tabs v-model="activeTab">
            <el-tab-pane :label="`跟进 (${detail.followUps.length})`" name="follow">
              <div class="customer-page__tab-actions">
                <el-button v-if="canFollow" type="primary" size="small" @click="openFollow">新增跟进</el-button>
              </div>
              <el-empty v-if="!detail.followUps.length" description="暂无跟进记录" />
              <div v-else class="follow-timeline">
                <div v-for="item in detail.followUps" :key="item.id" class="follow-timeline__item">
                  <span class="follow-timeline__dot" />
                  <div class="follow-timeline__card">
                    <div class="customer-page__follow-head">
                      <el-tag size="small">{{ FOLLOW_TYPE_LABEL[item.type] || item.type }}</el-tag>
                      <strong>{{ item.userName || '系统' }}</strong>
                      <span>{{ formatDateTime(item.createdAt) }}</span>
                    </div>
                    <p class="customer-page__follow-content">{{ item.content }}</p>
                    <p v-if="item.nextTime" class="customer-page__follow-next">
                      下次跟进计划：{{ formatDateTime(item.nextTime) }}
                    </p>
                  </div>
                </div>
              </div>
            </el-tab-pane>

            <el-tab-pane :label="`商机看板 (${detail.opportunities.length})`" name="opportunity">
              <div class="customer-page__tab-actions">
                <el-button v-if="canOpportunity" type="primary" size="small" @click="openOpportunity">
                  新增商机
                </el-button>
              </div>
              <el-empty v-if="!detail.opportunities.length" description="暂无商机" />
              <div v-else class="kanban">
                <div v-for="col in opportunityColumns" :key="col.value" class="kanban__col">
                  <div class="kanban__col-head">
                    <span>{{ col.label }}</span>
                    <b>{{ col.items.length }}</b>
                  </div>
                  <div class="kanban__col-body">
                    <div v-if="!col.items.length" class="kanban__empty">暂无</div>
                    <div v-for="card in col.items" :key="card.id" class="kanban__card">
                      <strong class="kanban__title">{{ card.name }}</strong>
                      <div class="kanban__meta">
                        <span>{{ formatMoney(card.estimatedAmount ?? 0) }}</span>
                        <small>{{ formatDate(card.expectedDate) }}</small>
                      </div>
                      <el-select
                        v-if="canOpportunity && !isFinalStage(card.stage)"
                        v-model="card.stage"
                        size="small"
                        class="kanban__select"
                        @change="(value) => handleStageChange(card, String(value))"
                      >
                        <el-option v-for="item in STAGES" :key="item.value" :label="item.label" :value="item.value" />
                      </el-select>
                    </div>
                  </div>
                </div>
              </div>
            </el-tab-pane>

            <el-tab-pane :label="`报价 (${detail.quotations.length})`" name="quotation">
              <el-empty v-if="!detail.quotations.length" description="暂无报价" />
              <div v-else class="customer-page__sub-table">
                <el-table :data="detail.quotations" size="small" row-key="id">
                  <el-table-column prop="quoteNo" label="报价单号" min-width="150" show-overflow-tooltip />
                  <el-table-column prop="title" label="标题" min-width="120" show-overflow-tooltip />
                  <el-table-column label="状态" width="100">
                    <template #default="{ row }">{{ QUOTATION_STATUS[row.status] || row.status }}</template>
                  </el-table-column>
                  <el-table-column label="金额" width="110">
                    <template #default="{ row }">{{ formatMoney(row.finalAmount ?? 0) }}</template>
                  </el-table-column>
                  <el-table-column label="更新于" width="160">
                    <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
                  </el-table-column>
                </el-table>
              </div>
            </el-tab-pane>

            <el-tab-pane :label="`订单 (${detail.orders.length})`" name="order">
              <el-empty v-if="!detail.orders.length" description="暂无订单" />
              <div v-else class="customer-page__sub-table">
                <el-table :data="detail.orders" size="small" row-key="id">
                  <el-table-column prop="orderNo" label="订单号" min-width="150" show-overflow-tooltip />
                  <el-table-column label="金额" width="110">
                    <template #default="{ row }">{{ formatMoney(row.totalAmount ?? 0) }}</template>
                  </el-table-column>
                  <el-table-column label="状态" width="100">
                    <template #default="{ row }">{{ ORDER_STATUS[row.status] || row.status }}</template>
                  </el-table-column>
                  <el-table-column label="创建时间" width="160">
                    <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
                  </el-table-column>
                </el-table>
              </div>
            </el-tab-pane>
          </el-tabs>
        </template>
      </PageState>
    </el-drawer>

    <el-dialog v-model="followVisible" title="新增跟进" :width="dialogWidth" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="跟进方式">
          <el-select v-model="followForm.type" style="width: 100%">
            <el-option v-for="item in FOLLOW_TYPES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="跟进内容" required>
          <el-input
            v-model="followForm.content"
            type="textarea"
            :rows="3"
            maxlength="1024"
            show-word-limit
            placeholder="记录本次沟通内容"
          />
        </el-form-item>
        <el-form-item label="下次跟进">
          <el-date-picker
            v-model="followForm.nextTime"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="可不填"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="followVisible = false">取消</el-button>
        <el-button type="primary" :loading="followSubmitting" @click="submitFollowUp">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="opportunityVisible" title="新增商机" :width="dialogWidth" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="商机名称" required>
          <el-input v-model="opportunityForm.name" maxlength="128" placeholder="请输入商机名称" />
        </el-form-item>
        <el-form-item label="阶段">
          <el-select v-model="opportunityForm.stage" style="width: 100%">
            <el-option v-for="item in STAGES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="预计金额">
          <el-input-number
            v-model="opportunityForm.estimatedAmount"
            :min="0"
            :precision="2"
            :controls="false"
            style="width: 100%"
            placeholder="可不填"
          />
        </el-form-item>
        <el-form-item label="预计成交">
          <el-date-picker
            v-model="opportunityForm.expectedDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="可不填"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="opportunityForm.remark" type="textarea" :rows="2" maxlength="512" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="opportunityVisible = false">取消</el-button>
        <el-button type="primary" :loading="opportunitySubmitting" @click="submitOpportunity">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.customer-page {
  display: flex;
  width: 100%;
  max-width: 100%;
  flex-direction: column;
  gap: var(--sq-space-md);
}

.customer-page__heading h1 {
  font-size: 22px;
}

.customer-page__heading p {
  margin-top: 6px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.customer-page__filters :deep(.el-form--inline .el-form-item) {
  margin-right: 12px;
  margin-bottom: 10px;
}

.customer-page__duplicate {
  margin-bottom: var(--sq-space-md);
}

.customer-cell {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  padding-left: 8px;
}

.customer-cell__bar {
  position: absolute;
  top: 2px;
  bottom: 2px;
  left: 0;
  width: 3px;
  border-radius: 3px;
}

.customer-cell__avatar {
  display: inline-flex;
  width: 24px;
  height: 24px;
  flex: none;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--sq-color-primary-soft);
  color: var(--sq-color-primary);
  font-size: 12px;
  font-weight: 700;
}

.customer-cell__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 500;
}

.customer-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--sq-space-md);
  overflow-x: auto;
}

.customer-profile {
  margin-bottom: 18px;
  padding: 20px;
  color: #ffffff;
  background: linear-gradient(135deg, #0f172a 0%, #1e3a8a 60%, #0284c7 100%);
  border-radius: var(--sq-radius-md);
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.16);
}

.customer-profile__top {
  display: flex;
  align-items: center;
  gap: 14px;
}

.customer-profile__avatar {
  display: inline-flex;
  width: 48px;
  height: 48px;
  flex: none;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(186, 230, 253, 0.4);
  font-size: 20px;
  font-weight: 700;
}

.customer-profile__info {
  min-width: 0;
}

.customer-profile__name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.customer-profile__name-row h3 {
  font-size: 18px;
}

.customer-profile__info p {
  margin-top: 6px;
  font-size: 12px;
  color: rgba(226, 232, 240, 0.88);
}

.customer-profile__kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid rgba(148, 163, 184, 0.25);
}

.customer-profile__kpis div {
  padding: 8px 10px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.35);
}

.customer-profile__kpis span {
  display: block;
  font-size: 11px;
  color: #bae6fd;
}

.customer-profile__kpis strong {
  display: block;
  margin-top: 4px;
  font-size: 15px;
  font-variant-numeric: tabular-nums;
}

.customer-page__tab-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: var(--sq-space-sm);
}

.follow-timeline {
  position: relative;
  padding-left: 18px;
}

.follow-timeline::before {
  content: '';
  position: absolute;
  top: 8px;
  bottom: 8px;
  left: 6px;
  width: 2px;
  background: #dbe4f0;
}

.follow-timeline__item {
  position: relative;
  margin-bottom: 12px;
}

.follow-timeline__dot {
  position: absolute;
  top: 14px;
  left: -16px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--sq-color-primary);
  border: 2px solid #ffffff;
  box-shadow: 0 0 0 2px #bfdbfe;
}

.follow-timeline__card {
  padding: 10px 12px;
  background: var(--sq-color-surface);
  border: 1px solid #e6ecf5;
  border-radius: 8px;
}

.customer-page__follow-head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sq-space-sm);
  align-items: center;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}

.customer-page__follow-content {
  margin-top: 6px;
  font-size: 13px;
  white-space: pre-wrap;
  word-break: break-word;
}

.customer-page__follow-next {
  display: inline-block;
  margin-top: 6px;
  padding: 2px 8px;
  border-radius: 6px;
  background: #fff7ed;
  font-size: 12px;
  color: #c2410c;
  font-weight: 500;
}

.kanban {
  display: grid;
  grid-template-columns: repeat(5, minmax(126px, 1fr));
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 4px;
}

.kanban__col {
  display: flex;
  flex-direction: column;
  min-height: 220px;
  padding: 8px;
  background: var(--sq-color-bg-soft);
  border: 1px solid #e6ecf5;
  border-radius: 8px;
}

.kanban__col-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  padding-bottom: 6px;
  border-bottom: 1px solid #e2e8f0;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.kanban__col-head b {
  padding: 1px 6px;
  border-radius: 999px;
  background: #e2e8f0;
  font-size: 11px;
}

.kanban__col-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.kanban__empty {
  padding: 20px 0;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
}

.kanban__card {
  padding: 8px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.04);
}

.kanban__title {
  display: block;
  font-size: 12px;
  color: #0f172a;
  line-height: 1.4;
}

.kanban__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 11px;
  color: var(--sq-color-primary);
  font-weight: 600;
}

.kanban__meta small {
  color: var(--sq-color-text-secondary);
  font-weight: 400;
}

.kanban__select {
  margin-top: 6px;
  width: 100%;
}

.customer-page__sub-table {
  width: 100%;
  max-width: 100%;
  overflow-x: auto;
}
</style>
