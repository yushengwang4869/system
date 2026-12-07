<script setup lang="ts">
import { MagicStick, Promotion } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { computed, nextTick, ref } from 'vue'

import { aiApi, streamChat, type AiPlan } from '@/api/ai'
import RollingNumber from '@/components/base/RollingNumber.vue'
import { formatMoney } from '@/utils/money'

interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
  plan?: AiPlan
  messageId?: number
  feedback?: number
  failed?: boolean
}

const props = defineProps<{ canAddQuote: boolean }>()
const emits = defineEmits<{
  'add-to-quote': [items: Array<{ productId: number; qty: number }>]
  degraded: []
}>()
const visible = defineModel<boolean>({ required: true })

const STEPS = [
  { key: 'parse', label: '理解需求' },
  { key: 'clarify', label: '确认需求' },
  { key: 'retrieve', label: '检索商品' },
  { key: 'compose', label: '生成方案' },
  { key: 'validate', label: '校验价格' }
]
const messages = ref<ChatMessage[]>([])
const input = ref('')
const streaming = ref(false)
const activeStage = ref('')
const stageText = ref('')
const conversationId = ref<number>()
const aiOffline = ref(false)
const listRef = ref<HTMLElement>()
const activeIndex = computed(() => {
  const index = STEPS.findIndex((step) => step.key === activeStage.value)
  return index < 0 ? 0 : index + 1
})

async function scrollBottom(): Promise<void> {
  await nextTick()
  if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
}

function handleStage(stage: string, text: string): void {
  activeStage.value = stage
  stageText.value = text
}

async function send(): Promise<void> {
  const text = input.value.trim()
  if (!text || streaming.value) return
  input.value = ''
  messages.value.push({ role: 'user', content: text })
  const reply: ChatMessage = { role: 'assistant', content: '' }
  messages.value.push(reply)
  streaming.value = true
  aiOffline.value = false
  await scrollBottom()
  try {
    await streamChat(
      { conversationId: conversationId.value, message: text },
      {
        onStage: handleStage,
        onDelta: (chunk) => {
          reply.content += chunk
          void scrollBottom()
        },
        onPlan: (plan) => {
          reply.plan = plan
          reply.messageId = plan.messageId
          void scrollBottom()
        },
        onDone: (id, messageId) => {
          conversationId.value = id
          if (messageId) reply.messageId = messageId
        },
        onError: (_code, message) => {
          reply.failed = true
          reply.content = reply.content || message
          aiOffline.value = true
          emits('degraded')
        }
      }
    )
  } catch (reason) {
    reply.failed = true
    reply.content = reply.content || (reason instanceof Error ? reason.message : '智能助手暂不可用')
    aiOffline.value = true
    emits('degraded')
    ElMessage.error(reply.content)
  } finally {
    streaming.value = false
    activeStage.value = ''
    stageText.value = ''
    await scrollBottom()
  }
}

async function feedback(message: ChatMessage, value: number): Promise<void> {
  if (!message.messageId) return
  try {
    await aiApi.feedback(
      message.messageId,
      value,
      value === -1 ? '用户在智能选型页点踩' : undefined
    )
    message.feedback = value
    ElMessage.success(value === 1 ? '感谢反馈' : '已记录，我们会尽快优化')
  } catch (reason) {
    ElMessage.error(reason instanceof Error ? reason.message : '反馈提交失败')
  }
}

function addToQuote(plan: AiPlan): void {
  if (!props.canAddQuote || !plan.items.length) return
  emits(
    'add-to-quote',
    plan.items.map((item) => ({ productId: item.productId, qty: item.qty }))
  )
}
</script>

