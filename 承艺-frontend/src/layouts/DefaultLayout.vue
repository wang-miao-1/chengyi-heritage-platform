<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import AppHeader from '@/components/AppHeader.vue'
import AppFooter from '@/components/AppFooter.vue'
import BackToTop from '@/components/BackToTop.vue'
import ToastHost from '@/components/ui/ToastHost.vue'

const route = useRoute()
// 登录页使用沉浸式双栏，隐藏全站导航，换成极简顶栏
const isAuthRoute = computed(() => route.name === 'login')
</script>

<template>
  <a class="cy-skip-link" href="#main">跳到主要内容</a>
  <div class="layout" :class="{ 'layout--auth': isAuthRoute }">
    <AppHeader v-if="!isAuthRoute" />
    <header v-else class="auth-bar">
      <div class="auth-bar-inner">
        <RouterLink to="/" class="auth-brand">承艺</RouterLink>
        <RouterLink to="/" class="auth-back">返回首页</RouterLink>
      </div>
    </header>

    <main id="main" class="layout-main" tabindex="-1">
      <!-- 子路由出口：页面切换统一做轻量淡入，避免生硬跳变 -->
      <RouterView v-slot="{ Component }">
        <Transition name="page" mode="out-in">
          <component :is="Component" :key="route.path" />
        </Transition>
      </RouterView>
    </main>

    <AppFooter v-if="!isAuthRoute" />
    <BackToTop v-if="!isAuthRoute" />
    <ToastHost />
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  min-height: 100vh;
  flex-direction: column;
}

.layout-main {
  flex: 1;
}

.layout-main:focus {
  outline: none;
}

/* 登录页：正文撑满剩余高度，供双栏铺满视口 */
.layout--auth .layout-main {
  display: flex;
  flex-direction: column;
}

.auth-bar {
  border-bottom: 1px solid rgba(248, 243, 231, 0.12);
  background: var(--ink-deep);
  color: var(--cream);
}

.auth-bar-inner {
  display: flex;
  width: min(1180px, calc(100% - 48px));
  height: var(--header-h);
  align-items: center;
  justify-content: space-between;
  margin: 0 auto;
}

.auth-brand {
  color: var(--cream);
  font-family: var(--serif);
  font-size: 21px;
  font-weight: 600;
  letter-spacing: 0.2em;
  transition: color var(--dur) ease;
}

.auth-brand:hover {
  color: var(--gold);
}

.auth-back {
  padding-bottom: 2px;
  border-bottom: 1px solid transparent;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.12em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.auth-back:hover {
  border-bottom-color: var(--gold);
  color: var(--gold);
}

@media (max-width: 768px) {
  .auth-bar-inner {
    width: calc(100% - 32px);
  }
}
</style>
