<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules, type UploadFile } from 'element-plus'
import { computed, reactive, ref, watch } from 'vue'

import { fileApi } from '@/api/file'
import { productApi, type CategoryVO, type ProductSaveReq } from '@/api/product'
import { validatePriceTiers } from '@/utils/product'

const props = defineProps<{
  modelValue: boolean
  productId: number | null
  categories: CategoryVO[]
  canViewCost: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: []
}>()

interface ParamRow {
  key: string
  value: string
}

interface TierRow {
  minQty?: number
  maxQty?: number
  price?: number
}

const formRef = ref<FormInstance>()
const saving = ref(false)
const loading = ref(false)
const uploading = ref(false)
const formError = ref('')
const paramsRows = ref<ParamRow[]>([])
const tiers = ref<TierRow[]>([])

const form = reactive({
  code: '',
  name: '',
  categoryId: undefined as number | undefined,
  unit: '套',
  basePrice: 0,
  costPrice: undefined as number | undefined,
  tags: '',
  description: '',
  imageUrl: '',
  minQty: 1,
  maxQty: undefined as number | undefined,
  status: 1
})

const rules: FormRules = {
  code: [{ required: true, message: '请输入商品编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
  basePrice: [{ required: true, message: '请输入基础价', trigger: 'blur' }]
}

const tierBars = computed(() => {
  const valid = tiers.value
    .filter((t) => typeof t.minQty === 'number' && typeof t.price === 'number')
    .map((t) => ({
      min: t.minQty as number,
      max: t.maxQty,
      price: t.price as number
    }))
    .sort((a, b) => a.min - b.min)
  if (!valid.length) return []
  const maxSpan = valid.reduce((acc, cur) => Math.max(acc, cur.max ?? cur.min + 20), 20)
  const palette = ['#2563eb', '#0ea5e9', '#10b981', '#8b5cf6', '#f59e0b']
  return valid.map((item, idx) => {
    const end = item.max ?? maxSpan
    const span = Math.max(4, end - item.min + 1)
    return {
      key: `${item.min}-${idx}`,
      label: `${item.min}${item.max ? `-${item.max}` : '+'}件`,
      price: `¥${item.price.toFixed(2)}`,
      flex: span,
      color: palette[idx % palette.length]
    }
  })
})

const categoryOptions = computed(() => {
  const options: { id: number; label: string }[] = []
  const walk = (list: CategoryVO[], depth: number): void => {
    list.forEach((node) => {
      options.push({ id: node.id, label: `${'　'.repeat(depth)}${node.name}` })
      walk(node.children, depth + 1)
    })
  }
  walk(props.categories, 0)
  return options
})

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      void init()
    }
  }
)

function resetForm(): void {
  form.code = ''
  form.name = ''
  form.categoryId = undefined
  form.unit = '套'
  form.basePrice = 0
  form.costPrice = undefined
  form.tags = ''
  form.description = ''
  form.imageUrl = ''
  form.minQty = 1
  form.maxQty = undefined
  form.status = 1
  paramsRows.value = []
  tiers.value = []
  formError.value = ''
  formRef.value?.clearValidate()
}

async function init(): Promise<void> {
  resetForm()
  if (!props.productId) {
    return
  }
  loading.value = true
  try {
    const detail = await productApi.detail(props.productId)
    form.code = detail.code
    form.name = detail.name
    form.categoryId = detail.categoryId
    form.unit = detail.unit ?? '套'
    form.basePrice = detail.basePrice
    form.costPrice = detail.costPrice
    form.tags = detail.tags ?? ''
    form.description = detail.description ?? ''
    form.imageUrl = detail.imageUrl ?? ''
    form.minQty = detail.minQty ?? 1
    form.maxQty = detail.maxQty ?? undefined
    form.status = detail.status
    paramsRows.value = Object.entries(detail.params ?? {}).map(([key, value]) => ({
      key,
      value: typeof value === 'string' ? value : JSON.stringify(value)
    }))
    tiers.value = (detail.priceTiers ?? []).map((tier) => ({
      minQty: tier.minQty,
      maxQty: tier.maxQty ?? undefined,
      price: tier.price
    }))
  } catch (reason) {
    formError.value = reason instanceof Error ? reason.message : '商品详情加载失败'
  } finally {
    loading.value = false
  }
}

