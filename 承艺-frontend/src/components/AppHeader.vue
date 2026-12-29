<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { fetchUnreadNotificationCount } from '@/api/notification'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const menuOpen = ref(false)
const scrolled = ref(false)
const unreadCount = ref(0)

async function loadUnreadCount() {
  if (!auth.isLoggedIn) {
    unreadCount.value = 0
    return
  }
  try {
    unreadCount.value = await fetchUnreadNotificationCount()
  } catch {
    unreadCount.value = 0
  }
}

interface NavItem {
  to: string
  label: string
}

const desktopItems = computed<NavItem[]>(() => {
  const items: NavItem[] = [
    { to: '/archives', label: '非遗档案' },
    { to: '/heritage-map', label: '非遗地图' },
    { to: '/studio', label: 'AI 工坊' },
    { to: '/gallery', label: '数字展厅' },
    { to: '/curations', label: '专题策展' },
    { to: '/questions', label: '问答' },
    { to: '/heritage-calendar', label: '文化日历' },
    { to: '/courses', label: '课程' },
    { to: '/posts', label: '社区' },
  ]
  if (auth.user?.role === 'MASTER' || auth.isAdmin) {
    items.push({ to: '/master/workbench', label: '工作台' })
  }
  if (auth.isAdmin) items.push({ to: '/admin', label: '管理后台' })
  return items
})

const mobileItems = computed<NavItem[]>(() => [
  ...desktopItems.value,
  { to: '/learning-path', label: '学习路径' },
  { to: '/daily-knowledge', label: '每日知识' },
  { to: '/heritage-quiz', label: '答题闯关' },
  { to: '/leaderboard', label: '排行榜' },
  ...(auth.isLoggedIn ? [
    { to: '/checkin', label: '每日签到' },
    { to: '/messages', label: '私信' },
    { to: '/points', label: '积分勋章' },
    { to: '/bookings', label: '我的预约' },
    { to: '/learning/plans', label: '学习计划' },
    { to: '/learning/wrong-questions', label: '错题本' },
    { to: '/curations/mine', label: '我的策展' },
    { to: '/appeals/mine', label: '我的申诉' },
    { to: '/notifications', label: `站内消息${unreadCount.value ? `（${unreadCount.value}）` : ''}` },
    { to: '/reports/mine', label: '我的举报' },
  ] : []),
])

function onScroll() {
  const next = window.scrollY > 8
  if (next !== scrolled.value) scrolled.value = next
}

/** 悬停或聚焦时预取目标路由的代码块，缩短首次点击等待。 */
function prefetch(to: string) {
  const resolved = router.resolve(to)
  const record = resolved.matched[resolved.matched.length - 1]
  const component = record?.components?.default
  if (typeof component === 'function') void (component as () => Promise<unknown>)()
}

function handleLogout() {
  auth.logout()
  void router.push('/')
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') menuOpen.value = false
}

watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    void loadUnreadCount()
  },
)

watch(() => auth.isLoggedIn, () => { void loadUnreadCount() }, { immediate: true })

watch(menuOpen, (open) => {
  document.body.style.overflow = open ? 'hidden' : ''
})

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('cy:notification-change', loadUnreadCount)
  onScroll()
  void loadUnreadCount()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('cy:notification-change', loadUnreadCount)
  document.body.style.overflow = ''
})
</script>

<template>
  <header class="header" :class="{ scrolled }">
    <div class="cy-container header-inner">
      <RouterLink to="/" class="brand" aria-label="承艺首页">
        <span class="brand-seal">承</span>
        <span class="brand-name">艺</span>
        <span class="brand-sub">非遗数字传承</span>
      </RouterLink>

      <nav class="nav" aria-label="主导航">
        <RouterLink
          v-for="item in desktopItems"
          :key="item.to"
          :to="item.to"
          @mouseenter="prefetch(item.to)"
          @focus="prefetch(item.to)"
        >
          {{ item.label }}
        </RouterLink>
      </nav>

      <div class="actions">
        <template v-if="auth.isLoggedIn">
          <RouterLink to="/notifications" class="notification-link" aria-label="站内消息">
            消息<span v-if="unreadCount" class="unread-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </RouterLink>
          <RouterLink to="/me" class="user">{{ auth.user?.nickname || '我的' }}</RouterLink>
          <button class="logout" type="button" @click="handleLogout">退出</button>
        </template>
        <RouterLink v-else to="/login" class="cy-btn-solid login-btn">登录</RouterLink>
        <button
          class="menu-toggle"
          type="button"
          :aria-expanded="menuOpen"
          aria-controls="mobile-nav"
          :aria-label="menuOpen ? '收起导航' : '展开导航'"
          @click="menuOpen = !menuOpen"
        >
          <span class="menu-bars" aria-hidden="true"><i /><i /><i /></span>
        </button>
      </div>
    </div>

    <Teleport to="body">
      <Transition name="drawer">
        <div v-if="menuOpen" class="drawer" @click.self="menuOpen = false">
          <nav id="mobile-nav" class="drawer-panel" aria-label="移动端导航">
            <p class="drawer-title">导 航</p>
            <RouterLink v-for="item in mobileItems" :key="item.to" :to="item.to">
              {{ item.label }}
            </RouterLink>
            <div class="drawer-actions">
              <template v-if="auth.isLoggedIn">
                <RouterLink to="/me" class="cy-btn">我的</RouterLink>
                <button type="button" class="cy-btn" @click="handleLogout">退出登录</button>
              </template>
              <RouterLink v-else to="/login" class="cy-btn-solid">登录 / 注册</RouterLink>
            </div>
          </nav>
        </div>
      </Transition>
    </Teleport>
  </header>
