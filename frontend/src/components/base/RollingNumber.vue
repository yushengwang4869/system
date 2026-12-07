<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'

interface Props {
  value: number
  duration?: number
  animate?: boolean
  formatter?: (value: number) => string
}

const props = withDefaults(defineProps<Props>(), {
  duration: 800,
  animate: true,
  formatter: undefined
})

const current = ref(props.value)
const display = computed(() => (props.formatter ? props.formatter(current.value) : String(current.value)))
let frame = 0

function cancel(): void {
  if (frame) cancelAnimationFrame(frame)
  frame = 0
}

function run(to: number): void {
  cancel()
  if (!props.animate) {
    current.value = to
    return
  }
  const from = current.value
  const start = performance.now()
  const tick = (now: number): void => {
    const progress = Math.min((now - start) / props.duration, 1)
    const eased = 1 - Math.pow(1 - progress, 3)
    current.value = from + (to - from) * eased
    if (progress < 1) {
      frame = requestAnimationFrame(tick)
    } else {
      frame = 0
      current.value = to
    }
  }
  frame = requestAnimationFrame(tick)
}

watch(
  () => props.value,
  (value) => run(value)
)

watch(
  () => props.animate,
  (animate) => {
    if (!animate) {
      cancel()
      current.value = props.value
    }
  }
)

onBeforeUnmount(cancel)
</script>

<template>
  <span class="rolling-number">{{ display }}</span>
</template>

<style scoped>
.rolling-number {
  font-variant-numeric: tabular-nums;
}
</style>
