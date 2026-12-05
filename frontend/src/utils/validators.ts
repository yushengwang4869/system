/**
 * 表单校验规则，与 tech.md 8.2 保持一致。
 */

export const USERNAME_PATTERN = /^[A-Za-z0-9_]{4,32}$/
export const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)[A-Za-z\d]{8,32}$/
export const PHONE_PATTERN = /^1[3-9]\d{9}$/

export function isUsername(value: string): boolean {
  return USERNAME_PATTERN.test(value)
}

export function isPassword(value: string): boolean {
  return PASSWORD_PATTERN.test(value)
}

export function isPhone(value: string): boolean {
  return PHONE_PATTERN.test(value)
}
