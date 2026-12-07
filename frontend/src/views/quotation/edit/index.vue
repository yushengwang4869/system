<script setup lang="ts">
import { ArrowLeft, Document } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'

import { customerApi, type CustomerVO } from '@/api/customer'
import { quotationApi, type QuotationDetail, type QuotationSaveReq } from '@/api/quotation'
import PageState from '@/components/base/PageState.vue'
import RollingNumber from '@/components/base/RollingNumber.vue'
import { usePermissionStore } from '@/stores/permission'
import { consumeAiPlan } from '@/utils/aiPrefill'
import { formatDateTime } from '@/utils/date'
import { downloadBlob, parseFilename } from '@/utils/download'
import { formatMoney } from '@/utils/money'
import {
  calculateTotals,
  isQuotationEditable,
  QUOTATION_STATUS,
  type EditableQuotationItem
} from '@/utils/quotation'
import QuotationItemsEditor from '../components/QuotationItemsEditor.vue'
import ShareDialog from '../components/ShareDialog.vue'
import VersionDrawer from '../components/VersionDrawer.vue'

const route = useRoute()
const router = useRouter()
const permissionStore = usePermissionStore()
const formRef = ref<FormInstance>()
const form = reactive({
  title: '', customerId: undefined as number | undefined, discountRate: 1, taxRate: 0,
  validUntil: '', items: [] as EditableQuotationItem[]
})
const rules: FormRules = {
  title: [{ required: true, message: '请输入方案名称', trigger: 'blur' }, { max: 64, message: '最多 64 字', trigger: 'blur' }],
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }]
}
const detail = ref<QuotationDetail | null>(null)
const customers = ref<CustomerVO[]>([])
const loading = ref(false)
const saving = ref(false)
const exporting = ref('')
const error = ref('')
const dirty = ref(false)
const ready = ref(false)
const shareVisible = ref(false)
const versionVisible = ref(false)
const isNew = computed(() => route.name === 'QuotationCreate')
const quotationId = computed(() => isNew.value ? null : Number(route.params.id))
const status = computed(() => detail.value?.status ?? 'DRAFT')
const canEdit = computed(() => isNew.value
  ? permissionStore.hasPermission('quotation:create')
  : permissionStore.hasPermission('quotation:update') && isQuotationEditable(status.value))
const totals = computed(() => calculateTotals(form.items, form.discountRate, form.taxRate))
const taxAmount = computed(() => Math.max(0, totals.value.finalAmount - totals.value.totalAmount))

const activeStep = computed(() => {
  switch (status.value) {
    case 'DRAFT':
    case 'REJECTED':
      return 0
    case 'PENDING':
    case 'TIMEOUT':
      return 1
    case 'APPROVED':
      return 2
    case 'CONVERTED':
      return 3
    default:
      return 0
  }
})

async function applyDetail(value: QuotationDetail): Promise<void> {
  ready.value = false
  detail.value = value
  Object.assign(form, {
    title: value.title, customerId: value.customerId, discountRate: value.discountRate,
    taxRate: value.taxRate, validUntil: value.validUntil ?? '',
    items: value.items.map((item) => ({ ...item, key: `${item.id}-${item.productId}` }))
  })
  await nextTick()
  dirty.value = false
  ready.value = true
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  ready.value = false
  try {
    if (quotationId.value) {
      await applyDetail(await quotationApi.detail(quotationId.value))
    } else {
      detail.value = null
      const aiItems = await consumeAiPlan()
      Object.assign(form, { title: '', customerId: undefined, discountRate: 1, taxRate: 0, validUntil: '', items: aiItems })
      await nextTick()
      dirty.value = false
      ready.value = true
    }
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '报价详情加载失败'
  } finally {
    loading.value = false
  }
}

function payload(): QuotationSaveReq {
  return {
    title: form.title.trim(), customerId: form.customerId as number,
    discountRate: form.discountRate, taxRate: form.taxRate,
    validUntil: form.validUntil || undefined,
    items: form.items.map((item) => ({
      productId: item.productId, qty: item.qty, discountRate: item.discountRate
    }))
  }
}

