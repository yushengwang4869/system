<script setup lang="ts">
import { Check, Cpu, MagicStick } from '@element-plus/icons-vue'
import { onBeforeUnmount, onMounted, ref } from 'vue'

import { prefersReducedMotion } from '@/utils/device'

interface Particle {
  x: number
  y: number
  vx: number
  vy: number
  r: number
}

const canvasRef = ref<HTMLCanvasElement>()
const reduced = prefersReducedMotion()
let rafId = 0
let particles: Particle[] = []
let width = 0
let height = 0
const mouse = { x: -9999, y: -9999, active: false }

function initParticles(): void {
  const count = Math.min(86, Math.max(54, Math.floor((width * height) / 14000)))
  particles = Array.from({ length: count }, () => ({
    x: Math.random() * width,
    y: Math.random() * height,
    vx: (Math.random() - 0.5) * 0.55,
    vy: (Math.random() - 0.5) * 0.55,
    r: 1.3 + Math.random() * 1.6
  }))
}

function resizeCanvas(): void {
  const canvas = canvasRef.value
  if (!canvas) return
  const rect = canvas.getBoundingClientRect()
  width = rect.width
  height = rect.height
  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  canvas.width = Math.max(1, Math.floor(width * dpr))
  canvas.height = Math.max(1, Math.floor(height * dpr))
  const ctx = canvas.getContext('2d')
  if (ctx) {
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  }
  initParticles()
}

function drawFrame(): void {
  const canvas = canvasRef.value
  const ctx = canvas?.getContext('2d')
  if (!canvas || !ctx) return

  ctx.clearRect(0, 0, width, height)

  for (let i = 0; i < particles.length; i += 1) {
    const p = particles[i]
    p.x += p.vx
    p.y += p.vy

    if (p.x < 0 || p.x > width) p.vx *= -1
    if (p.y < 0 || p.y > height) p.vy *= -1

    if (mouse.active) {
      const dx = mouse.x - p.x
      const dy = mouse.y - p.y
      const dist = Math.hypot(dx, dy)
      if (dist > 4 && dist < 160) {
        p.x += dx * 0.012
        p.y += dy * 0.012
      }
    }

    ctx.beginPath()
    ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(125, 211, 252, 0.78)'
    ctx.fill()

    for (let j = i + 1; j < particles.length; j += 1) {
      const q = particles[j]
      const dist = Math.hypot(p.x - q.x, p.y - q.y)
      if (dist < 124) {
        const alpha = (1 - dist / 124) * 0.34
        ctx.beginPath()
        ctx.moveTo(p.x, p.y)
        ctx.lineTo(q.x, q.y)
        ctx.strokeStyle = `rgba(56, 189, 248, ${alpha.toFixed(3)})`
        ctx.lineWidth = 1
        ctx.stroke()
      }
    }
  }

  rafId = requestAnimationFrame(drawFrame)
}

function startLoop(): void {
  if (reduced || rafId || document.hidden) return
  rafId = requestAnimationFrame(drawFrame)
}

function stopLoop(): void {
  if (rafId) {
    cancelAnimationFrame(rafId)
    rafId = 0
  }
}

function handleMouseMove(event: MouseEvent): void {
  const canvas = canvasRef.value
  if (!canvas) return
  const rect = canvas.getBoundingClientRect()
  mouse.x = event.clientX - rect.left
  mouse.y = event.clientY - rect.top
  mouse.active = true
}

function handleMouseLeave(): void {
  mouse.active = false
}

function handleVisibilityChange(): void {
  if (document.hidden) {
    stopLoop()
  } else {
    startLoop()
  }
}

onMounted(() => {
  if (reduced) return
  resizeCanvas()
  startLoop()
  window.addEventListener('resize', resizeCanvas)
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  stopLoop()
  window.removeEventListener('resize', resizeCanvas)
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})
</script>