</template>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: var(--z-header);
  border-bottom: 1px solid transparent;
  background: rgba(246, 243, 236, 0.86);
  backdrop-filter: blur(12px);
  transition: background-color var(--dur) ease, border-color var(--dur) ease,
    box-shadow var(--dur) ease;
}

.header.scrolled {
  border-bottom-color: var(--line);
  background: rgba(246, 243, 236, 0.97);
  box-shadow: 0 8px 28px rgba(38, 34, 28, 0.06);
}

.header-inner {
  display: flex;
  height: var(--header-h);
  align-items: center;
  gap: clamp(16px, 2.4vw, 32px);
}

.brand {
  display: flex;
  flex-shrink: 0;
  align-items: baseline;
  gap: 4px;
  font-family: var(--serif);
  font-size: 22px;
  letter-spacing: 0.08em;
}

.brand-seal {
  display: inline-flex;
  width: 30px;
  height: 30px;
  align-items: center;
  justify-content: center;
  background: var(--cinnabar);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.18);
  color: #fff;
  font-size: 18px;
  line-height: 1;
  transition: transform var(--dur) var(--ease-out);
}

.brand:hover .brand-seal {
  transform: rotate(-4deg) scale(1.04);
}

.brand-name {
  font-size: 24px;
}

.brand-sub {
  margin-left: 8px;
  color: var(--dai-soft);
  font-family: var(--sans);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.nav {
  display: flex;
  gap: clamp(12px, 1.7vw, 24px);
  margin-left: auto;
  font-size: 14px;
}

.nav a {
  position: relative;
  padding: 6px 2px;
  color: var(--ink-2);
  transition: color var(--dur-fast) ease;
}

.nav a::after {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--cinnabar);
  content: '';
  transform: scaleX(0);
  transform-origin: left;
  transition: transform var(--dur) var(--ease-out);
}

.nav a:hover,
.nav a.router-link-active {
  color: var(--cinnabar);
}

.nav a:hover::after,
.nav a.router-link-active::after {
  transform: scaleX(1);
}

.actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 14px;
  font-size: 14px;
}

.login-btn {
  height: 34px;
  padding: 0 18px;
}

.notification-link {
  position: relative;
  color: var(--dai);
}

.unread-badge {
  display: inline-grid;
  min-width: 18px;
  height: 18px;
  margin-left: 4px;
  padding: 0 4px;
  place-items: center;
  border-radius: 9px;
  background: var(--cinnabar);
  color: #fff;
  font-size: 10px;
  line-height: 1;
}

.user {
  max-width: 120px;
  overflow: hidden;
  color: var(--dai);
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--dur-fast) ease;
}

.user:hover {
  color: var(--cinnabar);
}

.logout {
  border: none;
  background: none;
  color: var(--dai-soft);
  cursor: pointer;
  transition: color var(--dur-fast) ease;
}

.logout:hover {
  color: var(--cinnabar);
}

.menu-toggle {
  display: none;
  width: 38px;
  height: 34px;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line);
  background: transparent;
  cursor: pointer;
}

.menu-bars {
  display: grid;
  gap: 4px;
}

.menu-bars i {
  display: block;
  width: 16px;
  height: 1px;
  background: var(--dai);
  transition: transform var(--dur) var(--ease-out), opacity var(--dur) ease;
}

.drawer {
  position: fixed;
  inset: 0;
  z-index: var(--z-overlay);
  display: flex;
  justify-content: flex-end;
  background: rgba(38, 34, 28, 0.28);
  backdrop-filter: blur(2px);
}

.drawer-panel {
  display: flex;
  width: min(360px, 86vw);
  height: 100%;
  flex-direction: column;
  gap: 2px;
  overflow-y: auto;
  padding: 78px 24px 32px;
  border-left: 1px solid var(--line);
  background: var(--paper);
  box-shadow: -18px 0 48px rgba(38, 34, 28, 0.12);
}

.drawer-title {
  margin: 0 0 14px;
  color: var(--cinnabar);
  font-size: var(--fs-xs);
  letter-spacing: 0.28em;
}

.drawer-panel > a {
  padding: 14px 4px;
  border-bottom: 1px solid var(--line-soft);
  color: var(--ink-2);
  font-family: var(--serif);
  font-size: 17px;
  transition: color var(--dur-fast) ease, padding-left var(--dur) var(--ease-out);
}

.drawer-panel > a:hover,
.drawer-panel > a.router-link-active {
  padding-left: 8px;
  color: var(--cinnabar);
}

.drawer-actions {
  display: grid;
  gap: 10px;
  margin-top: 24px;
}

.drawer-enter-active,
.drawer-leave-active {
  transition: opacity var(--dur) ease;
}

.drawer-enter-active .drawer-panel,
.drawer-leave-active .drawer-panel {
  transition: transform var(--dur-slow) var(--ease-out);
}

.drawer-enter-from,
.drawer-leave-to {
  opacity: 0;
}

.drawer-enter-from .drawer-panel,
.drawer-leave-to .drawer-panel {
  transform: translateX(100%);
}

@media (max-width: 1024px) {
  .brand-sub {
    display: none;
  }
}

@media (max-width: 900px) {
  .nav {
    display: none;
  }

  .actions {
    margin-left: auto;
  }

  .menu-toggle {
    display: inline-flex;
  }
}

@media (max-width: 480px) {
  .user {
    display: none;
  }
}
</style>
