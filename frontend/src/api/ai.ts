import { ElMessage } from 'element-plus'

import type { PageResult } from '@/types/api'
import { clearToken, getToken } from '@/utils/storage'

import { ApiError } from './request'

const AI_BASE = import.meta.env.VITE_AI_API_BASE_URL || '/ai-api/v1'

export interface AiPlanItem {
  productId: number
  productName: string
  qty: number
  unitPrice: number
  subtotal: number
  reason: string
}

export interface AiPlan {
  items: AiPlanItem[]
  totalAmount: number
  suggestions: string[]
  ruleBased: boolean
  conversationId?: number
  messageId?: number
}

export interface AiStreamHandlers {
  onStage?: (stage: string, text: string) => void
  onDelta?: (text: string) => void
  onPlan?: (plan: AiPlan) => void
  onDone?: (conversationId: number, messageId: number) => void
  onError?: (code: number, message: string) => void
}

export interface AiMessage {
  id: number
  conversationId: number
  role: string
  content: string
  stage: string | null
  evidence: unknown
  feedback: number | null
  feedbackReason: string | null
  createdAt: string
}

export interface AiConversation {
  id: number
  title: string
  customerId: number | null
  status: string
  lastMessage: string
  createdAt: string
  updatedAt: string
}

export interface AiConversationDetail extends AiConversation {
  messages: AiMessage[]
}

export interface KbDoc {
  id: number
  title: string
  sourceType: string
  sourceId: number | null
  fileUrl: string | null
  status: string
  chunkCount: number
  errorMsg: string | null
  createdAt: string
  updatedAt: string
}

export interface EvalReport {
  caseCount: number
  recallAt5: number
  mrr: number
  avgLatencyMs: number
  categories: Array<{
    category: string
    caseCount: number
    recallAt5: number
    mrr: number
    avgLatencyMs: number
  }>
}

function redirectLogin(): void {
  clearToken()
  if (!window.location.pathname.startsWith('/login')) {
    const redirect = encodeURIComponent(`${window.location.pathname}${window.location.search}`)
    window.location.href = `/login?redirect=${redirect}`
  }
}

async function aiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  const token = getToken()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  const response = await fetch(`${AI_BASE}${path}`, { ...init, headers })
  const body = await response.json().catch(() => null)
  if (response.status === 401) {
    redirectLogin()
    throw new ApiError(40101, body?.msg ?? '登录已失效')
  }
  if (!response.ok || (body && body.code !== 1)) {
    const code = body?.code ?? response.status
    const message = body?.msg ?? 'AI 服务请求失败'
    if (response.status === 429) ElMessage.error('操作过于频繁，请稍后再试')
    throw new ApiError(code, message)
  }
  return body?.data as T
}

function parseBlock(raw: string, handlers: AiStreamHandlers): void {
  let event = 'message'
  const dataLines: string[] = []
  for (const line of raw.split('\n')) {
    if (line.startsWith('event:')) event = line.slice(6).trim()
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
  }
  if (!dataLines.length || event === 'heartbeat') return
  let data: Record<string, unknown>
  try {
    data = JSON.parse(dataLines.join('\n'))
  } catch {
    return
  }
  if (event === 'stage') handlers.onStage?.(String(data.stage ?? ''), String(data.text ?? ''))
  else if (event === 'delta') handlers.onDelta?.(String(data.text ?? ''))
  else if (event === 'plan') handlers.onPlan?.(data as unknown as AiPlan)
  else if (event === 'error') handlers.onError?.(Number(data.code ?? 50001), String(data.msg ?? 'AI 服务异常'))
  else if (event === 'done') {
    handlers.onDone?.(Number(data.conversationId ?? 0), Number(data.messageId ?? 0))
  }
}

export async function streamChat(
  payload: { conversationId?: number; customerId?: number; message: string },
  handlers: AiStreamHandlers,
  signal?: AbortSignal
): Promise<void> {
  const token = getToken()
  const response = await fetch(`${AI_BASE}/chat`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(payload),
    signal
  })
  if (response.status === 401) {
    redirectLogin()
    throw new ApiError(40101, '登录已失效')
  }
  if (!response.ok) {
    const body = await response.json().catch(() => null)
    throw new ApiError(body?.code ?? response.status, body?.msg ?? 'AI 服务请求失败')
  }
  const reader = response.body?.getReader()
  if (!reader) throw new ApiError(50001, '浏览器不支持流式响应')
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let index = buffer.indexOf('\n\n')
    while (index >= 0) {
      parseBlock(buffer.slice(0, index), handlers)
      buffer = buffer.slice(index + 2)
      index = buffer.indexOf('\n\n')
    }
  }
}

export const aiApi = {
  conversations: (page = 1, size = 10) =>
    aiRequest<PageResult<AiConversation>>(`/conversations?page=${page}&size=${size}`),
  conversation: (id: number) => aiRequest<AiConversationDetail>(`/conversations/${id}`),
  feedback: (messageId: number, feedback: number, reason?: string) =>
    aiRequest<null>(`/messages/${messageId}/feedback`, {
      method: 'POST',
      body: JSON.stringify({ feedback, reason })
    })
}

export const kbApi = {
  page: (params: { status?: string; page: number; size: number }) => {
    const query = new URLSearchParams({
      page: String(params.page),
      size: String(params.size),
      ...(params.status ? { status: params.status } : {})
    })
    return aiRequest<PageResult<KbDoc>>(`/kb/docs?${query.toString()}`)
  },
  upload: (form: FormData) => aiRequest<KbDoc>('/kb/docs', { method: 'POST', body: form }),
  remove: (id: number) => aiRequest<null>(`/kb/docs/${id}`, { method: 'DELETE' }),
  rebuild: (docId?: number) =>
    aiRequest<{ taskId: string; docId: number; status: string }>('/kb/rebuild', {
      method: 'POST',
      body: JSON.stringify(docId ? { docId } : {})
    })
}

export const evalApi = {
  report: () => aiRequest<EvalReport>('/eval/report'),
  run: (caseIds?: number[]) =>
    aiRequest<{ runCount: number; model: string; report: EvalReport }>('/eval/run', {
      method: 'POST',
      body: JSON.stringify(caseIds ? { caseIds } : {})
    })
}
