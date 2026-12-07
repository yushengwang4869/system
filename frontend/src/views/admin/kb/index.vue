<script setup lang="ts">
import { Collection } from '@element-plus/icons-vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type UploadFile } from 'element-plus'

import { kbApi, type KbDoc } from '@/api/ai'
import PageState from '@/components/base/PageState.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'

const authStore = useAuthStore()
const isReadOnly = computed(() => authStore.user?.roleCode === 'OBSERVER')

const STATUS: Record<string, { label: string; type: 'info' | 'warning' | 'success' | 'danger' }> = {
  PENDING: { label: '待索引', type: 'info' },
  INDEXING: { label: '索引中', type: 'warning' },
  READY: { label: '可用', type: 'success' },
  FAILED: { label: '失败', type: 'danger' }
}
const SOURCE: Record<string, string> = {
  PRODUCT: '商品库',
  MANUAL: '产品手册',
  FAQ: 'FAQ',
  QUOTE: '历史报价'
}

const docs = ref<KbDoc[]>([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('')
const loading = ref(false)
const error = ref('')
const uploadVisible = ref(false)
const uploading = ref(false)
const file = ref<File | null>(null)
const form = reactive({ title: '', sourceType: 'MANUAL' })
let pollTimer: ReturnType<typeof setInterval> | undefined

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = await kbApi.page({ status: status.value || undefined, page: page.value, size })
    docs.value = result.records
    total.value = result.total
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '知识库加载失败'
  } finally {
    loading.value = false
  }
}

function startPolling(): void {
  stopPolling()
  pollTimer = setInterval(() => {
    void load().then(() => {
      if (!docs.value.some((doc) => ['PENDING', 'INDEXING'].includes(doc.status))) stopPolling()
    })
  }, 2000)
}

function stopPolling(): void {
  if (pollTimer !== undefined) {
    clearInterval(pollTimer)
    pollTimer = undefined
  }
}

function handleFileChange(uploadFile: UploadFile): void {
  file.value = uploadFile.raw ?? null
}

async function submitUpload(): Promise<void> {
  if (!file.value) {
    ElMessage.warning('请选择要上传的文档')
    return
  }
  const data = new FormData()
  data.append('file', file.value)
  data.append('title', form.title.trim())
  data.append('sourceType', form.sourceType)
  uploading.value = true
  try {
    await kbApi.upload(data)
    ElMessage.success('上传成功，正在后台建立索引')
    uploadVisible.value = false
    await load()
    startPolling()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '上传失败')
  } finally {
    uploading.value = false
  }
}

async function rebuild(doc?: KbDoc): Promise<void> {
  try {
    await kbApi.rebuild(doc?.id)
    ElMessage.success(doc ? '已提交重建' : '已提交全量重建')
    await load()
    startPolling()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '重建失败')
  }
}

async function remove(doc: KbDoc): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除文档「${doc.title}」？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await kbApi.remove(doc.id)
    ElMessage.success('已删除')
    await load()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '删除失败')
  }
}

function resetUpload(): void {
  form.title = ''
  form.sourceType = 'MANUAL'
  file.value = null
}

onMounted(() => {
  void load()
  startPolling()
})
onBeforeUnmount(stopPolling)
</script>

<template>
  <div class="kb-page">
    <div class="kb-page__head">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Collection /></el-icon></span>
          知识库
        </h1>
        <p>上传产品手册、FAQ 或历史报价，AI 智能选型实时引用向量检索结果。</p>
      </div>
      <div class="kb-page__actions">
        <el-button @click="load">刷新</el-button>
        <el-button v-if="!isReadOnly" @click="rebuild()">重建全部索引</el-button>
        <el-button v-if="!isReadOnly" type="primary" @click="uploadVisible = true">上传文档</el-button>
      </div>
    </div>

    <div class="kb-page__filter">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 180px" @change="load">
        <el-option v-for="(item, key) in STATUS" :key="key" :value="key" :label="item.label" />
      </el-select>
    </div>

    <PageState
      :loading="loading"
      :error="error"
      :empty="!loading && !docs.length"
      empty-text="还没有知识文档，先上传一份产品手册吧"
      :skeleton-rows="5"
      @retry="load"
    >
      <el-table :data="docs" size="default">
        <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
        <el-table-column label="来源" width="110">
          <template #default="{ row }">{{ SOURCE[row.sourceType] ?? row.sourceType }}</template>
        </el-table-column>
        <el-table-column label="状态" width="135">
          <template #default="{ row }">
            <div class="kb-status">
              <span
                class="sq-status-dot"
                :class="`sq-status-dot--${STATUS[row.status]?.type ?? 'info'}`"
              >
                <i
                  class="sq-status-dot__circle"
                  :class="{ 'is-pulsing': ['INDEXING', 'PENDING'].includes(row.status) }"
                />
                {{ STATUS[row.status]?.label ?? row.status }}
              </span>
              <el-progress
                v-if="['INDEXING', 'PENDING'].includes(row.status)"
                :percentage="row.status === 'INDEXING' ? 68 : 25"
                :indeterminate="true"
                :show-text="false"
                :stroke-width="4"
                status="warning"
                class="kb-status__bar"
              />
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="chunkCount" label="分块数" width="80" />
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="180">
          <template #default="{ row }">
            <el-text v-if="row.errorMsg" type="danger">{{ row.errorMsg }}</el-text>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="!isReadOnly" link type="primary" @click="rebuild(row)">重建</el-button>
            <el-button v-if="!isReadOnly" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageState>
    <el-pagination
      v-if="total > size"
      v-model:current-page="page"
      class="kb-page__pager"
      layout="prev, pager, next"
      :page-size="size"
      :total="total"
      @current-change="load"
    />

    <el-dialog v-model="uploadVisible" title="上传文档" width="480px" @closed="resetUpload">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="128" placeholder="默认使用文件名" />
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="form.sourceType" style="width: 100%">
            <el-option label="产品手册" value="MANUAL" />
            <el-option label="FAQ" value="FAQ" />
            <el-option label="历史报价" value="QUOTE" />
          </el-select>
        </el-form-item>
        <el-form-item label="文件">
          <el-upload
            :auto-upload="false"
            :limit="1"
            accept=".pdf,.docx,.md,.markdown,.txt"
            :on-change="handleFileChange"
            :on-remove="() => (file = null)"
          >
            <el-button>选择文件</el-button>
            <template #tip>
              <div class="el-upload__tip">支持 PDF / Word / Markdown / TXT，单个不超过 20MB</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitUpload">上传并索引</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.kb-page__head { display: flex; gap: 16px; align-items: flex-start; justify-content: space-between; margin-bottom: 16px; }
.kb-page__head h1 { font-size: 24px; }
.kb-page__head p { margin-top: 6px; color: var(--sq-color-text-secondary); }
.kb-page__actions { display: flex; gap: 8px; }
.kb-page__filter { display: flex; justify-content: flex-end; margin: 16px 0 10px; }
.kb-page__pager { justify-content: center; margin-top: 18px; }
.kb-status { display: flex; flex-direction: column; gap: 4px; }
.kb-status__bar { width: 96px; }
</style>
