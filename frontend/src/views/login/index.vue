<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { reactive, ref } from 'vue'

interface LoginForm {
  username: string
  password: string
}

const formRef = ref<FormInstance>()
const submitting = ref(false)
const form = reactive<LoginForm>({
  username: '',
  password: ''
})

const rules: FormRules<LoginForm> = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleSubmit(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  ElMessage.info('登录接口将在 T13 实现，当前为骨架页面')
  submitting.value = false
}
</script>

<template>
  <div class="login">
    <h2 class="login__title">登录</h2>
    <p class="login__hint">骨架阶段仅校验表单，认证接口待 T13 实现</p>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent
    >
      <el-form-item label="用户名" prop="username">
        <el-input v-model="form.username" placeholder="请输入用户名" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
      </el-form-item>
      <el-button type="primary" :loading="submitting" class="login__submit" @click="handleSubmit">
        登录
      </el-button>
    </el-form>
  </div>
</template>

<style scoped>
.login {
  width: 100%;
  max-width: 360px;
}

.login__title {
  font-size: 24px;
  font-weight: 600;
}

.login__hint {
  margin: 8px 0 24px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.login__submit {
  width: 100%;
}
</style>
