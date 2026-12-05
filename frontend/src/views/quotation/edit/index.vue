<script setup lang="ts">
import { useRoute } from 'vue-router'

import PagePlaceholder from '@/components/base/PagePlaceholder.vue'

const route = useRoute()
const quotationId = String(route.params.id ?? '')
</script>

<template>
  <PagePlaceholder
    :title="`报价编辑 #${quotationId}`"
    task="T36"
    description="报价编辑将包含明细、算价、版本、导出、分享与提交审批。"
  />
</template>
