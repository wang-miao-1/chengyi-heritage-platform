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
        <p class="brand-line">让手艺，在数字里继续生长。</p>
      </div>

      <nav class="nav" aria-label="页脚导航">
        <p class="col-label">浏览</p>
        <ul class="nav-col">
          <li><RouterLink to="/archives">档案</RouterLink></li>
          <li><RouterLink to="/gallery">展厅</RouterLink></li>
          <li><RouterLink to="/courses">课程</RouterLink></li>
        </ul>
        <ul class="nav-col">
          <li><RouterLink to="/posts">社区</RouterLink></li>
          <li><RouterLink to="/studio">AI 工坊</RouterLink></li>
          <li><RouterLink to="/learning-path">学习路径</RouterLink></li>
        </ul>
      </nav>

      <div class="meta">
        <p class="col-label">联系与说明</p>
        <p>邮箱：contact@chengyi.example（示例地址）</p>
        <p>承艺把非遗档案、学习练习与 AI 点评放在同一条路径上，供毕业设计演示使用。</p>
        <p class="record">备案号待补充</p>
      </div>
    </div>

    <div class="cy-container footer-bottom">
      <p>© 2026 承艺 · 非遗数字传承平台｜毕业设计演示</p>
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
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.95fr) minmax(0, 1.1fr);
  gap: clamp(36px, 5vw, 72px);
  padding-block: clamp(56px, 7vw, 88px) clamp(36px, 4vw, 52px);
}

/* 左：品牌署名 */
.brand-mark {
  display: flex;
  align-items: center;
  gap: 16px;
}

.brand-name {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(28px, 2.4vw, 32px);
  font-weight: 600;
  letter-spacing: 0.18em;
  line-height: 1;
}

.brand-seal {
  display: grid;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  place-items: center;
  background: var(--cinnabar);
  box-shadow: inset 0 0 0 1px rgba(248, 243, 231, 0.3);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 15px;
  line-height: 1;
  transform: rotate(-3deg);
}

.brand-line {
  max-width: 260px;
  margin: 22px 0 0;
  color: var(--cream-dim);
  font-size: 14px;
  line-height: 1.9;
  letter-spacing: 0.04em;
}

/* 中：两列导航 */
.col-label {
  margin: 0 0 18px;
  color: var(--gold);
  font-size: 11px;
  letter-spacing: 0.26em;
  line-height: 1;
}

.nav {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 24px;
  align-content: start;
}

.nav .col-label {
  grid-column: 1 / -1;
}

.nav-col {
  margin: 0;
  padding: 0;
  list-style: none;
}

.nav-col li + li {
  margin-top: 12px;
}

.nav-col a {
  color: var(--cream-dim);
  font-size: 13px;
  letter-spacing: 0.08em;
  transition: color var(--dur) ease;
}

.nav-col a:hover {
  color: var(--gold);
}

/* 右：联系与说明 */
.meta p {
  margin: 0 0 10px;
  color: var(--cream-dim);
  font-size: 12px;
  line-height: 1.9;
}

.meta .record {
  margin: 18px 0 0;
  padding-top: 14px;
  border-top: 1px solid rgba(248, 243, 231, 0.14);
  color: rgba(248, 243, 231, 0.46);
  font-size: 11px;
  letter-spacing: 0.1em;
}

.footer-bottom {
  position: relative;
  z-index: 2;
  padding-block: 20px 24px;
  border-top: 1px solid rgba(248, 243, 231, 0.14);
}

.footer-bottom p {
  margin: 0;
  color: rgba(248, 243, 231, 0.46);
  font-size: 11px;
  letter-spacing: 0.1em;
  line-height: 1.8;
}

@media (max-width: 900px) {
  .footer-inner {
    grid-template-columns: minmax(0, 1fr);
    gap: 40px;
  }

  .brand-line {
    max-width: none;
  }

  .nav {
    max-width: 320px;
  }
}

@media (max-width: 640px) {
  .footer-inner {
    gap: 32px;
    padding-block: 48px 32px;
  }

  .footer-bottom {
    padding-block: 18px 20px;
  }
}
</style>
