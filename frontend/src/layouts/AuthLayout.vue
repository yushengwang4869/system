<template>
  <div class="auth-layout">
    <section class="auth-layout__brand">
      <p class="auth-layout__eyebrow">SMARTQUOTE</p>
      <h1 class="auth-layout__title">智选报价云</h1>
      <p class="auth-layout__desc">应急救援训练装备 AI 智能报价与销售协同平台</p>
    </section>
    <section class="auth-layout__panel">
      <router-view />
    </section>
  </div>
</template>

<style scoped>
.auth-layout {
  display: flex;
  min-height: 100vh;
  background: linear-gradient(135deg, #0f172a 0%, #1d4ed8 100%);
}

.auth-layout__brand {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  padding: 64px;
  color: #ffffff;
}

.auth-layout__eyebrow {
  letter-spacing: 6px;
  opacity: 0.72;
}

.auth-layout__title {
  margin-top: 16px;
  font-size: 44px;
  font-weight: 700;
}

.auth-layout__desc {
  margin-top: 16px;
  max-width: 420px;
  line-height: 1.8;
  opacity: 0.82;
}

.auth-layout__panel {
  display: flex;
  width: 460px;
  align-items: center;
  justify-content: center;
  background: var(--sq-color-surface);
  padding: 32px;
}

@media (max-width: 960px) {
  .auth-layout__brand {
    display: none;
  }

  .auth-layout__panel {
    width: 100%;
  }
}
</style>
