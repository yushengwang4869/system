<script setup lang="ts">
import { Box } from '@element-plus/icons-vue'
import { computed } from 'vue'

import type { ProductVO } from '@/api/product'
import { formatMoney } from '@/utils/money'

const props = defineProps<{ product: ProductVO }>()
defineEmits<{ select: [product: ProductVO] }>()

const GRADIENTS = [
  'linear-gradient(135deg, #2563eb 0%, #38bdf8 100%)',
  'linear-gradient(135deg, #0f766e 0%, #2dd4bf 100%)',
  'linear-gradient(135deg, #6d28d9 0%, #a78bfa 100%)',
  'linear-gradient(135deg, #b45309 0%, #fbbf24 100%)'
]

const placeholderBg = computed(
  () => GRADIENTS[Math.abs(props.product.categoryId || props.product.id) % GRADIENTS.length]
)
</script>

<template>
  <article class="product-card" @click="$emit('select', product)">
    <div class="product-card__image" :style="product.imageUrl ? undefined : { background: placeholderBg }">
      <img v-if="product.imageUrl" :src="product.imageUrl" :alt="product.name" />
      <template v-else>
        <el-icon class="product-card__placeholder-icon"><Box /></el-icon>
        <span>{{ product.name.slice(0, 2) }}</span>
      </template>
    </div>
    <div class="product-card__body">
      <h3>{{ product.name }}</h3>
      <p class="product-card__meta">{{ product.categoryName }} · {{ product.unit }}</p>
      <p class="product-card__tags">{{ product.tags || '应急救援标准装备' }}</p>
      <div class="product-card__extra">
        编码 {{ product.code }} · 查看阶梯价与规格参数 →
      </div>
      <div class="product-card__footer">
        <strong>{{ formatMoney(product.basePrice) }}</strong>
        <span>起订 {{ product.minQty }}</span>
      </div>
    </div>
  </article>
</template>

<style scoped>
.product-card {
  display: flex;
  gap: 14px;
  padding: 14px;
  cursor: pointer;
  background: var(--sq-color-surface);
  border: 1px solid #e6ecf5;
  border-radius: var(--sq-radius-md);
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.product-card:hover {
  border-color: #93c5fd;
  transform: translateY(-2px);
  box-shadow: var(--sq-shadow-hover);
}

.product-card__image {
  display: flex;
  flex: 0 0 78px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  height: 78px;
  overflow: hidden;
  font-size: 14px;
  font-weight: 700;
  color: #ffffff;
  background: var(--sq-color-primary-soft);
  border-radius: var(--sq-radius-sm);
}

.product-card__placeholder-icon {
  font-size: 20px;
  opacity: 0.92;
}

.product-card__image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.28s ease;
}

.product-card:hover .product-card__image img {
  transform: scale(1.06);
}

.product-card__body {
  flex: 1;
  min-width: 0;
}

.product-card__body h3 {
  overflow: hidden;
  font-size: 15px;
  color: #0f172a;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__meta,
.product-card__tags {
  margin-top: 4px;
  overflow: hidden;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__extra {
  max-height: 0;
  overflow: hidden;
  opacity: 0;
  font-size: 11px;
  color: var(--sq-color-primary);
  transition: max-height 0.22s ease, opacity 0.22s ease, margin-top 0.22s ease;
}

.product-card:hover .product-card__extra {
  max-height: 22px;
  margin-top: 5px;
  opacity: 1;
}

.product-card__footer {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-top: 10px;
}

.product-card__footer strong {
  font-size: 17px;
  color: var(--sq-color-danger);
  font-variant-numeric: tabular-nums;
}

.product-card__footer span {
  font-size: 12px;
  color: var(--sq-color-text-secondary);
  white-space: nowrap;
}
</style>
