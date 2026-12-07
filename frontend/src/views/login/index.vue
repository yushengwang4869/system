<script setup lang="ts">
import { Key, Lock, User } from '@element-plus/icons-vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { authApi } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

interface DemoPreset {
  key: 'admin' | 'viewer'
  label: string
  role: string
  username: string
  password: string
}

const DEMO_PRESETS: DemoPreset[] = [
  {
    key: 'admin',
    label: '管理员',
    role: '全量功能演示',
    username: 'admin_view',
    password: 'Demo@123456'
  },
  {
    key: 'viewer',
    label: '只读访客',
    role: '安全只读浏览',
    username: 'demo',
    password: 'Demo@123456'
  }
]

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
  username: DEMO_PRESETS[0].username,
  password: DEMO_PRESETS[0].password,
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

function applyPreset(preset: DemoPreset): void {
  form.username = preset.username
  form.password = preset.password
  loginError.value = ''
  ElMessage.info(`已填充${preset.label}账号（${preset.username}）`)
}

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
  form.username = DEMO_PRESETS[0].username
  form.password = DEMO_PRESETS[0].password
  void loadCaptcha()
})
</script>

<template>
  <div class="login">
    <div class="login__head">
      <h2 class="login__title">欢迎登录</h2>
      <span class="login__accent" />
      <p class="login__subtitle">选择体验身份或输入账号进入工作台</p>
    </div>

    <div class="login__chips" role="group" aria-label="演示账号快捷填充">
      <button
        v-for="preset in DEMO_PRESETS"
        :key="preset.key"
        type="button"
        class="login__chip"
        :class="{ 'is-active': form.username === preset.username }"
        @click="applyPreset(preset)"
      >
        <strong>{{ preset.label }}</strong>
        <small>{{ preset.username }} · {{ preset.role }}</small>
      </button>
    </div>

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
        <el-input v-model="form.username" size="large" placeholder="请输入用户名" :prefix-icon="User" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          size="large"
          type="password"
          placeholder="请输入密码"
          :prefix-icon="Lock"
          show-password
        />
      </el-form-item>
      <el-form-item label="验证码" prop="captcha">
        <div class="login__captcha">
          <el-input
            v-model="form.captcha"
            size="large"
            placeholder="请输入算式结果"
            :prefix-icon="Key"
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
      <el-button type="primary" size="large" :loading="submitting" class="login__submit" @click="handleSubmit">
        立即登录
      </el-button>
    </el-form>
  </div>
</template>

<style scoped>
.login {
  width: 100%;
}

.login__head {
  margin-bottom: 18px;
}

.login__title {
  font-size: 26px;
  font-weight: 700;
  color: #0f172a;
}

.login__accent {
  display: block;
  width: 44px;
  height: 4px;
  margin-top: 8px;
  border-radius: 999px;
  background: var(--sq-gradient-primary);
}

.login__subtitle {
  margin-top: 10px;
  color: var(--sq-color-text-secondary);
  font-size: 13px;
}

.login__chips {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin-bottom: 18px;
}

.login__chip {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 9px 11px;
  text-align: left;
  border: 1px solid #dbe4f0;
  border-radius: 10px;
  background: var(--sq-color-bg-soft);
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease, box-shadow 0.18s ease;
}

.login__chip:hover {
  border-color: #93c5fd;
  background: #eff6ff;
}

.login__chip.is-active {
  border-color: var(--sq-color-primary);
  background: var(--sq-color-primary-soft);
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.12);
}

.login__chip strong {
  font-size: 13px;
  color: #0f172a;
}

.login__chip small {
  font-size: 11px;
  color: var(--sq-color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.login__error {
  margin-bottom: 14px;
}

.login__captcha {
  display: flex;
  width: 100%;
  align-items: center;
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
  border: 1px solid #dbe4f0;
  border-radius: 8px;
  background: #f5f7fa;
  cursor: pointer;
  overflow: hidden;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.login__captcha-image:hover:not(:disabled) {
  border-color: var(--sq-color-primary);
  box-shadow: 0 0 0 2px rgba(37, 99, 235, 0.12);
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
  height: 44px;
  margin-top: 4px;
  font-size: 15px;
  background: var(--sq-gradient-primary);
  border: none;
}
</style>
