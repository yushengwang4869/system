<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'

import { aiApi, streamChat, type AiPlan } from '@/api/ai'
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
  <el-drawer v-model="visible" title="AI 智能选型" size="520px">
    <div class="ai-chat">
      <el-alert
        v-if="aiOffline"
        type="warning"
        :closable="false"
        title="智能助手暂不可用，已切换为关键词筛选"
      />
      <div class="ai-chat__steps">
        <span
          v-for="(step, index) in STEPS"
          :key="step.key"
          class="ai-chat__step"
          :class="{
            'ai-chat__step--active': index + 1 === activeIndex,
            'ai-chat__step--done': index + 1 < activeIndex
          }"
        >
          {{ index + 1 }}. {{ step.label }}
        </span>
      </div>
      <p class="ai-chat__stage">{{ stageText || '描述使用场景、人数与预算，我会给出配置方案' }}</p>

      <div ref="listRef" class="ai-chat__list">
        <div
          v-for="(message, index) in messages"
          :key="index"
          class="ai-chat__message"
          :class="`ai-chat__message--${message.role}`"
        >
          <p class="ai-chat__text">{{ message.content || (streaming ? '正在思考...' : '') }}</p>
          <div v-if="message.plan" class="ai-chat__plan">
            <el-tag v-if="message.plan.ruleBased" type="warning" size="small">规则推荐</el-tag>
            <el-table :data="message.plan.items" size="small" empty-text="当前商品库无匹配项">
              <el-table-column prop="productName" label="商品" min-width="120" show-overflow-tooltip />
              <el-table-column prop="qty" label="数量" width="55" />
              <el-table-column label="小计" width="90">
                <template #default="{ row }">{{ formatMoney(row.subtotal) }}</template>
              </el-table-column>
              <el-table-column prop="reason" label="理由" min-width="120" show-overflow-tooltip />
            </el-table>
            <div class="ai-chat__total">合计 {{ formatMoney(message.plan.totalAmount) }}</div>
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

      <div class="ai-chat__input">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          maxlength="2000"
          placeholder="例如：200 人支队，预算 50 万，要体能考核和理论考核"
          @keyup.ctrl.enter="send"
        />
        <el-button type="primary" :loading="streaming" @click="send">发送</el-button>
      </div>
    </div>
  </el-drawer>
</template>

<style scoped>
.ai-chat { display: flex; flex-direction: column; height: 100%; }
.ai-chat__steps { display: flex; flex-wrap: wrap; gap: 6px 12px; margin: 12px 0 8px; }
.ai-chat__step { font-size: 11px; color: var(--sq-color-text-secondary); white-space: nowrap; }
.ai-chat__step--active { font-weight: 600; color: var(--sq-color-primary); }
.ai-chat__step--done { color: var(--sq-color-success); }
.ai-chat__stage { min-height: 20px; font-size: 12px; color: var(--sq-color-text-secondary); }
.ai-chat__list { flex: 1; min-height: 260px; overflow-y: auto; padding: 12px 0; }
.ai-chat__message { max-width: 92%; margin-bottom: 12px; padding: 10px 12px; border-radius: 10px; }
.ai-chat__message--user { margin-left: auto; background: var(--sq-color-primary-soft); }
.ai-chat__message--assistant { background: var(--sq-color-surface); border: 1px solid var(--sq-color-border); }
.ai-chat__text { white-space: pre-wrap; line-height: 1.7; }
.ai-chat__plan { margin-top: 10px; }
.ai-chat__total { margin-top: 8px; font-size: 15px; font-weight: 600; text-align: right; color: var(--sq-color-danger); }
.ai-chat__suggestions { padding-left: 18px; margin-top: 8px; font-size: 12px; color: var(--sq-color-text-secondary); }
.ai-chat__suggestions li { margin-top: 4px; }
.ai-chat__actions { display: flex; gap: 10px; align-items: center; justify-content: flex-end; margin-top: 10px; }
.ai-chat__input { display: flex; gap: 10px; align-items: flex-end; padding-top: 10px; border-top: 1px solid var(--sq-color-border); }
</style>
