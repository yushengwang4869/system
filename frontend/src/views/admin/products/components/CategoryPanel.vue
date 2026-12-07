<script setup lang="ts">
import { FolderOpened } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { computed, reactive, ref } from 'vue'

import { categoryApi, type CategorySaveReq, type CategoryVO } from '@/api/product'

const props = defineProps<{
  categories: CategoryVO[]
  loading?: boolean
  canManage: boolean
}>()

const emit = defineEmits<{
  select: [id: number | undefined]
  refresh: []
}>()

const selectedId = ref<number>()
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number>()
const formError = ref('')
const form = reactive<CategorySaveReq>({ parentId: 0, name: '', sort: 0, status: 1 })

const flatOptions = computed(() => {
  const blocked = editingId.value ? new Set(subtreeIds(props.categories, editingId.value)) : new Set<number>()
  const options: { id: number; label: string }[] = [{ id: 0, label: '根分类' }]
  const walk = (list: CategoryVO[], depth: number): void => {
    list.forEach((node) => {
      if (!blocked.has(node.id)) {
        options.push({ id: node.id, label: `${'　'.repeat(depth)}${node.name}` })
      }
      walk(node.children, depth + 1)
    })
  }
  walk(props.categories, 0)
  return options
})

function subtreeIds(nodes: CategoryVO[], id: number): number[] {
  const ids: number[] = []
  const collect = (node: CategoryVO): void => {
    ids.push(node.id)
    node.children.forEach(collect)
  }
  const walk = (list: CategoryVO[]): void => {
    list.forEach((node) => {
      if (node.id === id) {
        collect(node)
      } else {
        walk(node.children)
      }
    })
  }
  walk(nodes)
  return ids
}

function selectAll(): void {
  selectedId.value = undefined
  emit('select', undefined)
}

function handleNodeClick(data: CategoryVO): void {
  selectedId.value = data.id
  emit('select', data.id)
}

function openCreate(parentId: number): void {
  editingId.value = undefined
  form.parentId = parentId
  form.name = ''
  form.sort = 0
  form.status = 1
  formError.value = ''
  dialogVisible.value = true
}

function openEdit(node: CategoryVO): void {
  editingId.value = node.id
  form.parentId = node.parentId
  form.name = node.name
  form.sort = node.sort
  form.status = node.status
  formError.value = ''
  dialogVisible.value = true
}

async function submit(): Promise<void> {
  if (!form.name.trim()) {
    formError.value = '请输入分类名称'
    return
  }
  saving.value = true
  formError.value = ''
  const payload: CategorySaveReq = {
    parentId: form.parentId,
    name: form.name.trim(),
    sort: form.sort,
    status: form.status
  }
  try {
    if (editingId.value) {
      await categoryApi.update(editingId.value, payload)
      ElMessage.success('分类已更新')
    } else {
      await categoryApi.create(payload)
      ElMessage.success('分类已新增')
    }
    dialogVisible.value = false
    emit('refresh')
  } catch (reason) {
    formError.value = reason instanceof Error ? reason.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function remove(node: CategoryVO): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除分类「${node.name}」？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await categoryApi.remove(node.id)
    ElMessage.success('分类已删除')
    if (selectedId.value === node.id) {
      selectAll()
    }
    emit('refresh')
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '删除失败')
  }
}
</script>

<template>
  <aside class="category-panel">
    <div class="category-panel__head">
      <span>商品分类</span>
      <el-button v-if="canManage" link type="primary" @click="openCreate(0)">新增一级分类</el-button>
    </div>

    <el-button
      class="category-panel__all"
      :type="selectedId === undefined ? 'primary' : 'default'"
      plain
      size="small"
      @click="selectAll"
    >
      全部商品
    </el-button>

    <el-skeleton v-if="loading" :rows="6" animated />
    <el-empty v-else-if="!categories.length" description="暂无分类" :image-size="60" />
    <el-tree
      v-else
      :data="categories"
      node-key="id"
      :props="{ label: 'name', children: 'children' }"
      :highlight-current="!!selectedId"
      :current-node-key="selectedId"
      :expand-on-click-node="false"
      default-expand-all
      @node-click="handleNodeClick"
    >
      <template #default="{ data }">
        <span class="category-node">
          <el-icon class="category-node__icon"><FolderOpened /></el-icon>
          <span class="category-node__name" :class="{ 'is-off': data.status === 0 }">
            {{ data.name }}
          </span>
          <el-tag v-if="data.status === 0" size="small" type="info">停用</el-tag>
          <span v-if="canManage" class="category-node__actions" @click.stop>
            <el-button link type="primary" @click="openCreate(data.id)">加子类</el-button>
            <el-button link type="primary" @click="openEdit(data)">编辑</el-button>
            <el-button link type="danger" @click="remove(data)">删除</el-button>
          </span>
        </span>
      </template>
    </el-tree>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑分类' : '新增分类'"
      width="460px"
      @closed="formError = ''"
    >
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" class="category-panel__error" />
      <el-form label-width="88px">
        <el-form-item label="上级分类" required>
          <el-select v-model="form.parentId" style="width: 100%">
            <el-option
              v-for="option in flatOptions"
              :key="option.id"
              :value="option.id"
              :label="option.label"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="分类名称" required>
          <el-input v-model="form.name" maxlength="64" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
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
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </aside>
</template>

<style scoped>
.category-panel {
  flex: 0 0 300px;
  padding: 16px;
  background: var(--sq-color-surface);
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-md);
}

.category-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  font-weight: 600;
}

.category-panel__all {
  width: 100%;
  margin-bottom: 10px;
}

.category-panel__error {
  margin-bottom: 12px;
}

.category-node {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 6px;
  min-width: 0;
  padding-right: 4px;
}

.category-node__icon {
  color: var(--sq-color-primary);
  font-size: 14px;
  flex: none;
}

.category-node__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.category-node__name.is-off {
  color: var(--sq-color-text-secondary);
}

.category-node__actions {
  display: inline-flex;
  gap: 2px;
  margin-left: auto;
  white-space: nowrap;
}

.category-node__actions :deep(.el-button) {
  padding: 0 2px;
  font-size: 12px;
}
</style>
