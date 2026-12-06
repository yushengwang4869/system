<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import { computed, ref, watch } from 'vue'

import {
  quotationApi,
  type QuotationDetail,
  type VersionDiff,
  type VersionVO
} from '@/api/quotation'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'

const props = defineProps<{ modelValue: boolean; quotationId: number }>()
const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  rollback: [detail: QuotationDetail]
}>()
const permissionStore = usePermissionStore()
const canUpdate = computed(() => permissionStore.hasPermission('quotation:update'))
const canCreate = computed(() => permissionStore.hasPermission('quotation:create'))
const versions = ref<VersionVO[]>([])
const loading = ref(false)
const comparing = ref(false)
const changeSummary = ref('')
const from = ref<number>()
const to = ref<number>()
const diff = ref<VersionDiff | null>(null)
const typeLabels: Record<string, string> = {
  MANUAL: '手动', SUBMIT: '提交', APPROVE: '通过', CONVERT: '转单'
}

async function load(): Promise<void> {
  loading.value = true
  try {
    versions.value = await quotationApi.versions(props.quotationId)
    from.value = versions.value[1]?.versionNo ?? versions.value[0]?.versionNo
    to.value = versions.value[0]?.versionNo
    diff.value = null
  } finally {
    loading.value = false
  }
}

watch(() => props.modelValue, (visible) => {
  if (visible) void load()
})

async function createVersion(): Promise<void> {
  if (!canUpdate.value) return
  loading.value = true
  try {
    await quotationApi.createVersion(props.quotationId, changeSummary.value.trim())
    changeSummary.value = ''
    ElMessage.success('版本快照已生成')
    await load()
  } finally {
    loading.value = false
  }
}

async function compare(): Promise<void> {
  if (from.value === undefined || to.value === undefined) return
  comparing.value = true
  try {
    diff.value = await quotationApi.compareVersions(props.quotationId, from.value, to.value)
  } finally {
    comparing.value = false
  }
}

async function rollback(versionNo: number): Promise<void> {
  try {
    await ElMessageBox.confirm(`将以 v${versionNo} 快照新建草稿，原报价不变。`, '回滚为新草稿', {
      type: 'warning', confirmButtonText: '确认回滚', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  const detail = await quotationApi.rollback(props.quotationId, versionNo)
  emit('rollback', detail)
  emit('update:modelValue', false)
}

function formatValue(value: unknown): string {
  if (value === null || value === undefined || value === '') return '-'
  return typeof value === 'object' ? JSON.stringify(value) : String(value)
}
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    title="报价版本"
    size="760px"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="canUpdate" class="version-create">
      <el-input v-model="changeSummary" maxlength="512" placeholder="变更摘要（可选）" />
      <el-button type="primary" :loading="loading" @click="createVersion">生成快照</el-button>
    </div>
    <el-table v-loading="loading" :data="versions" row-key="id" max-height="300">
      <el-table-column prop="versionNo" label="版本" width="65">
        <template #default="{ row }">v{{ row.versionNo }}</template>
      </el-table-column>
      <el-table-column label="类型" width="70">
        <template #default="{ row }">{{ typeLabels[row.versionType] ?? row.versionType }}</template>
      </el-table-column>
      <el-table-column prop="changeSummary" label="摘要" min-width="130" show-overflow-tooltip />
      <el-table-column prop="createdByName" label="创建人" width="85" />
      <el-table-column label="时间" width="150">
        <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column v-if="canCreate" label="操作" width="80">
        <template #default="{ row }">
          <el-button link type="primary" @click="rollback(row.versionNo)">回滚</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="version-compare">
      <el-select v-model="from" placeholder="原版本" style="width: 120px">
        <el-option v-for="item in versions" :key="item.id" :value="item.versionNo" :label="`v${item.versionNo}`" />
      </el-select>
      <span>对比</span>
      <el-select v-model="to" placeholder="目标版本" style="width: 120px">
        <el-option v-for="item in versions" :key="item.id" :value="item.versionNo" :label="`v${item.versionNo}`" />
      </el-select>
      <el-button :loading="comparing" :disabled="from === undefined || to === undefined" @click="compare">
        查看差异
      </el-button>
    </div>

    <template v-if="diff">
      <h3>v{{ diff.from }} → v{{ diff.to }} 的整单变化</h3>
      <el-table :data="diff.fields" size="small" empty-text="整单字段无变化">
        <el-table-column prop="field" label="字段" width="130" />
        <el-table-column label="原值" min-width="130">
          <template #default="{ row }">{{ formatValue(row.from) }}</template>
        </el-table-column>
        <el-table-column label="新值" min-width="130">
          <template #default="{ row }">{{ formatValue(row.to) }}</template>
        </el-table-column>
      </el-table>
      <h3>明细变化</h3>
      <el-table :data="diff.items" size="small" empty-text="明细无变化">
        <el-table-column prop="productName" label="商品" min-width="150" />
        <el-table-column prop="type" label="变化" width="100" />
        <el-table-column label="字段变化" min-width="240">
          <template #default="{ row }">
            <div v-for="field in row.fields" :key="field.field">
              {{ field.field }}：{{ formatValue(field.from) }} → {{ formatValue(field.to) }}
            </div>
          </template>
        </el-table-column>
      </el-table>
    </template>
  </el-drawer>
</template>

<style scoped>
.version-create,
.version-compare {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 18px;
}

.version-compare {
  margin-top: 24px;
}

h3 {
  margin: 22px 0 12px;
  font-size: 15px;
}
</style>