<template>
  <div class="auth-layout">
    <section
      class="auth-layout__brand"
      @mousemove="handleMouseMove"
      @mouseleave="handleMouseLeave"
    >
      <canvas v-if="!reduced" ref="canvasRef" class="auth-layout__canvas" aria-hidden="true" />
      <div class="auth-layout__grid" aria-hidden="true" />
      <div class="auth-layout__glow auth-layout__glow--top" aria-hidden="true" />
      <div class="auth-layout__glow auth-layout__glow--bottom" aria-hidden="true" />

      <div class="auth-layout__brand-inner">
        <span class="auth-layout__eyebrow">
          <i class="auth-layout__eyebrow-dot" />
          SMARTQUOTE CLOUD
        </span>
        <h1 class="auth-layout__title">智选报价云</h1>
        <p class="auth-layout__desc">
          面向应急救援训练装备供应商的 AI 智能报价与销售协同平台，从自然语言选型到可解释算价、审批与转单一步到位。
        </p>

        <div class="auth-layout__pills">
          <span class="auth-pill">
            <el-icon><MagicStick /></el-icon>
            AI 智能选型
          </span>
          <span class="auth-pill">
            <el-icon><Cpu /></el-icon>
            可解释报价
          </span>
          <span class="auth-pill">
            <el-icon><Check /></el-icon>
            审批留痕
          </span>
        </div>

        <div class="auth-layout__highlights">
          <div>
            <strong>RAG + 流式推理</strong>
            <span>需求秒级匹配装备清单</span>
          </div>
          <div>
            <strong>阶梯算价引擎</strong>
            <span>版本快照与多方案对比</span>
          </div>
          <div>
            <strong>经营数据大屏</strong>
            <span>转化率与业绩实时洞察</span>
          </div>
        </div>
      </div>
    </section>

    <section class="auth-layout__panel">
      <div class="auth-layout__card">
        <router-view />
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth-layout {
  display: flex;
  min-height: 100vh;
  overflow-x: hidden;
  background: linear-gradient(135deg, #060e20 0%, #0f2554 55%, #1d4ed8 100%);
}

.auth-layout__brand {
  position: relative;
  display: flex;
  flex: 1;
  min-width: 0;
  align-items: center;
  padding: clamp(32px, 5vw, 72px);
  overflow: hidden;
  color: #ffffff;
}

.auth-layout__canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.auth-layout__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(125, 211, 252, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(125, 211, 252, 0.08) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(circle at 38% 50%, #000 10%, transparent 78%);
  pointer-events: none;
}

.auth-layout__glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.auth-layout__glow--top {
  top: -120px;
  right: -80px;
  width: 420px;
  height: 420px;
  background: radial-gradient(circle, rgba(56, 189, 248, 0.28), transparent 68%);
}

.auth-layout__glow--bottom {
  bottom: -140px;
  left: -60px;
  width: 380px;
  height: 380px;
  background: radial-gradient(circle, rgba(37, 99, 235, 0.35), transparent 68%);
}

.auth-layout__brand-inner {
  position: relative;
  z-index: 1;
  max-width: 580px;
}

.auth-layout__eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border: 1px solid rgba(125, 211, 252, 0.35);
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.42);
  color: #bae6fd;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 3px;
}

.auth-layout__eyebrow-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #38bdf8;
  box-shadow: 0 0 10px #38bdf8;
}

.auth-layout__title {
  margin-top: 22px;
  font-size: clamp(36px, 3.8vw, 54px);
  font-weight: 800;
  letter-spacing: 2px;
  line-height: 1.15;
  background: linear-gradient(95deg, #ffffff 15%, #bae6fd 58%, #38bdf8 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.auth-layout__desc {
  margin-top: 18px;
  max-width: 500px;
  color: rgba(226, 232, 240, 0.88);
  font-size: 15px;
  line-height: 1.85;
}

.auth-layout__pills {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 26px;
}

.auth-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border: 1px solid rgba(125, 211, 252, 0.32);
  border-radius: 999px;
  background: rgba(15, 34, 68, 0.58);
  color: #e0f2fe;
  font-size: 13px;
  font-weight: 500;
}

.auth-layout__highlights {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-top: 34px;
  padding-top: 24px;
  border-top: 1px solid rgba(148, 163, 184, 0.22);
}

.auth-layout__highlights strong {
  display: block;
  font-size: 14px;
  color: #f8fafc;
}

.auth-layout__highlights span {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  color: #93c5fd;
}

.auth-layout__panel {
  position: relative;
  z-index: 1;
  display: flex;
  width: clamp(410px, 34vw, 480px);
  flex: none;
  align-items: center;
  justify-content: center;
  padding: 28px;
  background: rgba(248, 250, 252, 0.96);
}

.auth-layout__card {
  width: 100%;
  max-width: 390px;
  padding: 32px 28px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: var(--sq-radius-xl);
  box-shadow: 0 24px 60px -20px rgba(37, 99, 235, 0.35);
}

@media (max-width: 960px) {
  .auth-layout__brand {
    display: none;
  }

  .auth-layout__panel {
    width: 100%;
    background: linear-gradient(135deg, #0b1630 0%, #1d4ed8 100%);
  }
}
</style>
