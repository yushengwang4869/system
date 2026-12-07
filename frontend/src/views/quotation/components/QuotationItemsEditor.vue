<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { productApi, type PriceTier, type ProductDetailVO } from '@/api/product'
import {
  calculateItem,
  resolveProductPrice,
  type EditableQuotationItem
} from '@/utils/quotation'
import { formatMoney } from '@/utils/money'

interface ProductOption {
  id: number
  name: string
  code: string
  unit: string
  basePrice: number
  minQty: number
  maxQty: number | null
  priceTiers?: PriceTier[]
}

defineProps<{ canEdit: boolean }>()
const items = defineModel<EditableQuotationItem[]>('items', { required: true })
const products = ref<ProductOption[]>([])
const loading = ref(false)
const details = new Map<number, ProductDetailVO>()

const options = computed(() => {
  const merged = new Map<number, ProductOption>()
  items.value.forEach((row) => {
    if (!row.productId) return
    merged.set(row.productId, {
      id: row.productId, name: row.productName, code: '', unit: row.unit,
      basePrice: row.listPrice, minQty: 1, maxQty: null
    })
  })
  products.value.forEach((product) => merged.set(product.id, product))
  return [...merged.values()]
})

function newRow(): EditableQuotationItem {
  return {
    key: globalThis.crypto?.randomUUID?.() ?? `item-${Date.now()}-${Math.random()}`,
    productId: 0, productName: '', unit: '', qty: 1, listPrice: 0,
    discountRate: 1, unitPrice: 0, subtotal: 0
  }
}

function productForRow(row: EditableQuotationItem): ProductOption | undefined {
  return options.value.find((product) => product.id === row.productId)
}

function isUsed(productId: number, key: string): boolean {
  return items.value.some((item) => item.productId === productId && item.key !== key)
}

async function loadProduct(id: number): Promise<ProductOption | undefined> {
  if (details.has(id)) return details.get(id)
  try {
    const detail = await productApi.detail(id)
    details.set(id, detail)
    return detail
  } catch {
    return options.value.find((product) => product.id === id)
  }
}

async function recalculate(row: EditableQuotationItem): Promise<void> {
  const product = await loadProduct(row.productId)
  if (!product || row.productId !== product.id) return
  const qty = Math.max(1, Math.round(row.qty || 1))
  row.qty = Math.min(qty, product.maxQty ?? Number.MAX_SAFE_INTEGER)
  row.productName = product.name
  row.unit = product.unit
  row.listPrice = resolveProductPrice(product, row.qty)
  Object.assign(row, calculateItem(row.listPrice, row.qty, row.discountRate))
}

function addItem(): void {
  items.value = [...items.value, newRow()]
}

function removeItem(key: string): void {
  items.value = items.value.filter((item) => item.key !== key)
}

onMounted(async () => {
  loading.value = true
  try {
    const result = await productApi.page({ status: 1, page: 1, size: 100 })
    products.value = result.records
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <section class="items-editor">
    <div class="items-editor__heading">
      <h2>报价明细</h2>
      <el-button v-if="canEdit" type="primary" plain @click="addItem">添加商品</el-button>
    </div>
    <el-table :data="items" size="small" row-key="key" empty-text="请添加报价商品">
      <el-table-column label="商品" min-width="200">
        <template #default="{ row }">
          <el-select
            v-if="canEdit"
            v-model="row.productId"
            :loading="loading"
            filterable
            size="small"
            placeholder="请选择商品"
            style="width: 100%"
            @change="recalculate(row)"
          >
            <el-option :value="0" label="请选择商品" disabled />
            <el-option
              v-for="product in options"
              :key="product.id"
              :value="product.id"
              :label="product.code ? `${product.code} ${product.name}` : product.name"
              :disabled="isUsed(product.id, row.key)"
            />
          </el-select>
          <span v-if="!canEdit">{{ row.productName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="单位" width="56" align="center">
        <template #default="{ row }">{{ row.unit || '-' }}</template>
      </el-table-column>
      <el-table-column label="数量" width="118">
        <template #default="{ row }">
          <el-input-number
            v-model="row.qty"
            size="small"
            :disabled="!canEdit"
            :min="productForRow(row)?.minQty ?? 1"
            :max="productForRow(row)?.maxQty ?? undefined"
            :precision="0"
            style="width: 98px"
            @change="recalculate(row)"
          />
        </template>
      </el-table-column>
      <el-table-column label="行折扣" width="118">
        <template #default="{ row }">
          <el-input-number
            v-model="row.discountRate"
            size="small"
            :disabled="!canEdit"
            :min="0.7"
            :max="1"
            :step="0.01"
            :precision="3"
            style="width: 98px"
            @change="recalculate(row)"
          />
        </template>
      </el-table-column>
      <el-table-column label="阶梯价" width="105" align="right">
        <template #default="{ row }">{{ formatMoney(row.listPrice) }}</template>
      </el-table-column>
      <el-table-column label="折后单价" width="105" align="right">
        <template #default="{ row }">{{ formatMoney(row.unitPrice) }}</template>
      </el-table-column>
      <el-table-column label="小计" width="115" align="right">
        <template #default="{ row }">
          <strong class="items-editor__subtotal">{{ formatMoney(row.subtotal) }}</strong>
        </template>
      </el-table-column>
      <el-table-column v-if="canEdit" label="操作" width="64" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" @click="removeItem(row.key)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <p v-if="canEdit" class="items-editor__hint">本地金额仅作试算预览，保存后由后端按最新阶梯价统一重算。</p>
  </section>
</template>

<style scoped>
.items-editor__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.items-editor__heading h2 {
  font-size: 17px;
}

.items-editor__subtotal {
  font-variant-numeric: tabular-nums;
  color: #0f172a;
}

.items-editor__hint {
  margin-top: 12px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}
</style>
