<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { authApi } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

const DEMO_ACCOUNT = 'admin_view'
const DEMO_PASSWORD = 'Demo@123456'

interface LoginForm {
  username: string
  password: string
  captcha: string
}

const formRef = ref<FormInstance>()
const submitting = ref(false)
const captchaLoading = ref(false)
const captchaKey = ref('')
const captchaImage = ref('')
const loginError = ref('')

const form = reactive<LoginForm>({
  username: DEMO_ACCOUNT,
  password: DEMO_PASSWORD,
  captcha: ''
})

const rules: FormRules<LoginForm> = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captcha: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()

async function loadCaptcha(): Promise<void> {
  captchaLoading.value = true
  try {
    const captcha = await authApi.captcha()
    captchaKey.value = captcha.captchaKey
    captchaImage.value = captcha.imageBase64
  } catch {
    captchaKey.value = ''
    captchaImage.value = ''
  } finally {
    captchaLoading.value = false
  }
}

async function handleSubmit(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (!captchaKey.value) {
    ElMessage.warning('验证码加载失败，请点击图片刷新后重试')
    return
  }
  submitting.value = true
  loginError.value = ''
  try {
    await authStore.login({
      username: form.username,
      password: form.password,
      captcha: form.captcha,
      captchaKey: captchaKey.value
    })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/home'
    await router.replace(redirect)
  } catch (reason) {
    // 验证码一次性，登录失败后立即刷新
    form.captcha = ''
    loginError.value = resolveLoginError(reason)
    await loadCaptcha()
  } finally {
    submitting.value = false
  }
}

function resolveLoginError(reason: unknown): string {
  const error = reason as {
    response?: { status?: number; data?: { msg?: string } }
    message?: string
  }
  if (error.response?.data?.msg) {
    return `${error.response.data.msg}（HTTP ${error.response.status ?? '-'}）`
  }
  return reason instanceof Error ? reason.message : '登录失败，请稍后重试'
}

onMounted(() => {
  form.username = DEMO_ACCOUNT
  form.password = DEMO_PASSWORD
  void loadCaptcha()
})
</script>

<template>
  <div class="login">
    <h2 class="login__title">登录</h2>

    <p class="login__notice">
      管理员展示账号：admin_view<br />
      用户展示账号：demo<br />
      密码统一为：Demo@123456
    </p>

    <el-alert
      v-if="loginError"
      class="login__error"
      type="error"
      :title="loginError"
      :closable="false"
      show-icon
    />

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent="handleSubmit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input v-model="form.username" placeholder="请输入用户名" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
      </el-form-item>
      <el-form-item label="验证码" prop="captcha">
        <div class="login__captcha">
          <el-input
            v-model="form.captcha"
            placeholder="请输入算式结果"
            maxlength="8"
            @keyup.enter="handleSubmit"
          />
          <button
            type="button"
            class="login__captcha-image"
            title="点击刷新验证码"
            :disabled="captchaLoading"
            @click="loadCaptcha"
          >
            <img v-if="captchaImage" :src="captchaImage" alt="验证码" />
            <span v-else class="login__captcha-empty">
              {{ captchaLoading ? '加载中' : '点击刷新' }}
            </span>
          </button>
        </div>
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

.login__notice {
  margin: 8px 0 24px;
  padding: 10px 12px;
  border-radius: var(--sq-radius-sm);
  background: rgba(37, 99, 235, 0.08);
  color: var(--sq-color-primary);
  font-size: 13px;
  line-height: 1.6;
}

.login__error {
  margin-bottom: 16px;
}

.login__captcha {
  display: flex;
  width: 100%;
  gap: 8px;
}

.login__captcha-image {
  display: flex;
  width: 120px;
  height: 40px;
  flex: none;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 1px solid var(--sq-color-border);
  border-radius: var(--sq-radius-sm);
  background: #f5f7fa;
  cursor: pointer;
  overflow: hidden;
}

.login__captcha-image:disabled {
  cursor: wait;
}

.login__captcha-image img {
  display: block;
  width: 120px;
  height: 40px;
}

.login__captcha-empty {
  color: var(--sq-color-text-secondary);
  font-size: 12px;
}

.login__submit {
  width: 100%;
}
</style>
