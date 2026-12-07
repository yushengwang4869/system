<script setup lang="ts">
import { Stamp } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'

import { approvalApi, type ApprovalFlowDetail, type ApprovalTask } from '@/api/approval'
import PageState from '@/components/base/PageState.vue'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'
import { formatMoney } from '@/utils/money'

type TabName = 'todo' | 'done'

const FLOW_STATUS_LABEL: Record<string, string> = {
  PENDING: '审批中',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  TIMEOUT: '已超时'
}
const FLOW_STATUS_TAG: Record<string, 'warning' | 'success' | 'danger' | 'info'> = {
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  TIMEOUT: 'info'
}
const ACTION_LABEL = FLOW_STATUS_LABEL
const ACTION_TAG = FLOW_STATUS_TAG
const TIMELINE_TYPE: Record<string, 'primary' | 'success' | 'danger' | 'warning' | 'info'> = {
  PENDING: 'primary',
  APPROVED: 'success',
  REJECTED: 'danger',
  TIMEOUT: 'warning'
}
const ROLE_LABEL: Record<string, string> = {
  SALES: '销售',
  MANAGER: '主管',
  ADMIN: '管理员',
  CUSTOMER: '客户',
  VIEWER: '访客'
}

const permissionStore = usePermissionStore()
const canApprove = computed(() => permissionStore.hasPermission('approval:approve'))
const canReject = computed(() => permissionStore.hasPermission('approval:reject'))

const tab = ref<TabName>('todo')
const records = ref<ApprovalTask[]>([])
const todoCount = ref(0)
const doneCount = ref(0)
const loading = ref(false)
const error = ref('')
const pagination = reactive({ page: 1, size: 10, total: 0 })
const nowTs = ref(Date.now())
let tickTimer: ReturnType<typeof setInterval> | undefined

const actionDialog = reactive({
  visible: false,
  mode: 'approve' as 'approve' | 'reject',
  taskId: 0,
  quoteNo: '',
  comment: ''
})
const submitting = ref(false)

const flowVisible = ref(false)
const flowLoading = ref(false)
const flowError = ref('')
const flow = ref<ApprovalFlowDetail | null>(null)
const flowId = ref(0)

function deadlineMeta(deadline?: string): { text: string; urgent: boolean; expired: boolean } {
  if (!deadline) return { text: '-', urgent: false, expired: false }
  const target = dayjs(deadline).valueOf()
  if (!Number.isFinite(target)) return { text: formatDateTime(deadline), urgent: false, expired: false }
  const diffMs = target - nowTs.value
  if (diffMs <= 0) {
    return { text: '已超时', urgent: true, expired: true }
  }
  const totalMin = Math.floor(diffMs / 60000)
  const hours = Math.floor(totalMin / 60)
  const mins = totalMin % 60
  if (hours >= 24) {
    const days = Math.floor(hours / 24)
    return { text: `剩 ${days} 天 ${hours % 24} 小时`, urgent: false, expired: false }
  }
  return {
    text: `剩 ${hours}h ${String(mins).padStart(2, '0')}m`,
    urgent: diffMs < 2 * 3600 * 1000,
    expired: false
  }
}

async function loadTabCounts(): Promise<void> {
  try {
    const [todoRes, doneRes] = await Promise.all([
      approvalApi.todo(1, 1),
      approvalApi.done(1, 1)
    ])
    todoCount.value = todoRes.total
    doneCount.value = doneRes.total
  } catch {
    // 非阻塞统计
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const result = tab.value === 'todo'
      ? await approvalApi.todo(pagination.page, pagination.size)
      : await approvalApi.done(pagination.page, pagination.size)
    records.value = result.records
    pagination.total = result.total
    if (tab.value === 'todo') {
      todoCount.value = result.total
    } else {
      doneCount.value = result.total
    }
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '审批列表加载失败'
  } finally {
    loading.value = false
  }
}

function changeTab(name: string | number): void {
  tab.value = name === 'done' ? 'done' : 'todo'
  pagination.page = 1
  void load()
}

function openAction(row: ApprovalTask, mode: 'approve' | 'reject'): void {
  Object.assign(actionDialog, {
    visible: true,
    mode,
    taskId: row.id,
    quoteNo: row.quoteNo,
    comment: ''
  })
}

async function submitAction(): Promise<void> {
  const comment = actionDialog.comment.trim()
  if (actionDialog.mode === 'reject' && comment.length < 5) {
    ElMessage.warning('驳回意见至少 5 个字')
    return
  }
  submitting.value = true
  try {
    if (actionDialog.mode === 'approve') {
      await approvalApi.approve(actionDialog.taskId, comment || undefined)
      ElMessage.success('审批已通过')
    } else {
      await approvalApi.reject(actionDialog.taskId, comment)
      ElMessage.success('审批已驳回')
    }
    actionDialog.visible = false
    if (records.value.length === 1 && pagination.page > 1) pagination.page -= 1
    await Promise.all([load(), loadTabCounts()])
  } catch {
    // 全局拦截器已提示
  } finally {
    submitting.value = false
  }
}

