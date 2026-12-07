<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

interface Props {
  loading?: boolean
  /** 非空时展示错误态 */
  error?: string
  empty?: boolean
  /** 首次加载超过该时长才显示骨架屏，避免闪烁 */
  loadingDelay?: number
  skeletonRows?: number
  emptyText?: string
  /** 网络恢复且当前处于错误态时自动触发 retry */
  autoRetry?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  loading: false,
  error: '',
  empty: false,
  loadingDelay: 200,
  skeletonRows: 4,
  emptyText: '暂无数据',
  autoRetry: true
})

const emit = defineEmits<{
  retry: []
}>()

const showSkeleton = ref(false)
let loadingTimer: ReturnType<typeof setTimeout> | undefined

function clearLoadingTimer(): void {
  if (loadingTimer !== undefined) {
    clearTimeout(loadingTimer)
    loadingTimer = undefined
  }
}

function retry(): void {
  emit('retry')
}

function handleOnline(): void {
  if (props.autoRetry && props.error) {
    retry()
  }
}

watch(
  () => props.loading,
  (loading) => {
    clearLoadingTimer()
    showSkeleton.value = false
    if (loading) {
      loadingTimer = setTimeout(() => {
        showSkeleton.value = true
      }, props.loadingDelay)
    }
  },
  { immediate: true }
)

onMounted(() => window.addEventListener('online', handleOnline))
onBeforeUnmount(() => {
  clearLoadingTimer()
  window.removeEventListener('online', handleOnline)
})
</script>

<template>
  <div class="page-state">
    <el-skeleton
      v-if="loading && showSkeleton"
      class="page-state__skeleton"
      :rows="skeletonRows"
      animated
    />
    <el-result v-else-if="!loading && error" icon="error" title="加载失败" :sub-title="error">
      <template #extra>
        <el-button type="primary" @click="retry">重新加载</el-button>
      </template>
    </el-result>
    <el-empty v-else-if="!loading && empty" class="page-state__empty" :description="emptyText">
      <template #image>
        <svg class="page-state__svg" viewBox="0 0 160 112" fill="none" aria-hidden="true">
          <defs>
            <linearGradient id="sq-empty-bg" x1="20" y1="12" x2="140" y2="100" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stop-color="#e0edff" />
              <stop offset="100%" stop-color="#f0f9ff" />
            </linearGradient>
            <linearGradient id="sq-empty-accent" x1="52" y1="26" x2="112" y2="86" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stop-color="#2563eb" />
              <stop offset="100%" stop-color="#0ea5e9" />
            </linearGradient>
          </defs>
          <circle cx="80" cy="56" r="46" fill="url(#sq-empty-bg)" />
          <path d="M36 56h88M80 12v88" stroke="#bfdbfe" stroke-width="1" stroke-dasharray="3 3" />
          <rect x="44" y="34" width="72" height="46" rx="8" fill="#ffffff" stroke="#cbd5e1" stroke-width="1.5" />
          <rect x="54" y="45" width="32" height="6" rx="3" fill="url(#sq-empty-accent)" opacity="0.85" />
          <rect x="54" y="57" width="52" height="5" rx="2.5" fill="#e2e8f0" />
          <rect x="54" y="67" width="38" height="5" rx="2.5" fill="#e2e8f0" />
          <circle cx="116" cy="34" r="10" fill="url(#sq-empty-accent)" opacity="0.18" />
          <circle cx="116" cy="34" r="4" fill="url(#sq-empty-accent)" />
        </svg>
      </template>
      <slot name="empty-action" />
    </el-empty>
    <slot v-else-if="!loading" />
    <div v-else class="page-state__pending" aria-hidden="true" />
  </div>
</template>

<style scoped>
.page-state {
  width: 100%;
}

.page-state__skeleton {
  padding: var(--sq-space-lg);
  background: var(--sq-color-surface);
  border-radius: var(--sq-radius-md);
}

.page-state__svg {
  width: 148px;
  height: 104px;
}

.page-state__pending {
  min-height: 120px;
}
</style>
