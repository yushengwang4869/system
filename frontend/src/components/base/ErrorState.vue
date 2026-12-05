<script setup lang="ts">
import { useRouter } from 'vue-router'

interface Props {
  code: string
  title: string
  description?: string
}

withDefaults(defineProps<Props>(), {
  description: '请稍后重试，或返回首页继续操作。'
})

const router = useRouter()
</script>

<template>
  <div class="error-state">
    <p class="error-state__code">{{ code }}</p>
    <h2 class="error-state__title">{{ title }}</h2>
    <p class="error-state__desc">{{ description }}</p>
    <el-button type="primary" @click="router.push('/home')">返回首页</el-button>
  </div>
</template>

<style scoped>
.error-state {
  display: flex;
  min-height: 100vh;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  background: var(--sq-color-bg);
}

.error-state__code {
  font-size: 72px;
  font-weight: 700;
  color: var(--sq-color-primary);
}

.error-state__title {
  font-size: 22px;
}

.error-state__desc {
  margin-bottom: 12px;
  color: var(--sq-color-text-secondary);
}
</style>