<template>
  <el-drawer v-model="visible" title="AI 智能选型助手" size="540px">
    <div class="ai-chat">
      <el-alert
        v-if="aiOffline"
        type="warning"
        :closable="false"
        title="智能助手暂不可用，已切换为关键词筛选"
      />
      <div class="ai-chat__progress">
        <div
          v-for="(step, index) in STEPS"
          :key="step.key"
          class="ai-chat__step"
          :class="{
            'ai-chat__step--active': index + 1 === activeIndex,
            'ai-chat__step--done': index + 1 < activeIndex
          }"
        >
          <span class="ai-chat__step-bar" />
          <span class="ai-chat__step-label">{{ index + 1 }}. {{ step.label }}</span>
        </div>
      </div>
      <p class="ai-chat__stage">{{ stageText || '描述使用场景、人数与预算，我会给出配置方案' }}</p>

      <div ref="listRef" class="ai-chat__list">
        <div
          v-for="(message, index) in messages"
          :key="index"
          class="ai-chat__row"
          :class="`ai-chat__row--${message.role}`"
        >
          <span v-if="message.role === 'assistant'" class="ai-chat__avatar" aria-hidden="true">
            <el-icon><MagicStick /></el-icon>
          </span>
          <div class="ai-chat__message" :class="`ai-chat__message--${message.role}`">
            <p class="ai-chat__text">
              {{ message.content || (streaming && index === messages.length - 1 ? '正在分析需求并检索商品...' : '') }}
              <span
                v-if="streaming && message.role === 'assistant' && index === messages.length - 1"
                class="ai-chat__caret"
              />
            </p>
            <div v-if="message.plan" class="ai-chat__plan">
              <div class="ai-chat__plan-head">
                <strong>推荐配置清单（{{ message.plan.items.length }} 项）</strong>
                <el-tag v-if="message.plan.ruleBased" type="warning" size="small">规则推荐</el-tag>
              </div>
              <div v-if="!message.plan.items.length" class="ai-chat__plan-empty">
                当前商品库无匹配项
              </div>
              <div v-else class="ai-chat__plan-cards">
                <div v-for="item in message.plan.items" :key="item.productId" class="plan-item">
                  <div class="plan-item__top">
                    <strong class="plan-item__name">{{ item.productName }}</strong>
                    <span class="plan-item__qty">× {{ item.qty }}</span>
                    <strong class="plan-item__subtotal">{{ formatMoney(item.subtotal) }}</strong>
                  </div>
                  <span v-if="item.reason" class="plan-item__reason">{{ item.reason }}</span>
                </div>
              </div>
              <div class="ai-chat__total">
                <span>方案参考总价</span>
                <strong>
                  <RollingNumber :value="message.plan.totalAmount" :formatter="formatMoney" />
                </strong>
              </div>
              <ul v-if="message.plan.suggestions.length" class="ai-chat__suggestions">
                <li v-for="item in message.plan.suggestions" :key="item">{{ item }}</li>
              </ul>
              <div class="ai-chat__actions">
                <el-tooltip :disabled="canAddQuote" content="只读账号不可加入报价">
                  <span>
                    <el-button
                      type="primary"
                      size="small"
                      :disabled="!canAddQuote || !message.plan.items.length"
                      @click="addToQuote(message.plan)"
                    >
                      加入报价
                    </el-button>
                  </span>
                </el-tooltip>
                <el-button-group v-if="message.messageId">
                  <el-button size="small" :type="message.feedback === 1 ? 'success' : ''" @click="feedback(message, 1)">
                    赞
                  </el-button>
                  <el-button size="small" :type="message.feedback === -1 ? 'danger' : ''" @click="feedback(message, -1)">
                    踩
                  </el-button>
                </el-button-group>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="ai-chat__input">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          maxlength="2000"
          placeholder="例如：200 人支队，预算 50 万，要体能考核和理论考核（Ctrl+Enter 发送）"
          @keyup.ctrl.enter="send"
        />
        <el-button type="primary" :loading="streaming" @click="send">
          <el-icon><Promotion /></el-icon>
          发送
        </el-button>
      </div>
    </div>
  </el-drawer>
</template>

<style scoped>
.ai-chat { display: flex; flex-direction: column; height: 100%; }

.ai-chat__progress {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
  margin: 8px 0 6px;
}

