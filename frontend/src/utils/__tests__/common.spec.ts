import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { formatDate, formatDateTime } from '../date'
import { isLowEndDevice, prefersReducedMotion } from '../device'
import { parseFilename } from '../download'
import { clearToken, getToken, setToken } from '../storage'
import { isPassword, isPhone, isUsername } from '../validators'

describe('date utils', () => {
  it('格式化日期与时间，空值返回占位符', () => {
    expect(formatDate('2026-01-02T03:04:05')).toBe('2026-01-02')
    expect(formatDateTime('2026-01-02T03:04:05')).toBe('2026-01-02 03:04:05')
    expect(formatDate(null)).toBe('-')
    expect(formatDateTime(undefined)).toBe('-')
  })
})

describe('validators', () => {
  it('账号、密码与手机号规则与后端一致', () => {
    expect(isUsername('user_1')).toBe(true)
    expect(isUsername('ab')).toBe(false)
    expect(isPassword('abc12345')).toBe(true)
    expect(isPassword('abcdefgh')).toBe(false)
    expect(isPhone('13800000000')).toBe(true)
    expect(isPhone('12345')).toBe(false)
  })
})

describe('download utils', () => {
  it('解析 UTF-8 与普通文件名', () => {
    expect(parseFilename("attachment; filename*=UTF-8''%E6%8A%A5%E4%BB%B7.xlsx")).toBe('报价.xlsx')
    expect(parseFilename('attachment; filename="report.pdf"')).toBe('report.pdf')
    expect(parseFilename(undefined)).toBeNull()
  })
})

describe('storage utils', () => {
  beforeEach(() => localStorage.clear())

  it('Token 读写与清理', () => {
    expect(getToken()).toBe('')
    setToken('abc')
    expect(getToken()).toBe('abc')
    clearToken()
    expect(getToken()).toBe('')
  })
})

describe('device utils', () => {
  const originalMatchMedia = window.matchMedia
  const originalCores = navigator.hardwareConcurrency
  const originalMemory = (navigator as Navigator & { deviceMemory?: number }).deviceMemory

  beforeEach(() => {
    window.matchMedia = vi.fn().mockReturnValue({ matches: false }) as unknown as typeof window.matchMedia
    Object.defineProperty(navigator, 'hardwareConcurrency', { configurable: true, value: 8 })
    Object.defineProperty(navigator, 'deviceMemory', { configurable: true, value: 8 })
  })

  afterEach(() => {
    window.matchMedia = originalMatchMedia
    Object.defineProperty(navigator, 'hardwareConcurrency', { configurable: true, value: originalCores })
    Object.defineProperty(navigator, 'deviceMemory', { configurable: true, value: originalMemory })
  })

  it('读取系统减少动效偏好，但不再一刀切误判为低端设备', () => {
    expect(prefersReducedMotion()).toBe(false)
    window.matchMedia = vi.fn().mockReturnValue({ matches: true }) as unknown as typeof window.matchMedia
    expect(prefersReducedMotion()).toBe(true)
    expect(isLowEndDevice()).toBe(false)
  })

  it('仅极低核心或极低内存判定为低端设备', () => {
    expect(isLowEndDevice()).toBe(false)
    Object.defineProperty(navigator, 'hardwareConcurrency', { configurable: true, value: 4 })
    expect(isLowEndDevice()).toBe(false)
    Object.defineProperty(navigator, 'hardwareConcurrency', { configurable: true, value: 2 })
    expect(isLowEndDevice()).toBe(true)
  })
})
