/**
 * 设备与动效能力判断：
 * - prefersReducedMotion 用于粒子背景/重动效降级为静态呈现，不直接一刀切禁用业务数字或图表过渡
 * - isLowEndDevice 仅针对极低端设备（<=2 核或 <=2GB 内存）关闭默认动画
 */
export function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false
  }
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export function isLowEndDevice(): boolean {
  if (typeof navigator === 'undefined') {
    return false
  }
  const device = navigator as Navigator & { deviceMemory?: number }
  const cores = device.hardwareConcurrency ?? 8
  const memory = device.deviceMemory ?? 8
  return cores <= 2 || memory <= 2
}
