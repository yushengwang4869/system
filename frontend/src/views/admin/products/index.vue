<script setup lang="ts">
import { Box } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { computed, onMounted, reactive, ref } from 'vue'

import {
  categoryApi,
  productApi,
  type CategoryVO,
  type PriceHistoryVO,
  type ProductVO
} from '@/api/product'
import PageState from '@/components/base/PageState.vue'
import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'
import { formatMoney } from '@/utils/money'
import CategoryPanel from './components/CategoryPanel.vue'
import ImportDialog from './components/ImportDialog.vue'
import ProductFormDialog from './components/ProductFormDialog.vue'

const authStore = useAuthStore()
const permissionStore = usePermissionStore()

const canCreate = computed(() => permissionStore.hasPermission('product:create'))
const canUpdate = computed(() => permissionStore.hasPermission('product:update'))
const canDelete = computed(() => permissionStore.hasPermission('product:delete'))
const canImport = computed(() => permissionStore.hasPermission('product:import'))
const canExport = computed(() => permissionStore.hasPermission('product:export'))
const canManageCategory = computed(() => permissionStore.hasPermission('product:category'))
const canViewCost = computed(() => authStore.user?.roleCode === 'ADMIN')

const categories = ref<CategoryVO[]>([])
const categoryLoading = ref(false)

const products = ref<ProductVO[]>([])
const loading = ref(false)
const error = ref('')
const filters = reactive({
  keyword: '',
  categoryId: undefined as number | undefined,
  status: undefined as number | undefined,
  minPrice: undefined as number | undefined,
  maxPrice: undefined as number | undefined
})
const pagination = reactive({ page: 1, size: 10, total: 0 })

const formVisible = ref(false)
const editingId = ref<number | null>(null)
const importVisible = ref(false)

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyError = ref('')
const historyProduct = ref<ProductVO | null>(null)
const histories = ref<PriceHistoryVO[]>([])

async function loadCategories(): Promise<void> {
  categoryLoading.value = true
  try {
    categories.value = await categoryApi.tree()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '商品分类加载失败')
  } finally {
    categoryLoading.value = false
  }
}

async function loadProducts(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = await productApi.page({
      keyword: filters.keyword.trim() || undefined,
      categoryId: filters.categoryId,
      status: filters.status,
      minPrice: filters.minPrice,
      maxPrice: filters.maxPrice,
      page: pagination.page,
      size: pagination.size
    })
    products.value = result.records
    pagination.total = result.total
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '商品列表加载失败'
  } finally {
    loading.value = false
  }
}

function search(): void {
  pagination.page = 1
  void loadProducts()
}

function resetFilters(): void {
  filters.keyword = ''
  filters.categoryId = undefined
  filters.status = undefined
  filters.minPrice = undefined
  filters.maxPrice = undefined
  pagination.page = 1
  void loadProducts()
}

function handleCategorySelect(id: number | undefined): void {
  filters.categoryId = id
  pagination.page = 1
  void loadProducts()
}

function openCreate(): void {
  editingId.value = null
  formVisible.value = true
}

function openEdit(row: ProductVO): void {
  editingId.value = row.id
  formVisible.value = true
}

async function handleSaved(): Promise<void> {
  await loadProducts()
}

async function toggleStatus(row: ProductVO): Promise<void> {
  const target = row.status === 1 ? 0 : 1
  try {
    await productApi.updateStatus(row.id, target)
    ElMessage.success(target === 1 ? '商品已上架' : '商品已下架')
    await loadProducts()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '状态更新失败')
  }
}