.ai-chat__step {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.ai-chat__step-bar {
  position: relative;
  height: 4px;
  overflow: hidden;
  border-radius: 999px;
  background: #e2e8f0;
}

.ai-chat__step--done .ai-chat__step-bar {
  background: var(--sq-color-success);
}

.ai-chat__step--active .ai-chat__step-bar {
  background: var(--sq-gradient-primary);
}

.ai-chat__step--active .ai-chat__step-bar::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.75), transparent);
  animation: ai-bar-flow 1.2s linear infinite;
}

@keyframes ai-bar-flow {
  from { transform: translateX(-100%); }
  to { transform: translateX(100%); }
}

.ai-chat__step-label {
  font-size: 11px;
  color: var(--sq-color-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ai-chat__step--active .ai-chat__step-label {
  font-weight: 600;
  color: var(--sq-color-primary);
}

.ai-chat__step--done .ai-chat__step-label {
  color: var(--sq-color-success);
}

.ai-chat__stage {
  min-height: 20px;
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}

.ai-chat__list {
  flex: 1;
  min-height: 260px;
  overflow-y: auto;
  padding: 12px 4px;
}

.ai-chat__row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 14px;
}

.ai-chat__row--user {
  justify-content: flex-end;
}

.ai-chat__avatar {
  display: flex;
  width: 30px;
  height: 30px;
  flex: none;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--sq-gradient-primary);
  color: #ffffff;
  font-size: 15px;
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.25);
}

.ai-chat__message {
  max-width: 88%;
  padding: 10px 13px;
  border-radius: 12px;
}

.ai-chat__message--user {
  background: var(--sq-color-primary-soft);
  border: 1px solid rgba(37, 99, 235, 0.16);
}

.ai-chat__message--assistant {
  flex: 1;
  background: var(--sq-color-surface);
  border: 1px solid #e6ecf5;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
}

.ai-chat__text {
  white-space: pre-wrap;
  line-height: 1.7;
  font-size: 13px;
}

.ai-chat__caret {
  display: inline-block;
  width: 2px;
  height: 14px;
  margin-left: 3px;
  vertical-align: -2px;
  background: var(--sq-color-primary);
  animation: ai-caret-blink 0.9s steps(2) infinite;
}

@keyframes ai-caret-blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

.ai-chat__plan {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed #e2e8f0;
}

.ai-chat__plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  font-size: 13px;
  color: #0f172a;
}

.ai-chat__plan-empty {
  padding: 12px;
  text-align: center;
  color: var(--sq-color-text-secondary);
  font-size: 12px;
  background: var(--sq-color-bg-soft);
  border-radius: 8px;
}

.ai-chat__plan-cards {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.plan-item {
  padding: 9px 11px;
  background: var(--sq-color-bg-soft);
  border: 1px solid #e6ecf5;
  border-radius: 8px;
}

.plan-item__top {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.plan-item__name {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  color: #0f172a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.plan-item__qty {
  font-size: 12px;
  color: var(--sq-color-text-secondary);
}

.plan-item__subtotal {
  font-size: 13px;
  color: var(--sq-color-primary);
  font-variant-numeric: tabular-nums;
}

.plan-item__reason {
  display: inline-block;
  margin-top: 5px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #e0edff;
  color: #1d4ed8;
  font-size: 11px;
  line-height: 1.4;
}

.ai-chat__total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-top: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fff7ed;
}

.ai-chat__total span {
  font-size: 12px;
  color: #9a3412;
}

.ai-chat__total strong {
  font-size: 18px;
  font-weight: 700;
  color: var(--sq-color-danger);
}

.ai-chat__suggestions { padding-left: 18px; margin-top: 8px; font-size: 12px; color: var(--sq-color-text-secondary); }
.ai-chat__suggestions li { margin-top: 4px; }
.ai-chat__actions { display: flex; gap: 10px; align-items: center; justify-content: flex-end; margin-top: 10px; }
.ai-chat__input { display: flex; gap: 10px; align-items: flex-end; padding-top: 10px; border-top: 1px solid var(--sq-color-border); }
</style>
