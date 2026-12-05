import { defineStore } from 'pinia'
import { ref } from 'vue'

export const usePermissionStore = defineStore('permission', () => {
  const permissions = ref<string[]>([])

  function setPermissions(values: string[]): void {
    permissions.value = [...values]
  }

  function hasPermission(code: string): boolean {
    return permissions.value.includes(code)
  }

  function reset(): void {
    permissions.value = []
  }

  return {
    permissions,
    setPermissions,
    hasPermission,
    reset
  }
})