function addParam(): void {
  paramsRows.value.push({ key: '', value: '' })
}

function removeParam(index: number): void {
  paramsRows.value.splice(index, 1)
}

function addTier(): void {
  tiers.value.push({ minQty: undefined, maxQty: undefined, price: undefined })
}

function removeTier(index: number): void {
  tiers.value.splice(index, 1)
}

async function handleImageChange(uploadFile: UploadFile): Promise<void> {
  const raw = uploadFile.raw
  if (!raw) {
    return
  }
  uploading.value = true
  try {
    const result = await fileApi.upload(raw)
    form.imageUrl = result.url
    ElMessage.success('图片上传成功')
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '图片上传失败')
  } finally {
    uploading.value = false
  }
}

function buildParams(): Record<string, string> | null {
  const entries = paramsRows.value.filter((row) => row.key.trim())
  if (!entries.length) {
    return null
  }
  const result: Record<string, string> = {}
  entries.forEach((row) => {
    result[row.key.trim()] = row.value
  })
  return result
}

function buildPayload(): ProductSaveReq {
  const tierPayload = tiers.value.map((tier) => ({
    minQty: tier.minQty as number,
    maxQty: tier.maxQty ?? null,
    price: tier.price as number
  }))
  const payload: ProductSaveReq = {
    code: form.code.trim(),
    categoryId: form.categoryId as number,
    name: form.name.trim(),
    unit: form.unit || undefined,
    basePrice: form.basePrice,
    tags: form.tags.trim() || undefined,
    description: form.description || undefined,
    imageUrl: form.imageUrl || undefined,
    minQty: form.minQty,
    maxQty: form.maxQty ?? null,
    status: form.status,
    params: buildParams(),
    priceTiers: tierPayload
  }
  if (props.canViewCost && form.costPrice !== undefined) {
    payload.costPrice = form.costPrice
  }
  return payload
}

async function submit(): Promise<void> {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.maxQty !== undefined && form.maxQty < form.minQty) {
    formError.value = '最大购买量不能小于最小购买量'
    ElMessage.warning(formError.value)
    return
  }
  const tierError = validatePriceTiers(tiers.value)
  if (tierError) {
    formError.value = tierError
    ElMessage.warning(tierError)
    return
  }
  saving.value = true
  formError.value = ''
  try {
    const payload = buildPayload()
    if (props.productId) {
      await productApi.update(props.productId, payload)
      ElMessage.success('商品已更新')
    } else {
      await productApi.create(payload)
      ElMessage.success('商品已创建')
    }
    emit('update:modelValue', false)
    emit('saved')
  } catch (reason) {
    formError.value = reason instanceof Error ? reason.message : '保存失败'
  } finally {
    saving.value = false
  }
}

