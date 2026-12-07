<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import PageErrorBoundary from '@/components/base/PageErrorBoundary.vue'

const router = useRouter()
const offline = ref(!navigator.onLine)
const progress = ref(0)
const progressVisible = ref(false)
let progressTimer: ReturnType<typeof setInterval> | undefined
let hideTimer: ReturnType<typeof setTimeout> | undefined

function stopProgressTimers(): void {
  if (progressTimer !== undefined) {
    clearInterval(progressTimer)
    progressTimer = undefined
  }
  if (hideTimer !== undefined) {
    clearTimeout(hideTimer)
    hideTimer = undefined
  }
}

function startProgress(): void {
  stopProgressTimers()
  progressVisible.value = true
  progress.value = 0.18
  progressTimer = setInterval(() => {
    progress.value = Math.min(progress.value + (0.88 - progress.value) * 0.25, 0.88)
  }, 80)
}

function finishProgress(): void {
  stopProgressTimers()
  if (!progressVisible.value) return
  progress.value = 1
  hideTimer = setTimeout(() => {
    progressVisible.value = false
    progress.value = 0
  }, 220)
}

const removeBefore = router.beforeEach(() => {
  startProgress()
})
const removeAfter = router.afterEach(() => {
  finishProgress()
})
const removeError = router.onError(() => {
  finishProgress()
})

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
  stopProgressTimers()
  removeBefore()
  removeAfter()
  removeError()
  window.removeEventListener('offline', handleOffline)
  window.removeEventListener('online', handleOnline)
})
</script>

<template>
  <div
    v-show="progressVisible"
    class="route-progress"
    :style="{ transform: `scaleX(${progress})` }"
    aria-hidden="true"
  />
  <div v-if="offline" class="network-notice" role="alert">
    网络已断开，请检查网络连接；恢复后将自动重试
  </div>
  <PageErrorBoundary>
    <router-view />
  </PageErrorBoundary>
</template>

<style scoped>
.route-progress {
  position: fixed;
  z-index: 4100;
  top: 0;
  left: 0;
  width: 100%;
  height: 2px;
  background: linear-gradient(90deg, #2563eb, #38bdf8, #818cf8);
  transform-origin: left center;
  transition: transform 0.16s ease-out;
  pointer-events: none;
}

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
