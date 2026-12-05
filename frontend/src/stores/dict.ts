import { defineStore } from 'pinia'
import { ref } from 'vue'

export interface DictItem {
  key: string
  label: string
  sort: number
}

export const useDictStore = defineStore('dict', () => {
  const dicts = ref<Record<string, DictItem[]>>({})

  function setDict(name: string, items: DictItem[]): void {
    dicts.value = { ...dicts.value, [name]: items }
  }

  function getDict(name: string): DictItem[] {
    return dicts.value[name] ?? []
  }

  function reset(): void {
    dicts.value = {}
  }

  return {
    dicts,
    setDict,
    getDict,
    reset
  }
})
