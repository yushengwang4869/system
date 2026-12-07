<script setup lang="ts">
import { MagicStick, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import {
  categoryApi,
  productApi,
  type CategoryVO,
  type ProductDetailVO,
  type ProductVO
} from '@/api/product'
import PageState from '@/components/base/PageState.vue'
import { usePermissionStore } from '@/stores/permission'
import { saveAiPlan, type AiPlanDraft } from '@/utils/aiPrefill'
import AiAssistantDrawer from './components/AiAssistantDrawer.vue'
import ProductCard from './components/ProductCard.vue'
import ProductDetailDrawer from './components/ProductDetailDrawer.vue'

const router = useRouter()
const permissionStore = usePermissionStore()
const categories = ref<CategoryVO[]>([])
const keyword = ref('')
const categoryId = ref<number>()
const page = ref(1)
const size = 12
const total = ref(0)
const products = ref<ProductVO[]>([])
const loading = ref(false)
const error = ref('')
const aiVisible = ref(false)
const aiOffline = ref(false)
const detailVisible = ref(false)
const detailId = ref<number | null>(null)
const canAddQuote = computed(() => permissionStore.hasPermission('quotation:create'))

async function loadCategories(): Promise<void> {
  try {
    categories.value = await categoryApi.tree()
  } catch {
    categories.value = []
  }
}

async function loadProducts(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = await productApi.page({
      keyword: keyword.value.trim() || undefined,
      categoryId: categoryId.value,
      status: 1,
      page: page.value,
      size
    })
    products.value = result.records
    total.value = result.total
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '商品加载失败'
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void loadProducts()
}

function selectCategory(node: CategoryVO): void {
  categoryId.value = node.id
  search()
}

function resetCategory(): void {
  categoryId.value = undefined
  search()
}

function openDetail(product: ProductVO): void {
  detailId.value = product.id
  detailVisible.value = true
}

function addItems(items: AiPlanDraft[]): void {
  if (!canAddQuote.value) {
    ElMessage.warning('只读账号不可加入报价')
    return
  }
  if (!items.length) return
  saveAiPlan(items)
  aiVisible.value = false
  detailVisible.value = false
  void router.push('/quotations/new')
}

function addFromDetail(product: ProductDetailVO): void {
  addItems([{ productId: product.id, qty: product.minQty || 1 }])
}

onMounted(() => {
  void loadCategories()
  void loadProducts()
})
</script>

<template>
  <div class="select-page">
    <aside class="select-page__side">
      <div class="select-page__side-head">
        <h3>商品分类</h3>
        <el-button link type="primary" @click="resetCategory">全部</el-button>
      </div>
      <el-tree
        :data="categories"
        node-key="id"
        :props="{ label: 'name', children: 'children' }"
        default-expand-all
        highlight-current
        @node-click="selectCategory"
      />
    </aside>

    <main class="select-page__main">
      <div class="select-page__bar">
        <el-input
          v-model="keyword"
          placeholder="搜索商品名称、卖点或编码"
          clearable
          :prefix-icon="Search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" @click="search">搜索</el-button>
        <el-button class="select-page__ai-btn" type="primary" @click="aiVisible = true">
          <el-icon><MagicStick /></el-icon>
          AI 智能选型
        </el-button>
        <el-tag v-if="aiOffline" type="warning">智能助手暂不可用，已切换为关键词筛选</el-tag>
      </div>
      <PageState
        :loading="loading"
        :error="error"
        :empty="!loading && !products.length"
        empty-text="没有符合条件的商品，清空筛选试试"
        :skeleton-rows="6"
        @retry="loadProducts"
      >
        <div class="select-page__grid">
          <ProductCard
            v-for="product in products"
            :key="product.id"
            :product="product"
            @select="openDetail"
          />
        </div>
      </PageState>
      <el-pagination
        v-if="total > size"
        v-model:current-page="page"
        class="select-page__pager"
        layout="prev, pager, next"
        :page-size="size"
        :total="total"
        @current-change="loadProducts"
      />
    </main>

    <AiAssistantDrawer
      v-model="aiVisible"
      :can-add-quote="canAddQuote"
      @add-to-quote="addItems"
      @degraded="aiOffline = true"
    />
    <ProductDetailDrawer
      v-model="detailVisible"
      :product-id="detailId"
      :can-add-quote="canAddQuote"
      @add="addFromDetail"
    />
  </div>
</template>

<style scoped>
.select-page { display: flex; gap: 18px; align-items: flex-start; }
.select-page__side {
  flex: 0 0 212px;
  padding: 16px;
  background: var(--sq-color-surface);
  border: 1px solid #e6ecf5;
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
}
.select-page__side-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.select-page__side-head h3 { font-size: 15px; color: #0f172a; }
.select-page__main { flex: 1; min-width: 0; }
.select-page__bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-bottom: 16px;
  padding: 12px 14px;
  background: var(--sq-color-surface);
  border: 1px solid #e6ecf5;
  border-radius: var(--sq-radius-md);
}
.select-page__bar :deep(.el-input) { flex: 1; min-width: 220px; max-width: 360px; }
.select-page__ai-btn {
  margin-left: auto;
  border: none;
  border-radius: 999px;
  padding: 0 18px;
  background: var(--sq-gradient-primary);
  box-shadow: 0 6px 16px rgba(37, 99, 235, 0.28);
}
.select-page__grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(276px, 1fr)); gap: 14px; }
.select-page__pager { justify-content: center; margin-top: 18px; }

@media (max-width: 900px) {
  .select-page { flex-direction: column; }
  .select-page__side { width: 100%; }
}
</style>
