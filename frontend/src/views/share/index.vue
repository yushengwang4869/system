<script setup lang="ts">
import { isAxiosError } from 'axios'
import { ElMessage } from 'element-plus'
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { shareApi, type SharedQuotationVO } from '@/api/share'
import PageState from '@/components/base/PageState.vue'
import { formatDate } from '@/utils/date'
import { downloadBlob, parseFilename } from '@/utils/download'
import { formatMoney } from '@/utils/money'

const route = useRoute()
const quotation = ref<SharedQuotationVO | null>(null)
const loading = ref(false)
const downloading = ref(false)
const invalid = ref(false)
const error = ref('')

function isInvalidError(reason: unknown): boolean {
  return isAxiosError(reason) && [404, 409].includes(reason.response?.status ?? 0)
}

async function load(): Promise<void> {
  loading.value = true
  invalid.value = false
  error.value = ''
  quotation.value = null
  try {
    quotation.value = await shareApi.detail(String(route.params.token ?? ''))
  } catch (reason) {
    if (isInvalidError(reason)) {
      invalid.value = true
    } else {
      error.value = '网络异常或服务暂时不可用，请稍后重试'
    }
  } finally {
    loading.value = false
  }
}

async function downloadPdf(): Promise<void> {
  if (downloading.value) return
  downloading.value = true
  try {
    const response = await shareApi.exportPdf(String(route.params.token ?? ''))
    const filename = parseFilename(response.headers['content-disposition'] as string | undefined)
    downloadBlob(response.data, filename ?? `${quotation.value?.quoteNo ?? '报价单'}.pdf`)
    ElMessage.success('PDF 已开始下载')
  } catch (reason) {
    if (isInvalidError(reason)) {
      invalid.value = true
      quotation.value = null
    } else {
      ElMessage.error('PDF 下载失败，请稍后重试')
    }
  } finally {
    downloading.value = false
  }
}

watch(() => route.params.token, () => void load(), { immediate: true })
</script>

<template>
  <main class="share-page">
    <div class="share-container">
      <PageState :loading="loading" :error="error" :skeleton-rows="7" @retry="load">
        <el-result
          v-if="invalid"
          class="share-invalid"
          icon="warning"
          title="链接已失效"
          sub-title="链接不存在、已过期或已达到访问上限，请联系报价提供方重新分享"
        />
        <article v-else-if="quotation" class="share-card">
          <header class="share-header">
            <div>
              <span class="share-accent" />
              <p class="share-company">{{ quotation.companyName }}</p>
              <h1>{{ quotation.title }}</h1>
              <p v-if="quotation.companyPhone" class="share-phone">
                公司电话：{{ quotation.companyPhone }}
              </p>
            </div>
            <el-button class="share-download-btn" type="primary" :loading="downloading" @click="downloadPdf">
              下载 PDF
            </el-button>
          </header>

          <section class="share-meta" aria-label="报价信息">
            <div><span>报价单号</span><strong>{{ quotation.quoteNo }}</strong></div>
            <div><span>客户单位</span><strong>{{ quotation.customerName }}</strong></div>
            <div><span>有效期</span><strong>{{ formatDate(quotation.validUntil) }}</strong></div>
          </section>

          <el-table :data="quotation.items" class="share-items" max-height="480" row-key="id">
            <el-table-column prop="productName" label="商品名称" min-width="180" />
            <el-table-column prop="unit" label="单位" width="70" align="center" />
            <el-table-column prop="qty" label="数量" width="80" align="right" />
            <el-table-column label="阶梯价" width="120" align="right">
              <template #default="{ row }">{{ formatMoney(row.listPrice) }}</template>
            </el-table-column>
            <el-table-column label="行折扣" width="90" align="right">
              <template #default="{ row }">{{ row.discountRate.toFixed(3) }}</template>
            </el-table-column>
            <el-table-column label="折后单价" width="120" align="right">
              <template #default="{ row }">{{ formatMoney(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="小计" min-width="130" align="right">
              <template #default="{ row }">{{ formatMoney(row.subtotal) }}</template>
            </el-table-column>
          </el-table>

          <footer class="share-summary">
            <span>共 {{ quotation.items.length }} 项 · 整单折扣 {{ quotation.discountRate.toFixed(3) }}</span>
            <div>含税总价 <strong>{{ formatMoney(quotation.finalAmount) }}</strong></div>
          </footer>

          <div class="share-watermark">本报价由智选报价云生成 · 仅供商务确认使用</div>
        </article>
      </PageState>
    </div>
  </main>
</template>

<style scoped>
.share-page {
  min-height: 100vh;
  padding: 40px 24px;
  background: linear-gradient(180deg, #eef4ff 0%, var(--sq-color-bg) 260px);
}

.share-container {
  width: min(1120px, 100%);
  margin: 0 auto;
}

.share-card,
.share-invalid {
  overflow: hidden;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-lg);
  box-shadow: 0 12px 36px rgb(15 23 42 / 8%);
}

.share-header {
  display: flex;
  gap: 24px;
  align-items: flex-start;
  justify-content: space-between;
  padding: 32px;
}

.share-accent {
  display: block;
  width: 48px;
  height: 4px;
  margin-bottom: 12px;
  border-radius: 999px;
  background: var(--sq-gradient-primary);
}

.share-company {
  margin-bottom: 10px;
  color: var(--sq-color-primary);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 2px;
}

.share-header h1 {
  font-size: 26px;
  line-height: 1.4;
}

.share-phone {
  margin-top: 10px;
  color: var(--sq-color-text-secondary);
}

.share-meta {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin: 0 32px 24px;
  padding: 20px;
  background: var(--sq-color-bg);
  border-radius: var(--sq-radius-md);
}

.share-meta div {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.share-meta span {
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.share-meta strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.share-items {
  width: 100%;
}

.share-summary {
  display: flex;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  padding: 24px 32px;
  color: var(--sq-color-text-secondary);
}

.share-summary strong {
  margin-left: 12px;
  color: var(--sq-color-danger);
  font-size: 26px;
}

.share-watermark {
  padding: 12px 32px;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
  background: var(--sq-color-bg-soft);
  border-top: 1px solid #eef2f7;
}

@media (max-width: 640px) {
  .share-page {
    padding: 16px 12px 76px;
  }

  .share-header,
  .share-summary {
    flex-direction: column;
    align-items: stretch;
    padding: 20px;
  }

  .share-download-btn {
    position: fixed;
    right: 16px;
    bottom: 16px;
    left: 16px;
    z-index: 30;
    height: 44px;
    box-shadow: 0 10px 24px rgba(37, 99, 235, 0.35);
  }

  .share-header h1 {
    font-size: 21px;
  }

  .share-meta {
    grid-template-columns: 1fr;
    gap: 16px;
    margin: 0 20px 20px;
  }

  .share-summary strong {
    display: block;
    margin: 8px 0 0;
  }
}
</style>
