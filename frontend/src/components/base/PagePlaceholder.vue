<script setup lang="ts">
interface Props {
  title: string
  description?: string
  task?: string
}

withDefaults(defineProps<Props>(), {
  description: '页面骨架已就绪，业务功能待后续任务实现。',
  task: ''
})
</script>

<template>
  <section class="page-placeholder">
    <h2 class="page-placeholder__title">{{ title }}</h2>
    <p class="page-placeholder__desc">{{ description }}</p>
    <el-tag v-if="task" type="info">待实现：{{ task }}</el-tag>
  </section>
</template>

<style scoped>
.page-placeholder {
  padding: 32px;
  background: var(--sq-color-surface);
  border-radius: var(--sq-radius-md);
  box-shadow: var(--sq-shadow-card);
}

.page-placeholder__title {
  font-size: 20px;
  font-weight: 600;
}

.page-placeholder__desc {
  margin: 12px 0 20px;
  color: var(--sq-color-text-secondary);
  line-height: 1.7;
}
</style>