function close(): void {
  emit('update:modelValue', false)
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="productId ? '编辑商品' : '新增商品'"
    width="820px"
    top="6vh"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-alert v-if="formError" :title="formError" type="error" :closable="false" class="product-form__error" />
    <div v-loading="loading">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="商品编码" prop="code">
              <el-input v-model="form.code" maxlength="64" placeholder="如 SQ-1001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品名称" prop="name">
              <el-input v-model="form.name" maxlength="128" placeholder="请输入商品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品分类" prop="categoryId">
              <el-select v-model="form.categoryId" filterable placeholder="请选择分类" style="width: 100%">
                <el-option
                  v-for="option in categoryOptions"
                  :key="option.id"
                  :value="option.id"
                  :label="option.label"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单位">
              <el-input v-model="form.unit" maxlength="16" placeholder="套" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="基础价" prop="basePrice">
              <el-input-number
                v-model="form.basePrice"
                :min="0"
                :precision="2"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="canViewCost" :span="12">
            <el-form-item label="成本价">
              <el-input-number
                v-model="form.costPrice"
                :min="0"
                :precision="2"
                :controls="false"
                placeholder="仅管理员可见"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最小购买量">
              <el-input-number v-model="form.minQty" :min="1" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大购买量">
              <el-input-number
                v-model="form.maxQty"
                :min="1"
                :controls="false"
                placeholder="不限"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">上架</el-radio>
                <el-radio :value="0">下架</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="卖点标签">
              <el-input v-model="form.tags" maxlength="255" placeholder="多个标签用逗号分隔" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="商品主图">
              <div class="product-form__image">
                <el-image v-if="form.imageUrl" :src="form.imageUrl" fit="cover" class="product-form__preview" />
                <div v-else class="product-form__preview product-form__preview--empty">暂无图片</div>
                <div class="product-form__image-actions">
                  <el-upload
                    :auto-upload="false"
                    :show-file-list="false"
                    accept="image/*"
                    :on-change="handleImageChange"
                  >
                    <el-button :loading="uploading">{{ form.imageUrl ? '更换图片' : '上传图片' }}</el-button>
                  </el-upload>
                  <el-button v-if="form.imageUrl" link type="danger" @click="form.imageUrl = ''">移除</el-button>
                </div>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="商品描述">
              <el-input v-model="form.description" type="textarea" :rows="3" maxlength="2000" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">商品参数</el-divider>
        <div class="param-editor">
          <div v-for="(row, index) in paramsRows" :key="index" class="param-row">
            <el-input v-model="row.key" placeholder="参数名" maxlength="64" />
            <el-input v-model="row.value" placeholder="参数值" maxlength="255" />
            <el-button link type="danger" @click="removeParam(index)">删除</el-button>
          </div>
          <el-button link type="primary" @click="addParam">+ 添加参数</el-button>
        </div>

        <el-divider content-position="left">阶梯价</el-divider>
        <div class="tier-editor">
          <div v-if="tierBars.length" class="tier-visual" aria-label="阶梯价区间比例预览">
            <div
              v-for="bar in tierBars"
              :key="bar.key"
              class="tier-visual__seg"
              :style="{ flex: bar.flex, background: bar.color }"
            >
              <span>{{ bar.label }}</span>
              <strong>{{ bar.price }}</strong>
            </div>
          </div>
          <div class="tier-row tier-row--head">
            <span>起始数量</span>
            <span>结束数量（留空为不限）</span>
            <span>单价</span>
            <span />
          </div>
          <div v-for="(tier, index) in tiers" :key="index" class="tier-row">
            <el-input-number v-model="tier.minQty" :min="1" :controls="false" />
            <el-input-number v-model="tier.maxQty" :min="1" :controls="false" placeholder="不限" />
            <el-input-number v-model="tier.price" :min="0" :precision="2" :controls="false" />
            <el-button link type="danger" @click="removeTier(index)">删除</el-button>
          </div>
          <el-button link type="primary" @click="addTier">+ 添加阶梯价</el-button>
        </div>
      </el-form>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.product-form__error {
  margin-bottom: 12px;
}

.product-form__image {
  display: flex;
  align-items: center;
  gap: 12px;
}

.product-form__preview {
  width: 96px;
  height: 96px;
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-sm);
}

.product-form__preview--empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--sq-color-text-secondary);
  font-size: 12px;
  background: var(--sq-color-bg);
}

.product-form__image-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.param-editor,
.tier-editor {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 0 8px 8px;
}

.param-row {
  display: grid;
  grid-template-columns: 1fr 1fr 60px;
  gap: 8px;
  align-items: center;
}

.tier-row {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr 60px;
  gap: 8px;
  align-items: center;
}

.tier-row--head {
  color: var(--sq-color-text-secondary);
  font-size: 12px;
}

.tier-visual {
  display: flex;
  gap: 3px;
  padding: 6px;
  margin-bottom: 6px;
  background: var(--sq-color-bg-soft);
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}

.tier-visual__seg {
  display: flex;
  min-width: 64px;
  flex-direction: column;
  padding: 6px 8px;
  border-radius: 6px;
  color: #ffffff;
  font-size: 11px;
  line-height: 1.3;
}

.tier-visual__seg strong {
  font-size: 12px;
}
</style>
