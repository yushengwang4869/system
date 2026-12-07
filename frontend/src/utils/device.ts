/**
 * 设备与动效能力判断，用于首页/大屏在低端设备或用户偏好减少动效时降级。
 */
export function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false
  }
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export function isLowEndDevice(): boolean {
  if (prefersReducedMotion()) {
    return true
  }
  if (typeof navigator === 'undefined') {
    return false
  }
  const device = navigator as Navigator & { deviceMemory?: number }
  const cores = device.hardwareConcurrency ?? 8
  const memory = device.deviceMemory ?? 8
  return cores <= 4 || memory <= 4
}