async function remove(row: ProductVO): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除商品「${row.name}」？删除后历史报价仍可查看。`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await productApi.remove(row.id)
    ElMessage.success('商品已删除')
    if (products.value.length === 1 && pagination.page > 1) {
      pagination.page -= 1
    }
    await loadProducts()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '删除失败')
  }
}

async function loadHistory(): Promise<void> {
  if (!historyProduct.value) {
    return
  }
  historyLoading.value = true
  historyError.value = ''
  try {
    histories.value = await productApi.priceHistory(historyProduct.value.id)
  } catch (reason) {
    historyError.value = reason instanceof Error ? reason.message : '价格历史加载失败'
  } finally {
    historyLoading.value = false
  }
}

function openHistory(row: ProductVO): void {
  historyProduct.value = row
  histories.value = []
  historyVisible.value = true
  void loadHistory()
}

onMounted(() => {
  void loadCategories()
  void loadProducts()
})
</script>

<template>
  <div class="product-page">
    <div class="product-page__head">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Box /></el-icon></span>
          商品管理
        </h1>
        <p>维护商品分类、商品资料、阶梯价与图片，支持 Excel 批量导入。</p>
      </div>
      <div class="product-page__actions">
        <el-button @click="loadProducts">刷新</el-button>
        <el-button :disabled="!canImport" @click="importVisible = true">批量导入</el-button>
        <el-button type="primary" :disabled="!canCreate" @click="openCreate">新增商品</el-button>
      </div>
    </div>

    <div class="product-page__body">
      <CategoryPanel
        :categories="categories"
        :loading="categoryLoading"
        :can-manage="canManageCategory"
        @select="handleCategorySelect"
        @refresh="loadCategories"
      />

      <section class="product-page__main">
        <div class="product-page__filter">
          <el-input
            v-model="filters.keyword"
            placeholder="商品编码 / 名称"
            clearable
            style="width: 200px"
            @keyup.enter="search"
          />
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option :value="1" label="上架" />
            <el-option :value="0" label="下架" />
          </el-select>
          <el-input-number
            v-model="filters.minPrice"
            :min="0"
            :controls="false"
            placeholder="最低价"
            style="width: 110px"
          />
          <span class="product-page__dash">-</span>
          <el-input-number
            v-model="filters.maxPrice"
            :min="0"
            :controls="false"
            placeholder="最高价"
            style="width: 110px"
          />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>

        <PageState
          :loading="loading"
          :error="error"
          :empty="!loading && !products.length"
          empty-text="暂无商品，试试调整筛选条件或新增商品"
          :skeleton-rows="6"
          @retry="loadProducts"
        >
          <el-table :data="products" size="small">
            <el-table-column label="主图" width="72">
              <template #default="{ row }">
                <el-image
                  v-if="row.imageUrl"
                  :src="row.imageUrl"
                  fit="cover"
                  class="product-page__thumb"
                  :preview-src-list="[row.imageUrl]"
                  preview-teleported
                />
                <div v-else class="product-page__thumb product-page__thumb--empty">无</div>
              </template>
            </el-table-column>
            <el-table-column prop="code" label="编码" width="130" show-overflow-tooltip />
            <el-table-column prop="name" label="名称" min-width="160" show-overflow-tooltip />
            <el-table-column prop="categoryName" label="分类" width="120" show-overflow-tooltip />
            <el-table-column prop="unit" label="单位" width="70" />
            <el-table-column label="基础价" width="110" align="right">
              <template #default="{ row }">{{ formatMoney(row.basePrice) }}</template>
            </el-table-column>
            <el-table-column label="购买量" width="110">
              <template #default="{ row }">{{ row.minQty }} ~ {{ row.maxQty ?? '不限' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="86">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">
                  {{ row.status === 1 ? '上架' : '下架' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="230" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openHistory(row)">价格历史</el-button>
                <el-button link type="primary" :disabled="!canUpdate" @click="openEdit(row)">编辑</el-button>
                <el-button link type="primary" :disabled="!canUpdate" @click="toggleStatus(row)">
                  {{ row.status === 1 ? '下架' : '上架' }}
                </el-button>
                <el-button link type="danger" :disabled="!canDelete" @click="remove(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </PageState>

        <el-pagination
          v-if="pagination.total > pagination.size"
          v-model:current-page="pagination.page"
          class="product-page__pager"
          layout="total, prev, pager, next"
          :page-size="pagination.size"
          :total="pagination.total"
          @current-change="loadProducts"
        />
      </section>
    </div>

    <ProductFormDialog
      v-model="formVisible"
      :product-id="editingId"
      :categories="categories"
      :can-view-cost="canViewCost"
      @saved="handleSaved"
    />
    <ImportDialog v-model="importVisible" :can-export="canExport" @imported="loadProducts" />

    <el-drawer
      v-model="historyVisible"
      :title="`价格历史 · ${historyProduct?.name ?? ''}`"
      size="560px"
    >
      <PageState
        :loading="historyLoading"
        :error="historyError"
        :empty="!historyLoading && !histories.length"
        empty-text="暂无价格变更记录"
        :skeleton-rows="5"
        @retry="loadHistory"
      >
        <el-table :data="histories" size="small">
          <el-table-column label="原价" width="110" align="right">
            <template #default="{ row }">{{ formatMoney(row.oldPrice) }}</template>
          </el-table-column>
          <el-table-column label="新价" width="110" align="right">
            <template #default="{ row }">{{ formatMoney(row.newPrice) }}</template>
          </el-table-column>
          <el-table-column prop="operatorName" label="操作人" width="110" />
          <el-table-column prop="reason" label="原因" min-width="120" show-overflow-tooltip />
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
      </PageState>
    </el-drawer>
  </div>
</template>

<style scoped>
.product-page__head {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 16px;
}

.product-page__head h1 {
  font-size: 24px;
}

.product-page__head p {
  margin-top: 6px;
  color: var(--sq-color-text-secondary);
}

.product-page__actions {
  display: flex;
  gap: 8px;
}

.product-page__body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.product-page__main {
  flex: 1;
  min-width: 0;
  padding: 16px;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
}

.product-page__filter {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 14px;
}

.product-page__dash {
  color: var(--sq-color-text-secondary);
}

.product-page__thumb {
  width: 40px;
  height: 40px;
  border-radius: var(--sq-radius-sm);
}

.product-page__thumb--empty {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
  background: var(--sq-color-bg);
}

.product-page__pager {
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
