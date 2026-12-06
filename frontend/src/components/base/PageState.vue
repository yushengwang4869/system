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
    <el-empty v-else-if="!loading && empty" :description="emptyText">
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

.page-state__pending {
  min-height: 120px;
}
</style>