async function openFlow(row: ApprovalTask): Promise<void> {
  flowId.value = row.flowId
  flowVisible.value = true
  await loadFlow()
}

async function loadFlow(): Promise<void> {
  flowLoading.value = true
  flowError.value = ''
  flow.value = null
  try {
    flow.value = await approvalApi.flow(flowId.value)
  } catch (reason) {
    flowError.value = reason instanceof Error ? reason.message : '审批时间线加载失败'
  } finally {
    flowLoading.value = false
  }
}

function discountText(value: number): string {
  return `${(value * 100).toFixed(1)}%`
}

onMounted(() => {
  void load()
  void loadTabCounts()
  tickTimer = setInterval(() => {
    if (!document.hidden) nowTs.value = Date.now()
  }, 30000)
})

onBeforeUnmount(() => {
  if (tickTimer !== undefined) clearInterval(tickTimer)
})
</script>

<template>
  <div class="approval-page">
    <div class="approval-page__heading">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><Stamp /></el-icon></span>
          审批中心
        </h1>
        <p>处理报价折扣审批，实时追踪超时倒计时与审批时间线</p>
      </div>
    </div>

    <el-card shadow="never">
      <el-tabs :model-value="tab" @tab-change="changeTab">
        <el-tab-pane name="todo">
          <template #label>
            <span class="approval-tab-label">
              待办
              <span class="approval-tab-badge approval-tab-badge--warn">{{ todoCount }}</span>
            </span>
          </template>
        </el-tab-pane>
        <el-tab-pane name="done">
          <template #label>
            <span class="approval-tab-label">
              已办
              <span class="approval-tab-badge">{{ doneCount }}</span>
            </span>
          </template>
        </el-tab-pane>
      </el-tabs>

      <PageState
        :loading="loading"
        :error="error"
        :empty="!loading && !error && records.length === 0"
        :empty-text="tab === 'todo' ? '暂无待办审批' : '暂无已办审批'"
        @retry="load"
      >
        <el-table :data="records" size="small" row-key="id" stripe>
          <el-table-column prop="quoteNo" label="报价单号" min-width="145" />
          <el-table-column prop="customerName" label="客户" min-width="145" show-overflow-tooltip />
          <el-table-column prop="applicantName" label="申请人" min-width="92" />
          <el-table-column label="折扣" width="84" align="right">
            <template #default="{ row }">{{ discountText(row.discountRate) }}</template>
          </el-table-column>
          <el-table-column label="含税金额" width="125" align="right">
            <template #default="{ row }">
              <strong>{{ formatMoney(row.finalAmount) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="截止倒计时" min-width="150">
            <template #default="{ row }">
              <template v-if="tab === 'todo'">
                <span
                  class="approval-countdown"
                  :class="{ 'is-urgent': deadlineMeta(row.deadline).urgent }"
                >
                  <i v-if="deadlineMeta(row.deadline).urgent" class="approval-countdown__pulse" />
                  {{ deadlineMeta(row.deadline).text }}
                </span>
              </template>
              <span v-else>{{ formatDateTime(row.deadline) }}</span>
            </template>
          </el-table-column>
          <el-table-column v-if="tab === 'done'" label="审批结果" width="105">
            <template #default="{ row }">
              <span class="sq-status-dot" :class="`sq-status-dot--${ACTION_TAG[row.action] ?? 'info'}`">
                <i class="sq-status-dot__circle" />
                {{ ACTION_LABEL[row.action] ?? row.action }}
              </span>
            </template>
          </el-table-column>
          <el-table-column v-if="tab === 'done'" prop="comment" label="审批意见" min-width="165" show-overflow-tooltip>
            <template #default="{ row }">{{ row.comment || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openFlow(row)">时间线</el-button>
              <template v-if="tab === 'todo'">
                <el-button v-if="canApprove" link type="success" @click="openAction(row, 'approve')">通过</el-button>
                <el-button v-if="canReject" link type="danger" @click="openAction(row, 'reject')">驳回</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </PageState>

      <div class="approval-page__pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          :page-size="pagination.size"
          :total="pagination.total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="actionDialog.visible"
      :title="actionDialog.mode === 'approve' ? '审批通过' : '审批驳回'"
      width="480px"
    >
      <el-form label-width="90px">
        <el-form-item label="报价单号">{{ actionDialog.quoteNo }}</el-form-item>
        <el-form-item label="审批意见" :required="actionDialog.mode === 'reject'">
          <el-input
            v-model="actionDialog.comment"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            :placeholder="actionDialog.mode === 'reject' ? '请填写不少于 5 个字的驳回意见' : '选填'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="actionDialog.visible = false">取消</el-button>
        <el-button
          :type="actionDialog.mode === 'approve' ? 'success' : 'danger'"
          :loading="submitting"
          @click="submitAction"
        >
          确认{{ actionDialog.mode === 'approve' ? '通过' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="flowVisible" title="审批时间线" size="560px">
      <PageState :loading="flowLoading" :error="flowError" @retry="loadFlow">
        <template v-if="flow">
          <el-descriptions :column="2" border class="approval-page__flow-meta">
            <el-descriptions-item label="报价单号">{{ flow.quoteNo }}</el-descriptions-item>
            <el-descriptions-item label="方案名称">{{ flow.title }}</el-descriptions-item>
            <el-descriptions-item label="客户">{{ flow.customerName }}</el-descriptions-item>
            <el-descriptions-item label="申请人">{{ flow.applicantName }}</el-descriptions-item>
            <el-descriptions-item label="折扣">{{ discountText(flow.discountRate) }}</el-descriptions-item>
            <el-descriptions-item label="含税金额">{{ formatMoney(flow.finalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="流程状态">
              <el-tag :type="FLOW_STATUS_TAG[flow.status] ?? 'info'">
                {{ FLOW_STATUS_LABEL[flow.status] ?? flow.status }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="进度">
              {{ flow.currentStep }} / {{ flow.totalSteps }} 步
            </el-descriptions-item>
          </el-descriptions>

          <el-timeline class="approval-page__timeline">
            <el-timeline-item
              v-for="task in flow.tasks"
              :key="task.id"
              :type="TIMELINE_TYPE[task.action] ?? 'info'"
              :hollow="task.action === 'PENDING'"
              :timestamp="formatDateTime(task.actedAt || task.createdAt)"
              placement="top"
            >
              <div class="approval-flow-node" :class="{ 'is-current': task.action === 'PENDING' }">
                <div class="approval-page__timeline-title">
                  <span class="approval-role-avatar">
                    {{ (ROLE_LABEL[task.approverRole] ?? task.approverRole).slice(0, 1) }}
                  </span>
                  <span>
                    第 {{ task.stepNo }} 步 · {{ ROLE_LABEL[task.approverRole] ?? task.approverRole }}
                    <span v-if="task.approverName">（{{ task.approverName }}）</span>
                  </span>
                  <el-tag size="small" :type="ACTION_TAG[task.action] ?? 'info'">
                    {{ ACTION_LABEL[task.action] ?? task.action }}
                  </el-tag>
                </div>
                <div class="approval-page__timeline-desc">
                  <div v-if="task.comment">意见：{{ task.comment }}</div>
                  <div v-if="task.deadline">截止：{{ formatDateTime(task.deadline) }}</div>
                  <div v-if="task.actedAt">处理：{{ formatDateTime(task.actedAt) }}</div>
                </div>
              </div>
            </el-timeline-item>
          </el-timeline>
        </template>
      </PageState>
    </el-drawer>
  </div>
</template>

<style scoped>
.approval-page__heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: var(--sq-space-lg);
}

.approval-page__heading h1 {
  margin: 0 0 4px;
  font-size: 22px;
}

.approval-page__heading p {
  margin: 0;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.approval-tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.approval-tab-badge {
  display: inline-flex;
  min-width: 20px;
  height: 18px;
  padding: 0 6px;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  background: #e2e8f0;
  color: #475569;
  font-size: 11px;
  font-weight: 700;
}

.approval-tab-badge--warn {
  background: #fef3c7;
  color: #b45309;
}

.approval-countdown {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.approval-countdown.is-urgent {
  color: #dc2626;
}

.approval-countdown__pulse {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #dc2626;
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.2);
}

.approval-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--sq-space-md);
}

.approval-page__flow-meta {
  margin-bottom: var(--sq-space-lg);
}

.approval-page__timeline {
  padding-left: 4px;
}

.approval-flow-node {
  padding: 10px 12px;
  border: 1px solid #eef2f7;
  border-radius: 10px;
  background: var(--sq-color-bg-soft);
}

.approval-flow-node.is-current {
  border-color: #93c5fd;
  background: #eff6ff;
  box-shadow: 0 4px 14px rgba(37, 99, 235, 0.12);
}

.approval-page__timeline-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}

.approval-role-avatar {
  display: inline-flex;
  width: 24px;
  height: 24px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--sq-gradient-primary);
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
}

.approval-page__timeline-desc {
  margin-top: 6px;
  padding-left: 32px;
  color: var(--sq-color-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
</style>