async function save(): Promise<void> {
  if (saving.value) return
  try { await formRef.value?.validate() } catch { return }
  if (!form.items.length || form.items.some((item) => !item.productId || item.qty < 1)) {
    ElMessage.warning('请至少添加一条明细，并完善商品与数量')
    return
  }
  saving.value = true
  const creating = isNew.value
  try {
    const result = creating
      ? await quotationApi.create(payload())
      : await quotationApi.update(quotationId.value as number, payload())
    await applyDetail(result)
    ElMessage.success(creating ? '报价草稿已创建' : '报价已保存，金额已按后端规则重算')
    if (creating) await router.replace(`/quotations/${result.id}`)
  } catch {
    // 全局拦截器已提示
  } finally {
    saving.value = false
  }
}

async function exportFile(format: 'excel' | 'pdf'): Promise<void> {
  if (!quotationId.value) return
  exporting.value = format
  try {
    const response = await quotationApi.exportFile(quotationId.value, format)
    const fallback = `${detail.value?.quoteNo ?? '报价单'}.${format === 'excel' ? 'xlsx' : 'pdf'}`
    downloadBlob(response.data, parseFilename(response.headers['content-disposition']) ?? fallback)
  } catch {
    // 全局拦截器已提示
  } finally {
    exporting.value = ''
  }
}

async function rollback(value: QuotationDetail): Promise<void> {
  dirty.value = false
  ElMessage.success(`已回滚为新草稿 ${value.quoteNo}`)
  await router.push(`/quotations/${value.id}`)
}

function beforeUnload(event: BeforeUnloadEvent): void {
  if (dirty.value) {
    event.preventDefault()
    event.returnValue = ''
  }
}

watch(form, () => { if (ready.value && canEdit.value) dirty.value = true }, { deep: true })
watch(() => route.fullPath, () => void load(), { immediate: true })
onBeforeRouteLeave(async () => {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('当前报价有未保存修改，确认离开？', '未保存修改', { type: 'warning' })
    return true
  } catch { return false }
})
onMounted(() => {
  window.addEventListener('beforeunload', beforeUnload)
  void customerApi.page({ page: 1, size: 100 }).then((result) => { customers.value = result.records }).catch(() => undefined)
})
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))
</script>

