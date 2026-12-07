<script setup lang="ts">
import type { ProductVO } from '@/api/product'
import { formatMoney } from '@/utils/money'

defineProps<{ product: ProductVO }>()
defineEmits<{ select: [product: ProductVO] }>()
</script>

<template>
  <article class="product-card" @click="$emit('select', product)">
    <div class="product-card__image">
      <img v-if="product.imageUrl" :src="product.imageUrl" :alt="product.name" />
      <span v-else>{{ product.name.slice(0, 2) }}</span>
    </div>
    <div class="product-card__body">
      <h3>{{ product.name }}</h3>
      <p class="product-card__meta">{{ product.categoryName }} · {{ product.unit }}</p>
      <p class="product-card__tags">{{ product.tags || '暂无卖点标签' }}</p>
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
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.product-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--sq-shadow-card);
}

.product-card__image {
  display: flex;
  flex: 0 0 74px;
  align-items: center;
  justify-content: center;
  height: 74px;
  overflow: hidden;
  font-size: 20px;
  font-weight: 600;
  color: var(--sq-color-primary);
  background: var(--sq-color-primary-soft);
  border-radius: var(--sq-radius-sm);
}

.product-card__image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.product-card__body {
  min-width: 0;
}

.product-card__body h3 {
  overflow: hidden;
  font-size: 15px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__meta,
.product-card__tags {
  margin-top: 5px;
  overflow: hidden;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__footer {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-top: 10px;
}

.product-card__footer strong {
  font-size: 17px;
  color: var(--sq-color-danger);
}

.product-card__footer span {
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}
</style>
