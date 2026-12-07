<script setup lang="ts">
import { Check, Close, UserFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { computed, onMounted, reactive, ref, watch } from 'vue'

import {
  logApi,
  roleApi,
  userApi,
  type OperationLogVO,
  type RoleVO,
  type SysUserSaveReq,
  type SysUserVO
} from '@/api/system'
import PageState from '@/components/base/PageState.vue'
import { useAuthStore } from '@/stores/auth'
import { usePermissionStore } from '@/stores/permission'
import { formatDateTime } from '@/utils/date'

const authStore = useAuthStore()
const permissionStore = usePermissionStore()
const canRole = computed(() => permissionStore.hasPermission('system:role'))
const canLog = computed(() => permissionStore.hasPermission('system:log'))
const isReadOnly = computed(() => authStore.user?.roleCode === 'OBSERVER')

const activeTab = ref('users')

const roles = ref<RoleVO[]>([])
const rolesLoading = ref(false)
const rolesError = ref('')
const roleNames = computed(() =>
  Object.fromEntries(roles.value.map((role) => [role.code, role.name]))
)

const allPermissions = computed(() => {
  const set = new Set<string>()
  roles.value.forEach((role) => role.permissions.forEach((p) => set.add(p)))
  return [...set].sort()
})

const users = ref<SysUserVO[]>([])
const userLoading = ref(false)
const userError = ref('')
const userFilters = reactive({
  keyword: '',
  roleCode: '',
  status: undefined as number | undefined
})
const userPagination = reactive({ page: 1, size: 10, total: 0 })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const formRef = ref<FormInstance>()
const form = reactive({
  username: '',
  password: '',
  name: '',
  phone: '',
  roleCode: '',
  status: 1
})
const rules = computed<FormRules>(() => ({
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: editingId.value
    ? []
    : [
        { required: true, message: '请输入密码', trigger: 'blur' },
        { min: 6, max: 64, message: '密码长度需在 6–64 之间', trigger: 'blur' }
      ],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  roleCode: [{ required: true, message: '请选择角色', trigger: 'change' }]
}))

const logs = ref<OperationLogVO[]>([])
const logsLoading = ref(false)
const logsError = ref('')
const logsLoaded = ref(false)
const logFilters = reactive({
  module: '',
  userId: undefined as number | undefined,
  dates: [] as string[]
})
const logPagination = reactive({ page: 1, size: 10, total: 0 })

async function loadUsers(): Promise<void> {
  userLoading.value = true
  userError.value = ''
  try {
    const result = await userApi.page({
      keyword: userFilters.keyword.trim() || undefined,
      roleCode: userFilters.roleCode || undefined,
      status: userFilters.status,
      page: userPagination.page,
      size: userPagination.size
    })
    users.value = result.records
    userPagination.total = result.total
  } catch (reason) {
    userError.value = reason instanceof Error ? reason.message : '用户列表加载失败'
  } finally {
    userLoading.value = false
  }
}

async function loadRoles(): Promise<void> {
  if (!canRole.value) {
    return
  }
  rolesLoading.value = true
  rolesError.value = ''
  try {
    roles.value = await roleApi.list()
  } catch (reason) {
    rolesError.value = reason instanceof Error ? reason.message : '角色列表加载失败'
  } finally {
    rolesLoading.value = false
  }
}

async function loadLogs(): Promise<void> {
  if (!canLog.value) {
    return
  }
  logsLoading.value = true
  logsError.value = ''
  try {
    const result = await logApi.page({
      module: logFilters.module.trim() || undefined,
      userId: logFilters.userId,
      start: logFilters.dates[0] || undefined,
      end: logFilters.dates[1] || undefined,
      page: logPagination.page,
      size: logPagination.size
    })
    logs.value = result.records
    logPagination.total = result.total
    logsLoaded.value = true
  } catch (reason) {
    logsError.value = reason instanceof Error ? reason.message : '操作日志加载失败'
  } finally {
    logsLoading.value = false
  }
}

function searchUsers(): void {
  userPagination.page = 1
  void loadUsers()
}

function resetUserFilters(): void {
  userFilters.keyword = ''
  userFilters.roleCode = ''
  userFilters.status = undefined
  userPagination.page = 1
  void loadUsers()
}

function resetUserForm(): void {
  form.username = ''
  form.password = ''
  form.name = ''
  form.phone = ''
  form.roleCode = ''
  form.status = 1
  formError.value = ''
  formRef.value?.clearValidate()
}

function openCreate(): void {
  editingId.value = null
  resetUserForm()
  dialogVisible.value = true
}

function openEdit(row: SysUserVO): void {
  editingId.value = row.id
  resetUserForm()
  form.username = row.username
  form.name = row.name
  form.phone = row.phone ?? ''
  form.roleCode = row.roleCode
  form.status = row.status
  dialogVisible.value = true
}

async function submitUser(): Promise<void> {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  formError.value = ''
  const payload: SysUserSaveReq = {
    username: form.username.trim(),
    name: form.name.trim(),
    phone: form.phone.trim() || undefined,
    roleCode: form.roleCode,
    status: form.status
  }
  if (!editingId.value) {
    payload.password = form.password
  }
  try {
    if (editingId.value) {
      await userApi.update(editingId.value, payload)
      ElMessage.success('用户已更新')
    } else {
      await userApi.create(payload)
      ElMessage.success('用户已创建')
    }
    dialogVisible.value = false
    await loadUsers()
  } catch (reason) {
    formError.value = reason instanceof Error ? reason.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function resetPassword(row: SysUserVO): Promise<void> {
  let password = ''
  try {
    const result = await ElMessageBox.prompt(`为「${row.username}」设置新密码`, '重置密码', {
      inputType: 'password',
      inputPlaceholder: '6–64 位',
      inputValidator: (value) =>
        value && value.length >= 6 && value.length <= 64 ? true : '密码长度需在 6–64 之间'
    })
    password = result.value
  } catch {
    return
  }
  try {
    await userApi.resetPassword(row.id, password)
    ElMessage.success('密码已重置')
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '密码重置失败')
  }
}

function searchLogs(): void {
  logPagination.page = 1
  void loadLogs()
}

function resetLogFilters(): void {
  logFilters.module = ''
  logFilters.userId = undefined
  logFilters.dates = []
  logPagination.page = 1
  void loadLogs()
}

watch(activeTab, (tab) => {
  if (tab === 'logs' && !logsLoaded.value) {
    void loadLogs()
  }
})

onMounted(() => {
  void loadUsers()
  void loadRoles()
})
</script>

<template>
  <div class="system-page">
    <div class="system-page__head">
      <div>
        <h1 class="sq-page-title">
          <span class="sq-page-title__icon"><el-icon><UserFilled /></el-icon></span>
          用户与权限
        </h1>
        <p>管理账号、查看 RBAC 角色权限矩阵与操作日志，仅管理员可用。</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="system-page__tabs">
      <el-tab-pane label="用户管理" name="users">
        <div class="system-page__filter">
          <el-input
            v-model="userFilters.keyword"
            placeholder="账号 / 姓名"
            clearable
            style="width: 200px"
            @keyup.enter="searchUsers"
          />
          <el-select
            v-if="canRole"
            v-model="userFilters.roleCode"
            placeholder="全部角色"
            clearable
            style="width: 150px"
          >
            <el-option v-for="role in roles" :key="role.code" :value="role.code" :label="role.name" />
          </el-select>
          <el-select v-model="userFilters.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option :value="1" label="启用" />
            <el-option :value="0" label="停用" />
          </el-select>
          <el-button type="primary" @click="searchUsers">查询</el-button>
          <el-button @click="resetUserFilters">重置</el-button>
          <el-button
            v-if="!isReadOnly"
            class="system-page__add"
            type="primary"
            plain
            @click="openCreate"
          >新增用户</el-button>
        </div>

        <PageState
          :loading="userLoading"
          :error="userError"
          :empty="!userLoading && !users.length"
          empty-text="暂无用户"
          :skeleton-rows="5"
          @retry="loadUsers"
        >
          <el-table :data="users" size="default">
            <el-table-column prop="username" label="账号" width="140" />
            <el-table-column prop="name" label="姓名" width="120" />
            <el-table-column prop="phone" label="手机号" width="140">
              <template #default="{ row }">{{ row.phone || '-' }}</template>
            </el-table-column>
            <el-table-column label="角色" width="120">
              <template #default="{ row }">
                <el-tag type="primary">{{ roleNames[row.roleCode] ?? row.roleCode }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="!isReadOnly" label="操作" width="180" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="primary" @click="resetPassword(row)">重置密码</el-button>
              </template>
            </el-table-column>
          </el-table>
        </PageState>

        <el-pagination
          v-if="userPagination.total > userPagination.size"
          v-model:current-page="userPagination.page"
          class="system-page__pager"
          layout="total, prev, pager, next"
          :page-size="userPagination.size"
          :total="userPagination.total"
          @current-change="loadUsers"
        />
      </el-tab-pane>

      <el-tab-pane v-if="canRole" label="角色权限矩阵" name="roles">
        <PageState
          :loading="rolesLoading"
          :error="rolesError"
          :empty="!rolesLoading && !roles.length"
          empty-text="暂无角色"
          :skeleton-rows="5"
          @retry="loadRoles"
        >
          <div class="role-cards">
            <div v-for="role in roles" :key="role.code" class="role-card">
              <div class="role-card__head">
                <strong>{{ role.name }}</strong>
                <el-tag size="small" :type="role.status === 1 ? 'success' : 'info'">{{ role.code }}</el-tag>
              </div>
              <p>{{ role.description || '系统角色' }}</p>
              <span class="role-card__count">拥有 {{ role.permissions.length }} 项权限</span>
            </div>
          </div>

          <div class="perm-matrix-wrap">
            <table class="perm-matrix">
              <thead>
                <tr>
                  <th>权限点</th>
                  <th v-for="role in roles" :key="role.code">{{ role.name }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="perm in allPermissions" :key="perm">
                  <td class="perm-matrix__code"><code>{{ perm }}</code></td>
                  <td v-for="role in roles" :key="`${role.code}-${perm}`" class="perm-matrix__cell">
                    <el-icon v-if="role.permissions.includes(perm)" class="perm-matrix__yes"><Check /></el-icon>
                    <el-icon v-else class="perm-matrix__no"><Close /></el-icon>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </PageState>
      </el-tab-pane>

      <el-tab-pane v-if="canLog" label="操作日志" name="logs">
        <div class="system-page__filter">
          <el-input
            v-model="logFilters.module"
            placeholder="模块，如 商品管理"
            clearable
            style="width: 180px"
            @keyup.enter="searchLogs"
          />
          <el-input-number
            v-model="logFilters.userId"
            :min="1"
            :controls="false"
            placeholder="用户 ID"
            style="width: 120px"
          />
          <el-date-picker
            v-model="logFilters.dates"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 360px"
          />
          <el-button type="primary" @click="searchLogs">查询</el-button>
          <el-button @click="resetLogFilters">重置</el-button>
        </div>

        <PageState
          :loading="logsLoading"
          :error="logsError"
          :empty="!logsLoading && !logs.length"
          empty-text="暂无操作日志"
          :skeleton-rows="5"
          @retry="loadLogs"
        >
          <el-table :data="logs" size="default">
            <el-table-column label="时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="用户" width="130">
              <template #default="{ row }">{{ row.username || row.userId || '-' }}</template>
            </el-table-column>
            <el-table-column prop="module" label="模块" width="120" />
            <el-table-column prop="action" label="动作" width="120" />
            <el-table-column prop="method" label="方法" width="80" />
            <el-table-column prop="path" label="路径" min-width="180" show-overflow-tooltip />
            <el-table-column prop="ip" label="IP" width="130" />
            <el-table-column label="耗时" width="90" align="right">
              <template #default="{ row }">{{ row.costMs ?? 0 }} ms</template>
            </el-table-column>
            <el-table-column label="结果" width="90">
              <template #default="{ row }">
                <el-tag :type="row.resultCode === 1 ? 'success' : 'danger'">
                  {{ row.resultCode === 1 ? '成功' : row.resultCode }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </PageState>

        <el-pagination
          v-if="logPagination.total > logPagination.size"
          v-model:current-page="logPagination.page"
          class="system-page__pager"
          layout="total, prev, pager, next"
          :page-size="logPagination.size"
          :total="logPagination.total"
          @current-change="loadLogs"
        />
      </el-tab-pane>
    </el-tabs>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑用户' : '新增用户'"
      width="520px"
      @closed="formError = ''"
    >
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" class="system-page__error" />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" maxlength="64" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="密码" prop="password">
          <el-input v-model="form.password" type="password" maxlength="64" show-password />
        </el-form-item>
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" maxlength="64" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" maxlength="20" />
        </el-form-item>
        <el-form-item label="角色" prop="roleCode">
          <el-select v-model="form.roleCode" placeholder="请选择角色" style="width: 100%">
            <el-option v-for="role in roles" :key="role.code" :value="role.code" :label="role.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitUser">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.system-page__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.system-page__head h1 {
  font-size: 24px;
}

.system-page__head p {
  margin-top: 6px;
  color: var(--sq-color-text-secondary);
}

.system-page__tabs {
  padding: 8px 16px 16px;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
}

.system-page__filter {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 14px;
}

.system-page__add {
  margin-left: auto;
}

.system-page__pager {
  justify-content: flex-end;
  margin-top: 16px;
}

.system-page__error {
  margin-bottom: 12px;
}

.role-perms {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.role-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.role-card {
  padding: 12px 14px;
  background: var(--sq-color-bg-soft);
  border: 1px solid #e2e8f0;
  border-radius: 10px;
}

.role-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.role-card p {
  margin-top: 6px;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}

.role-card__count {
  display: inline-block;
  margin-top: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--sq-color-primary);
}

.perm-matrix-wrap {
  overflow-x: auto;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
}

.perm-matrix {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.perm-matrix th,
.perm-matrix td {
  padding: 9px 12px;
  border-bottom: 1px solid #eef2f7;
  text-align: center;
}

.perm-matrix th:first-child,
.perm-matrix td:first-child {
  text-align: left;
}

.perm-matrix thead th {
  background: var(--sq-color-bg-soft);
  font-weight: 600;
  color: #334155;
}

.perm-matrix__code code {
  padding: 2px 6px;
  border-radius: 4px;
  background: #f1f5f9;
  font-size: 12px;
  color: #0f172a;
}

.perm-matrix__yes {
  color: var(--sq-color-success);
  font-size: 16px;
}

.perm-matrix__no {
  color: #cbd5e1;
  font-size: 14px;
}
</style>
