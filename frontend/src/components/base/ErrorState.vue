<script setup lang="ts">
import { HomeFilled } from '@element-plus/icons-vue'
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
    <div class="error-state__grid" aria-hidden="true" />
    <div class="error-state__glow" aria-hidden="true" />
    <div class="error-state__card">
      <span class="error-state__eyebrow">SMARTQUOTE SYSTEM</span>
      <p class="error-state__code">{{ code }}</p>
      <h2 class="error-state__title">{{ title }}</h2>
      <p class="error-state__desc">{{ description }}</p>
      <el-button type="primary" size="large" @click="router.push('/home')">
        <el-icon><HomeFilled /></el-icon>
        返回首页
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.error-state {
  position: relative;
  display: flex;
  min-height: 100vh;
  align-items: center;
  justify-content: center;
  padding: 24px;
  overflow: hidden;
  background: linear-gradient(150deg, #f0f6ff 0%, #f8fafc 55%, #eef2ff 100%);
}

.error-state__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(37, 99, 235, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(37, 99, 235, 0.06) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 50% 50%, #000 30%, transparent 78%);
}

.error-state__glow {
  position: absolute;
  width: 420px;
  height: 420px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(56, 189, 248, 0.22), transparent 68%);
  pointer-events: none;
}

.error-state__card {
  position: relative;
  z-index: 1;
  display: flex;
  max-width: 460px;
  width: 100%;
  flex-direction: column;
  align-items: center;
  padding: 44px 36px;
  text-align: center;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid #e2e8f0;
  border-radius: var(--sq-radius-xl);
  box-shadow: 0 24px 56px rgba(15, 23, 42, 0.08);
}

.error-state__eyebrow {
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--sq-color-primary-soft);
  color: var(--sq-color-primary);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 2px;
}

.error-state__code {
  margin-top: 12px;
  font-size: 84px;
  line-height: 1;
  font-weight: 800;
  letter-spacing: -2px;
  background: var(--sq-gradient-primary);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.error-state__title {
  margin-top: 12px;
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
}

.error-state__desc {
  margin: 10px 0 24px;
  color: var(--sq-color-text-secondary);
  line-height: 1.7;
}
</style>
