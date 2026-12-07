<script setup lang="ts">
import { ArrowLeft, Document } from '@element-plus/icons-vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import {
  quotationApi,
  type CompareItem,
  type CompareQuotation
} from '@/api/quotation'
import PageState from '@/components/base/PageState.vue'
import { formatDate } from '@/utils/date'
import { formatMoney } from '@/utils/money'
import { QUOTATION_STATUS, QUOTATION_STATUS_TAG } from '@/utils/quotation'

const route = useRoute()
const router = useRouter()
const quotations = ref<CompareQuotation[]>([])
const items = ref<CompareItem[]>([])
const loading = ref(false)
const error = ref('')
const onlyDifferent = ref(false)
const visibleItems = computed(() => onlyDifferent.value ? items.value.filter((item) => item.different) : items.value)

const bestQuotationId = computed(() => {
  if (!quotations.value.length) return null
  return quotations.value.reduce((best, cur) =>
    cur.finalAmount < best.finalAmount ? cur : best
  ).id
})

function cellDeltaText(row: CompareItem, index: number): string {
  const presentSubtotals = row.cells
    .filter((c) => c?.present)
    .map((c) => Number(c.subtotal))
  if (presentSubtotals.length < 2) return ''
  const min = Math.min(...presentSubtotals)
  const cur = row.cells[index]
  if (!cur?.present) return ''
  const diff = Number(cur.subtotal) - min
  return diff > 0.009 ? `+${formatMoney(diff)}` : ''
}

async function load(): Promise<void> {
  const raw = Array.isArray(route.query.ids) ? route.query.ids[0] : route.query.ids
  const ids = String(raw ?? '').split(',').filter(Boolean).map(Number)
  if (ids.length < 2 || ids.length > 4 || ids.some((id) => !Number.isInteger(id) || id <= 0)) {
    error.value = '请从报价列表选择 2–4 份有效报价进行对比'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const result = await quotationApi.compare(ids)
    quotations.value = result.quotations
    items.value = result.items
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '方案对比加载失败'
  } finally {
    loading.value = false
  }
}

function rowClass({ row }: { row: CompareItem }): string {
  return row.different ? 'is-different' : ''
}

onMounted(() => void load())
</script>

<template>
  <div class="compare-page">
    <div class="compare-page__heading">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Document /></el-icon></span>
          方案对比
        </h1>
        <p>同一客户最多并排对比 4 份报价，差异内容与最优总价自动标识</p>
      </div>
      <el-button @click="router.push('/quotations')">
        <el-icon><ArrowLeft /></el-icon>
        返回报价列表
      </el-button>
    </div>
    <PageState :loading="loading" :error="error" @retry="load">
      <div class="compare-page__cards">
        <el-card
          v-for="quotation in quotations"
          :key="quotation.id"
          shadow="never"
          class="compare-card"
          :class="{ 'is-best': quotation.id === bestQuotationId }"
        >
          <span v-if="quotation.id === bestQuotationId" class="compare-card__ribbon">最优总价</span>
          <div class="compare-card__title">
            <span>{{ quotation.quoteNo }}</span>
            <el-tag :type="QUOTATION_STATUS_TAG[quotation.status]">{{ QUOTATION_STATUS[quotation.status] }}</el-tag>
          </div>
          <h2>{{ quotation.title }}</h2>
          <strong>{{ formatMoney(quotation.finalAmount) }}</strong>
          <dl>
            <div><dt>未税金额</dt><dd>{{ formatMoney(quotation.totalAmount) }}</dd></div>
            <div><dt>整单折扣 / 税率</dt><dd>{{ quotation.discountRate.toFixed(3) }} / {{ quotation.taxRate.toFixed(3) }}</dd></div>
            <div><dt>明细 / 有效期</dt><dd>{{ quotation.itemCount }} 项 / {{ formatDate(quotation.validUntil) }}</dd></div>
          </dl>
        </el-card>
      </div>
      <el-card shadow="never" class="compare-page__items">
        <div class="compare-page__toolbar">
          <h2>商品明细</h2>
          <el-switch v-model="onlyDifferent" active-text="只看差异" />
        </div>
        <el-table
          :data="visibleItems"
          row-key="productId"
          :row-class-name="rowClass"
          max-height="540"
          empty-text="所有明细一致"
        >
          <el-table-column fixed prop="productName" label="商品" min-width="170" show-overflow-tooltip />
          <el-table-column prop="unit" label="单位" width="65" align="center" />
          <el-table-column v-for="(quotation, index) in quotations" :key="quotation.id" :label="quotation.quoteNo" min-width="185">
            <template #default="{ row }">
              <div v-if="row.cells[index]?.present" class="compare-cell">
                <span>数量：{{ row.cells[index].qty }}</span>
                <span>阶梯价：{{ formatMoney(row.cells[index].listPrice) }}</span>
                <span>折扣：{{ Number(row.cells[index].discountRate).toFixed(3) }}</span>
                <span>折后单价：{{ formatMoney(row.cells[index].unitPrice) }}</span>
                <div class="compare-cell__subtotal">
                  <strong>小计：{{ formatMoney(row.cells[index].subtotal) }}</strong>
                  <span v-if="cellDeltaText(row, index)" class="compare-cell__delta">
                    {{ cellDeltaText(row, index) }}
                  </span>
                </div>
              </div>
              <span v-else class="compare-cell__empty">未包含该商品</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </PageState>
  </div>
</template>

<style scoped>
.compare-page__heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20px; }
.compare-page__heading h1 { font-size: 22px; }
.compare-page__heading p { margin-top: 6px; color: var(--sq-color-text-secondary); font-size: 13px; }
.compare-page__cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 16px; margin-bottom: 16px; }
.compare-card { position: relative; overflow: hidden; }
.compare-card.is-best { border-color: #3b82f6; box-shadow: 0 8px 24px rgba(37, 99, 235, 0.14); }
.compare-card__ribbon {
  position: absolute;
  top: 12px;
  right: -28px;
  width: 102px;
  padding: 3px 0;
  text-align: center;
  font-size: 11px;
  font-weight: 700;
  color: #ffffff;
  background: var(--sq-gradient-primary);
  transform: rotate(45deg);
}
.compare-card__title { display: flex; gap: 8px; align-items: center; justify-content: space-between; color: var(--sq-color-text-secondary); padding-right: 18px; }
.compare-page__cards h2 { min-height: 44px; margin: 12px 0; font-size: 16px; color: #0f172a; }
.compare-page__cards strong { color: var(--sq-color-danger); font-size: 25px; }
.compare-page__cards dl { margin: 16px 0 0; }
.compare-page__cards dl div { display: flex; justify-content: space-between; margin-top: 8px; font-size: 13px; }
.compare-page__cards dt { color: var(--sq-color-text-secondary); }
.compare-page__cards dd { margin: 0; }
.compare-page__toolbar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.compare-page__toolbar h2 { font-size: 17px; }
.compare-cell { display: flex; flex-direction: column; gap: 4px; font-size: 13px; }
.compare-cell__subtotal { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.compare-cell strong { color: var(--sq-color-primary); }
.compare-cell__delta {
  padding: 1px 6px;
  border-radius: 999px;
  background: #ffedd5;
  color: #c2410c;
  font-size: 11px;
  font-weight: 600;
}
.compare-cell__empty { color: var(--sq-color-text-secondary); }
:deep(.is-different) { background: #fff7ed; }
:deep(.is-different td:first-child) { box-shadow: inset 3px 0 0 #f97316; }
</style>
