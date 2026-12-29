<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <div class="notfound cy-grain">
    <span class="glow" aria-hidden="true" />

    <main class="inner">
      <p class="eyebrow">未找到 / NOT FOUND</p>
      <h1 class="code">404</h1>
      <p class="line">这一页还没有被写进档案。</p>
      <div class="rule" aria-hidden="true" />

      <div class="actions">
        <RouterLink to="/" class="home">回到首页</RouterLink>
        <RouterLink to="/archives" class="archive">去翻档案 <span aria-hidden="true">→</span></RouterLink>
      </div>
    </main>

    <p class="foot">承艺 · 非遗数字传承平台</p>
  </div>
</template>

<style scoped>
.notfound {
  position: relative;
  display: flex;
  min-height: 100vh;
  overflow: hidden;
  flex-direction: column;
  padding: 0 24px;
  background: var(--ink-deep);
  color: var(--cream);
}

.notfound::before {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(90% 70% at 80% 0%, rgba(176, 141, 87, 0.18), transparent 62%),
    radial-gradient(70% 60% at 6% 100%, rgba(166, 75, 60, 0.12), transparent 70%);
  content: '';
  pointer-events: none;
}

.glow {
  position: absolute;
  top: -140px;
  right: -140px;
  width: 360px;
  height: 360px;
  border: 1px solid rgba(248, 243, 231, 0.08);
  border-radius: 50%;
  box-shadow: 0 0 0 40px rgba(248, 243, 231, 0.025);
  pointer-events: none;
}

.inner {
  position: relative;
  z-index: 2;
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: clamp(72px, 10vw, 120px) 0 clamp(40px, 5vw, 64px);
  text-align: center;
  animation: fade-in 0.5s var(--ease-out) backwards;
}

.eyebrow {
  margin: 0 0 clamp(18px, 3vw, 30px);
  color: var(--gold);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.32em;
}

.code {
  margin: 0;
  color: var(--cream);
  font-family: "Cormorant Garamond", var(--serif);
  font-size: clamp(150px, 26vw, 300px);
  font-weight: 600;
  line-height: 0.8;
  letter-spacing: 0.02em;
}

.line {
  margin: clamp(30px, 4vw, 46px) 0 0;
  color: var(--cream-dim);
  font-family: var(--serif);
  font-size: clamp(15px, 1.6vw, 19px);
  letter-spacing: 0.1em;
}

.rule {
  width: 56px;
  height: 1px;
  margin: clamp(28px, 4vw, 40px) auto clamp(24px, 3vw, 36px);
  background: rgba(248, 243, 231, 0.3);
}

.actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: clamp(20px, 3vw, 36px);
}

.home {
  display: inline-flex;
  height: 46px;
  align-items: center;
  justify-content: center;
  padding: 0 30px;
  border: 1px solid var(--gold);
  color: var(--gold);
  font-size: 12px;
  letter-spacing: 0.18em;
  transition: background-color var(--dur) ease, color var(--dur) ease;
}

.home:hover {
  background: var(--gold);
  color: var(--ink-deep);
}

.archive {
  padding-bottom: 3px;
  border-bottom: 1px solid rgba(248, 243, 231, 0.26);
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.14em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.archive:hover {
  border-bottom-color: var(--gold);
  color: var(--gold);
}

.foot {
  position: relative;
  z-index: 2;
  margin: 0;
  padding-bottom: clamp(24px, 4vw, 40px);
  color: rgba(248, 243, 231, 0.34);
  font-size: 11px;
  letter-spacing: 0.2em;
  text-align: center;
}

@keyframes fade-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 640px) {
  .notfound {
    padding: 0 20px;
  }

  .inner {
    padding: 56px 0 32px;
  }

  .code {
    font-size: clamp(120px, 40vw, 170px);
  }

  .line {
    letter-spacing: 0.06em;
  }

  .actions {
    width: 100%;
    flex-direction: column;
    gap: 18px;
  }

  .home {
    width: 100%;
    max-width: 260px;
  }
}
</style>
