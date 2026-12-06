<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, reactive, ref, watch } from 'vue'

import { quotationApi, type ShareVO } from '@/api/quotation'

const props = defineProps<{ modelValue: boolean; quotationId: number | null }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>()
const form = reactive({ expiresInHours: 72, maxVisits: 50 })
const saving = ref(false)
const result = ref<ShareVO | null>(null)
const fullUrl = computed(() => result.value ? `${window.location.origin}${result.value.url}` : '')

watch(() => props.modelValue, (visible) => {
  if (visible) {
    form.expiresInHours = 72
    form.maxVisits = 50
    result.value = null
  }
})

function close(): void {
  emit('update:modelValue', false)
}

async function createShare(): Promise<void> {
  if (!props.quotationId || saving.value) return
  saving.value = true
  try {
    result.value = await quotationApi.share(props.quotationId, { ...form })
  } catch {
    // 全局拦截器已提示
  } finally {
    saving.value = false
  }
}

async function copyUrl(): Promise<void> {
  try {
    await navigator.clipboard.writeText(fullUrl.value)
    ElMessage.success('分享链接已复制')
  } catch {
    ElMessage.warning('浏览器未授权剪贴板，请手动复制输入框中的链接')
  }
}
</script>

<template>
  <el-dialog :model-value="modelValue" title="生成分享链接" width="480px" @update:model-value="close">
    <el-form v-if="!result" label-width="110px">
      <el-form-item label="有效期（小时）">
        <el-input-number v-model="form.expiresInHours" :min="1" :precision="0" />
      </el-form-item>
      <el-form-item label="最大访问次数">
        <el-input-number v-model="form.maxVisits" :min="1" :precision="0" />
      </el-form-item>
      <el-alert type="info" :closable="false" title="客户免登录只读查看；过期或超次数后链接自动失效" />
    </el-form>
    <div v-else class="share-result">
      <el-input :model-value="fullUrl" readonly>
        <template #append><el-button @click="copyUrl">复制链接</el-button></template>
      </el-input>
      <p>有效期至 {{ result.expiresAt }}，最多访问 {{ result.maxVisits }} 次</p>
    </div>
    <template #footer>
      <el-button @click="close">关闭</el-button>
      <el-button v-if="!result" type="primary" :loading="saving" @click="createShare">生成链接</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.share-result p {
  margin-top: 12px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}
</style>
