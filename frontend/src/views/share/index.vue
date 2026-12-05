<script setup lang="ts">
import { useRoute } from 'vue-router'

import PagePlaceholder from '@/components/base/PagePlaceholder.vue'

const route = useRoute()
const shareToken = String(route.params.token ?? '')
</script>

<template>
  <PagePlaceholder
    title="报价分享"
    task="T65"
    :description="`分享 Token：${shareToken}；分享页将支持免登录只读与 PDF 下载。`"
  />
</template>
