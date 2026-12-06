<script setup lang="ts">
import { onErrorCaptured, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const failed = ref(false)

onErrorCaptured((error) => {
  failed.value = true
  console.error('页面渲染异常', error)
  return false
})

watch(
  () => route.fullPath,
  () => {
    failed.value = false
  }
)

function retry(): void {
  failed.value = false
}

function goHome(): void {
  void router.push('/home')
}
</script>

<template>
  <div v-if="failed" class="page-error" role="alert">
    <p class="page-error__code">ERROR</p>
    <h2 class="page-error__title">页面加载失败</h2>
    <p class="page-error__desc">页面发生异常，请重试；若多次失败，请联系管理员。</p>
    <div class="page-error__actions">
      <el-button type="primary" @click="retry">重新加载</el-button>
      <el-button @click="goHome">返回首页</el-button>
    </div>
  </div>
  <slot v-else />
</template>

<style scoped>
.page-error {
  display: flex;
  min-height: 320px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: var(--sq-space-xl);
  text-align: center;
  background: var(--sq-color-surface);
  border-radius: var(--sq-radius-md);
}

.page-error__code {
  color: var(--sq-color-danger);
  font-size: 36px;
  font-weight: 700;
}

.page-error__title {
  font-size: 22px;
}

.page-error__desc {
  color: var(--sq-color-text-secondary);
}

.page-error__actions {
  display: flex;
  gap: 12px;
  margin-top: 8px;
}
</style>
