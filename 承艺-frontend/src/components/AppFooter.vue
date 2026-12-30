<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <footer class="footer cy-grain">
    <div class="cy-container footer-inner">
      <div class="brand">
        <div class="brand-mark">
          <p class="brand-name">承艺</p>
          <span class="brand-seal" aria-hidden="true">承</span>
        </div>
        <p class="brand-line">以数字档案留存手艺肌理，以人工智能辅助传承研习，让古老技艺在当代继续生长。</p>
      </div>

      <nav class="nav-col" aria-label="非遗典藏">
        <p class="col-label">典藏探索</p>
        <ul>
          <li><RouterLink to="/archives">非遗档案</RouterLink></li>
          <li><RouterLink to="/heritage-map">非遗地图</RouterLink></li>
          <li><RouterLink to="/curations">专题策展</RouterLink></li>
          <li><RouterLink to="/daily-knowledge">每日知识</RouterLink></li>
        </ul>
      </nav>

      <nav class="nav-col" aria-label="工坊研习">
        <p class="col-label">工坊研习</p>
        <ul>
          <li><RouterLink to="/studio">AI 工坊</RouterLink></li>
          <li><RouterLink to="/gallery">数字展厅</RouterLink></li>
          <li><RouterLink to="/courses">精品课程</RouterLink></li>
          <li><RouterLink to="/learning-path">学习路径</RouterLink></li>
        </ul>
      </nav>

      <nav class="nav-col" aria-label="艺林互动">
        <p class="col-label">艺林互动</p>
        <ul>
          <li><RouterLink to="/posts">社区动态</RouterLink></li>
          <li><RouterLink to="/questions">问答社区</RouterLink></li>
          <li><RouterLink to="/heritage-calendar">文化日历</RouterLink></li>
          <li><RouterLink to="/apply-master">成为传承人</RouterLink></li>
        </ul>
      </nav>
    </div>

    <div class="cy-container footer-bottom">
      <p>© 2026 承艺 · AI 非遗数字传承平台</p>
      <p class="footer-note">典藏 · 研习 · 评鉴 · 共创</p>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  background: var(--ink-deep);
  color: var(--cream);
}

.footer-inner {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) repeat(3, minmax(0, 1fr));
  gap: clamp(32px, 4vw, 56px);
  padding-block: clamp(56px, 7vw, 84px) clamp(36px, 4vw, 48px);
}

.brand-mark {
  display: flex;
  align-items: center;
  gap: 14px;
}

.brand-name {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(26px, 2.2vw, 30px);
  font-weight: 600;
  letter-spacing: 0.18em;
  line-height: 1;
}

.brand-seal {
  display: grid;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  place-items: center;
  background: var(--cinnabar);
  box-shadow: inset 0 0 0 1px rgba(248, 243, 231, 0.28);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 14px;
  line-height: 1;
  transform: rotate(-3deg);
}

.brand-line {
  max-width: 300px;
  margin: 20px 0 0;
  color: var(--cream-dim);
  font-size: 13px;
  line-height: 1.9;
  letter-spacing: 0.03em;
}

.col-label {
  margin: 0 0 16px;
  color: var(--gold);
  font-size: 11px;
  letter-spacing: 0.24em;
  line-height: 1;
}

.nav-col ul {
  margin: 0;
  padding: 0;
  list-style: none;
}

.nav-col li + li {
  margin-top: 11px;
}

.nav-col a {
  color: var(--cream-dim);
  font-size: 13px;
  letter-spacing: 0.06em;
  transition: color var(--dur) ease;
}

.nav-col a:hover {
  color: var(--gold);
}

.footer-bottom {
  position: relative;
  z-index: 2;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-block: 20px 24px;
  border-top: 1px solid rgba(248, 243, 231, 0.14);
}

.footer-bottom p {
  margin: 0;
  color: rgba(248, 243, 231, 0.48);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.footer-note {
  letter-spacing: 0.22em !important;
}

@media (max-width: 900px) {
  .footer-inner {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 36px 28px;
  }

  .brand {
    grid-column: 1 / -1;
  }

  .brand-line {
    max-width: none;
  }
}

@media (max-width: 520px) {
  .footer-inner {
    grid-template-columns: 1fr;
    gap: 28px;
    padding-block: 44px 28px;
  }
}
</style>
