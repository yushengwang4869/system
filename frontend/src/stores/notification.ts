import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useNotificationStore = defineStore('notification', () => {
  const unreadCount = ref(0)

  function setUnreadCount(value: number): void {
    unreadCount.value = Math.max(0, value)
  }

  function increase(): void {
    unreadCount.value += 1
  }

  function clear(): void {
    unreadCount.value = 0
  }

  return {
    unreadCount,
    setUnreadCount,
    increase,
    clear
  }
})
