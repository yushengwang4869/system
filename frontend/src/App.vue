<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onBeforeUnmount, onMounted, ref } from 'vue'

import PageErrorBoundary from '@/components/base/PageErrorBoundary.vue'

const offline = ref(!navigator.onLine)

function handleOffline(): void {
  offline.value = true
}

function handleOnline(): void {
  offline.value = false
  ElMessage.success('网络已恢复')
}

onMounted(() => {
  window.addEventListener('offline', handleOffline)
  window.addEventListener('online', handleOnline)
})

onBeforeUnmount(() => {
  window.removeEventListener('offline', handleOffline)
  window.removeEventListener('online', handleOnline)
})
</script>

<template>
  <div v-if="offline" class="network-notice" role="alert">
    网络已断开，请检查网络连接；恢复后将自动重试
  </div>
  <PageErrorBoundary>
    <router-view />
  </PageErrorBoundary>
</template>

<style scoped>
.network-notice {
  position: fixed;
  z-index: 4000;
  top: 0;
  right: 0;
  left: 0;
  padding: 10px 16px;
  color: #ffffff;
  font-size: 14px;
  line-height: 20px;
  text-align: center;
  background: var(--sq-color-danger);
}
</style>