<template>
  <div class="quotation-edit">
    <div class="quotation-edit__heading">
      <div>
        <el-button link @click="router.push('/quotations')">
          <el-icon><ArrowLeft /></el-icon>
          返回列表
        </el-button>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Document /></el-icon></span>
          {{ isNew ? '新建报价' : detail?.quoteNo }}
        </h1>
        <p v-if="detail">{{ detail.customerName }} · {{ QUOTATION_STATUS[status] }} · 更新于 {{ formatDateTime(detail.updatedAt) }}</p>
      </div>
      <div class="quotation-edit__actions">
        <el-button v-if="quotationId" @click="versionVisible = true">版本</el-button>
        <template v-if="quotationId && permissionStore.hasPermission('quotation:export')">
          <el-button :loading="exporting === 'excel'" @click="exportFile('excel')">导出 Excel</el-button>
          <el-button :loading="exporting === 'pdf'" @click="exportFile('pdf')">导出 PDF</el-button>
        </template>
        <el-button v-if="quotationId && permissionStore.hasPermission('quotation:share') && ['DRAFT','APPROVED'].includes(status)" @click="shareVisible = true">分享</el-button>
        <el-button v-if="canEdit" type="primary" :loading="saving" @click="save">{{ isNew ? '创建草稿' : '保存修改' }}</el-button>
      </div>
    </div>

    <el-card shadow="never" class="quotation-edit__steps">
      <el-steps :active="activeStep" finish-status="success" simple>
        <el-step title="草稿拟定" />
        <el-step title="审批流转" />
        <el-step title="已通过" />
        <el-step title="已转订单" />
      </el-steps>
    </el-card>

    <el-alert v-if="!isNew && !canEdit" type="info" :closable="false" class="quotation-edit__alert" title="当前状态为只读，可查看、导出或使用允许的状态操作" />

    <PageState :loading="loading" :error="error" :skeleton-rows="7" @retry="load">
      <el-card shadow="never" class="quotation-edit__card">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="95px" :disabled="!canEdit">
          <el-row :gutter="20">
            <el-col :span="12"><el-form-item label="方案名称" prop="title"><el-input v-model="form.title" maxlength="64" show-word-limit /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="客户" prop="customerId"><el-select v-model="form.customerId" filterable style="width: 100%"><el-option v-for="item in customers" :key="item.id" :value="item.id" :label="item.name" /></el-select></el-form-item></el-col>
            <el-col :span="8">
              <el-form-item label="整单折扣">
                <div class="quotation-edit__slider">
                  <el-slider v-model="form.discountRate" :min="0.7" :max="1" :step="0.01" />
                  <span class="quotation-edit__slider-val">{{ (form.discountRate * 100).toFixed(0) }}%</span>
                </div>
              </el-form-item>
            </el-col>
            <el-col :span="8"><el-form-item label="税率"><el-input-number v-model="form.taxRate" :min="0" :max="0.3" :step="0.01" :precision="3" /></el-form-item></el-col>
            <el-col :span="8"><el-form-item label="有效期"><el-date-picker v-model="form.validUntil" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item></el-col>
          </el-row>
        </el-form>
      </el-card>
      <el-card shadow="never" class="quotation-edit__card"><QuotationItemsEditor v-model:items="form.items" :can-edit="canEdit" /></el-card>

      <div class="quotation-edit__sticky-total">
        <div class="quotation-edit__total-item">
          <span>未税金额</span>
          <strong><RollingNumber :value="totals.totalAmount" :formatter="formatMoney" :duration="420" /></strong>
        </div>
        <div class="quotation-edit__total-item">
          <span>税额</span>
          <strong><RollingNumber :value="taxAmount" :formatter="formatMoney" :duration="420" /></strong>
        </div>
        <div class="quotation-edit__total-main">
          <span>含税总价</span>
          <strong><RollingNumber :value="totals.finalAmount" :formatter="formatMoney" :duration="480" /></strong>
        </div>
      </div>
    </PageState>
    <ShareDialog v-model="shareVisible" :quotation-id="quotationId" />
    <VersionDrawer v-if="quotationId" v-model="versionVisible" :quotation-id="quotationId" @rollback="rollback" />
  </div>
</template>

<style scoped>
.quotation-edit { padding-bottom: 12px; }
.quotation-edit__heading { display: flex; gap: 16px; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.quotation-edit__heading h1 { margin-top: 6px; font-size: 22px; }
.quotation-edit__heading p { margin-top: 6px; color: var(--sq-color-text-secondary); font-size: 13px; }
.quotation-edit__actions { display: flex; flex-wrap: wrap; gap: 8px; justify-content: flex-end; }
.quotation-edit__actions :deep(.el-button) { margin-left: 0; }
.quotation-edit__steps { margin-bottom: 14px; }
.quotation-edit__alert { margin-bottom: 14px; }
.quotation-edit__card { margin-top: 16px; }
.quotation-edit__slider { display: flex; align-items: center; gap: 12px; width: 100%; }
.quotation-edit__slider :deep(.el-slider) { flex: 1; }
.quotation-edit__slider-val {
  min-width: 46px;
  text-align: right;
  font-weight: 600;
  color: var(--sq-color-primary);
  font-variant-numeric: tabular-nums;
}

.quotation-edit__sticky-total {
  position: sticky;
  bottom: 12px;
  z-index: 20;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 28px;
  margin-top: 18px;
  padding: 16px 24px;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid #dbe4f0;
  border-radius: var(--sq-radius-md);
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.1);
}

.quotation-edit__total-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.quotation-edit__total-item strong {
  color: #0f172a;
  font-size: 16px;
}

.quotation-edit__total-main {
  display: flex;
  align-items: baseline;
  gap: 10px;
  font-size: 14px;
  color: #334155;
}

.quotation-edit__total-main strong {
  color: var(--sq-color-danger);
  font-size: 26px;
  font-weight: 700;
}
</style>
