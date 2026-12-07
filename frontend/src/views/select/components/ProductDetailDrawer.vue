<script setup lang="ts">
import { ref, watch } from 'vue'

import { productApi, type ProductDetailVO } from '@/api/product'
import PageState from '@/components/base/PageState.vue'
import { formatMoney } from '@/utils/money'

const props = defineProps<{ productId: number | null; canAddQuote: boolean }>()
const visible = defineModel<boolean>({ required: true })
const emits = defineEmits<{ add: [product: ProductDetailVO] }>()

const detail = ref<ProductDetailVO | null>(null)
const loading = ref(false)
const error = ref('')

async function load(): Promise<void> {
  if (!props.productId) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await productApi.detail(props.productId)
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '商品详情加载失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.productId, visible.value],
  () => {
    if (visible.value) void load()
  }
)
</script>

<template>
  <el-drawer v-model="visible" title="商品详情" size="480px">
    <PageState :loading="loading" :error="error" :skeleton-rows="6" @retry="load">
      <template v-if="detail">
        <h2 class="detail__title">{{ detail.name }}</h2>
        <p class="detail__meta">{{ detail.categoryName }} · {{ detail.unit }} · 编码 {{ detail.code }}</p>
        <div class="detail__price">{{ formatMoney(detail.basePrice) }}</div>
        <p class="detail__desc">{{ detail.description || '暂无商品描述' }}</p>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="最小起订">{{ detail.minQty }}</el-descriptions-item>
          <el-descriptions-item label="最大购买">{{ detail.maxQty ?? '不限' }}</el-descriptions-item>
        </el-descriptions>
        <h3 class="detail__subtitle">阶梯价</h3>
        <el-table :data="detail.priceTiers" size="small" empty-text="暂无阶梯价">
          <el-table-column label="数量区间">
            <template #default="{ row }">{{ row.minQty }} - {{ row.maxQty ?? '以上' }}</template>
          </el-table-column>
          <el-table-column label="单价">
            <template #default="{ row }">{{ formatMoney(row.price) }}</template>
          </el-table-column>
        </el-table>
        <el-tooltip :disabled="canAddQuote" content="只读账号不可加入报价">
          <span class="detail__action">
            <el-button type="primary" :disabled="!canAddQuote" @click="emits('add', detail)">
              加入报价
            </el-button>
          </span>
        </el-tooltip>
      </template>
    </PageState>
  </el-drawer>
</template>

<style scoped>
.detail__title { font-size: 20px; }
.detail__meta { margin-top: 6px; font-size: 13px; color: var(--sq-color-text-secondary); }
.detail__price { margin: 16px 0; font-size: 26px; font-weight: 700; color: var(--sq-color-danger); }
.detail__desc { margin-bottom: 16px; line-height: 1.7; color: var(--sq-color-text-secondary); }
.detail__subtitle { margin: 18px 0 10px; font-size: 15px; }
.detail__action { display: inline-block; margin-top: 20px; }
</style>
