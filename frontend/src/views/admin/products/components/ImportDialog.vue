<script setup lang="ts">
import { ElMessage, type UploadFile } from 'element-plus'
import { ref } from 'vue'

import { productApi, type ImportResultVO } from '@/api/product'

defineProps<{
  modelValue: boolean
  canExport: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  imported: []
}>()

const file = ref<File | null>(null)
const importing = ref(false)
const downloading = ref(false)
const result = ref<ImportResultVO | null>(null)
const error = ref('')

function handleChange(uploadFile: UploadFile): void {
  file.value = uploadFile.raw ?? null
  error.value = ''
}

function reset(): void {
  file.value = null
  result.value = null
  error.value = ''
}

async function downloadTemplate(): Promise<void> {
  downloading.value = true
  try {
    await productApi.downloadTemplate()
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '模板下载失败')
  } finally {
    downloading.value = false
  }
}

async function submit(): Promise<void> {
  if (!file.value) {
    error.value = '请选择要导入的 Excel 文件'
    return
  }
  importing.value = true
  error.value = ''
  try {
    const response = await productApi.importProducts(file.value)
    result.value = response
    if (response.errors.length) {
      error.value = `共 ${response.total} 行，${response.errors.length} 处错误，请修正后重新导入`
    } else {
      ElMessage.success(`导入成功，共 ${response.successCount} 条`)
      emit('imported')
    }
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '导入失败'
  } finally {
    importing.value = false
  }
}

function close(): void {
  emit('update:modelValue', false)
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="批量导入商品"
    width="640px"
    @update:model-value="emit('update:modelValue', $event)"
    @closed="reset"
  >
    <el-alert
      type="info"
      :closable="false"
      title="请先下载模板，按模板表头填写后上传；任意一行校验失败时整批不会写入。"
    />
    <div class="import-dialog__body">
      <div class="import-dialog__actions">
        <el-button v-if="canExport" :loading="downloading" @click="downloadTemplate">
          下载导入模板
        </el-button>
        <el-upload
          :auto-upload="false"
          :limit="1"
          accept=".xlsx,.xls"
          :on-change="handleChange"
          :on-remove="() => (file = null)"
        >
          <el-button type="primary" plain>选择 Excel 文件</el-button>
          <template #tip>
            <div class="el-upload__tip">支持 xlsx / xls，单次最多 1000 行</div>
          </template>
        </el-upload>
      </div>

      <el-alert v-if="error" :title="error" type="error" :closable="false" class="import-dialog__error" />

      <div v-if="result" class="import-dialog__result">
        <p>
          有效数据 <b>{{ result.total }}</b> 行，成功写入 <b>{{ result.successCount }}</b> 条。
        </p>
        <el-table v-if="result.errors.length" :data="result.errors" size="small" max-height="260">
          <el-table-column prop="rowNum" label="行号" width="80" />
          <el-table-column prop="field" label="字段" width="120" />
          <el-table-column prop="message" label="错误原因" min-width="220" />
        </el-table>
      </div>
    </div>

    <template #footer>
      <el-button @click="close">关闭</el-button>
      <el-button type="primary" :loading="importing" :disabled="!!result && !result.errors.length" @click="submit">
        开始导入
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.import-dialog__body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 14px;
}

.import-dialog__actions {
  display: flex;
  align-items: center;
  gap: 16px;
}

.import-dialog__error {
  flex-shrink: 0;
}

.import-dialog__result p {
  margin-bottom: 10px;
  color: var(--sq-color-text-secondary);
}
</style>
