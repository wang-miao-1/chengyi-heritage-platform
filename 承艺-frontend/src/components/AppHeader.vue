<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { fetchUnreadNotificationCount } from '@/api/notification'
import CommandSearch from '@/components/ui/CommandSearch.vue'

interface NavLinkItem {
  to: string
  label: string
  desc?: string
}

interface NavGroup {
  key: string
  label: string
  to?: string
  match?: string[]
  children?: NavLinkItem[]
}

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const menuOpen = ref(false)
const searchOpen = ref(false)
const userMenuOpen = ref(false)
const openDropdown = ref<string | null>(null)
const scrolled = ref(false)
const unreadCount = ref(0)
const headerRef = ref<HTMLElement | null>(null)
const heroOverlay = computed(() => route.path === '/' && !scrolled.value)

const navGroups: NavGroup[] = [
  {
    key: 'heritage',
    label: '非遗典藏',
    match: ['/archives', '/heritage-map', '/curations', '/daily-knowledge'],
    children: [
      { to: '/archives', label: '非遗档案', desc: '工艺门类、工序与历史脉络' },
      { to: '/heritage-map', label: '非遗地图', desc: '按地区分布可视化探索' },
      { to: '/curations', label: '专题策展', desc: '主题展览与精选合集' },
      { to: '/daily-knowledge', label: '每日知识', desc: '日积月累的非遗小百科' },
    ],
  },
  { key: 'studio', label: 'AI 工坊', to: '/studio' },
  { key: 'gallery', label: '数字展厅', to: '/gallery' },
  {
    key: 'learning',
    label: '研习课堂',
    match: ['/courses', '/learning-path', '/heritage-quiz', '/heritage-calendar'],
    children: [
      { to: '/courses', label: '精品课程', desc: '系统化学习与章节打卡' },
      { to: '/learning-path', label: '学习路径', desc: '从入门到进阶的推荐路线' },
      { to: '/heritage-quiz', label: '答题闯关', desc: '趣味闯关赚取平台积分' },
      { to: '/heritage-calendar', label: '文化日历', desc: '节庆、仪式、展览与工坊' },
    ],
  },
  {
    key: 'community',
    label: '艺林社区',
    match: ['/posts', '/questions', '/leaderboard'],
    children: [
      { to: '/posts', label: '社区动态', desc: '分享作品与学习心得' },
      { to: '/questions', label: '问答社区', desc: '与传承人、学友解疑答惑' },
      { to: '/leaderboard', label: '排行榜', desc: '积分榜、作品榜与粉丝榜' },
    ],
  },
]

const roleLabel = computed(() => {
  if (auth.isAdmin) return '管理员'
  if (auth.user?.role === 'MASTER') return '认证传承人'
  return '研习学员'
})

const userInitial = computed(() => (auth.user?.nickname?.trim() || '承').slice(0, 1))

const mobileGroups = computed(() => {
  const groups = [
    {
      title: '非遗典藏',
      items: navGroups[0].children ?? [],
    },
    {
      title: '工坊与展厅',
      items: [
        { to: '/studio', label: 'AI 工坊' },
        { to: '/gallery', label: '数字展厅' },
        { to: '/search', label: '全站检索' },
      ],
    },
    {
      title: '研习与社区',
      items: [
        ...(navGroups[3].children ?? []),
        ...(navGroups[4].children ?? []),
      ],
    },
  ]
  if (auth.isLoggedIn) {
    const mine: NavLinkItem[] = [
      { to: '/me', label: '个人中心' },
      { to: '/checkin', label: '每日签到' },
      { to: '/points', label: '积分勋章' },
      { to: '/bookings', label: '我的预约' },
      { to: '/messages', label: '私信会话' },
      { to: '/learning/plans', label: '学习计划' },
      { to: '/learning/wrong-questions', label: '错题本' },
      { to: '/curations/mine', label: '我的策展' },
      { to: '/growth-report', label: '成长报告' },
      { to: '/notifications', label: `站内消息${unreadCount.value ? `（${unreadCount.value}）` : ''}` },
    ]
    if (auth.user?.role === 'MASTER' || auth.isAdmin) {
      mine.unshift({ to: '/master/workbench', label: '传承人工作台' })
    }
    if (auth.isAdmin) {
      mine.unshift({ to: '/admin', label: '运营管理后台' })
    }
    groups.push({ title: '我的服务', items: mine })
  }
  return groups
})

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

function isGroupActive(group: NavGroup) {
  if (group.to) return route.path.startsWith(group.to)
  return Boolean(group.match?.some((prefix) => route.path.startsWith(prefix)))
}

function toggleDropdown(key: string) {
  userMenuOpen.value = false
  openDropdown.value = openDropdown.value === key ? null : key
}

function toggleUserMenu() {
  openDropdown.value = null
  userMenuOpen.value = !userMenuOpen.value
}

function closeMenus() {
  openDropdown.value = null
  userMenuOpen.value = false
}

function onDocumentClick(event: MouseEvent) {
  if (!headerRef.value?.contains(event.target as Node)) {
    closeMenus()
  }
}

function onScroll() {
  const next = window.scrollY > 48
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
  closeMenus()
  menuOpen.value = false
  auth.logout()
  void router.push('/')
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    menuOpen.value = false
    closeMenus()
  }
}

watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    closeMenus()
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
  document.addEventListener('click', onDocumentClick)
  window.addEventListener('cy:notification-change', loadUnreadCount)
  onScroll()
  void loadUnreadCount()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('keydown', onKeydown)
  document.removeEventListener('click', onDocumentClick)
  window.removeEventListener('cy:notification-change', loadUnreadCount)
  document.body.style.overflow = ''
})
</script>

<template>
  <header ref="headerRef" class="header" :class="{ scrolled, 'header--hero': heroOverlay }">
    <div class="cy-container header-inner">
      <RouterLink to="/" class="brand" aria-label="承艺首页">
        <span class="brand-seal">承</span>
        <span class="brand-name">艺</span>
        <span class="brand-sub">非遗数字传承</span>
      </RouterLink>

      <nav class="nav" aria-label="主导航">
        <div
          v-for="group in navGroups"
          :key="group.key"
          class="nav-slot"
          @mouseenter="group.children ? (openDropdown = group.key) : undefined"
          @mouseleave="group.children && openDropdown === group.key ? (openDropdown = null) : undefined"
        >
          <RouterLink
            v-if="group.to"
            :to="group.to"
            class="nav-trigger"
            :class="{ active: isGroupActive(group) }"
            @mouseenter="prefetch(group.to)"
            @focus="prefetch(group.to)"
          >
            {{ group.label }}
          </RouterLink>

          <button
            v-else
            type="button"
            class="nav-trigger nav-btn"
            :class="{ active: isGroupActive(group), open: openDropdown === group.key }"
            :aria-expanded="openDropdown === group.key"
            @click.stop="toggleDropdown(group.key)"
          >
            {{ group.label }}
            <svg class="chevron" viewBox="0 0 12 12" fill="none" aria-hidden="true">
              <path d="M2.5 4.5L6 8L9.5 4.5" stroke="currentColor" stroke-width="1.3" />
            </svg>
          </button>

          <Transition name="dropdown">
            <div v-if="group.children && openDropdown === group.key" class="dropdown-panel">
              <RouterLink
                v-for="child in group.children"
                :key="child.to"
                :to="child.to"
                class="dropdown-item"
                @mouseenter="prefetch(child.to)"
                @click="closeMenus"
              >
                <strong>{{ child.label }}</strong>
                <small v-if="child.desc">{{ child.desc }}</small>
              </RouterLink>
            </div>
          </Transition>
        </div>
      </nav>

      <div class="actions">
        <button
          type="button"
          class="search-trigger"
          aria-label="快捷搜索（Ctrl+K 或 Cmd+K）"
          @click="searchOpen = true"
        >
          <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
            <circle cx="9" cy="9" r="5.8" stroke="currentColor" stroke-width="1.5" />
            <path d="M13.5 13.5L17 17" stroke="currentColor" stroke-width="1.5" stroke-linecap="square" />
          </svg>
          <span class="search-label">搜索</span>
          <kbd class="search-kbd">⌘K</kbd>
        </button>

        <template v-if="auth.isLoggedIn">
          <RouterLink to="/notifications" class="icon-btn" aria-label="站内消息">
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <path d="M10 2.5C7 2.5 5 4.7 5 7.5V11L3.5 13.5H16.5L15 11V7.5C15 4.7 13 2.5 10 2.5Z" stroke="currentColor" stroke-width="1.35" />
              <path d="M8.2 15.5C8.5 16.5 9.2 17 10 17C10.8 17 11.5 16.5 11.8 15.5" stroke="currentColor" stroke-width="1.35" />
            </svg>
            <span v-if="unreadCount" class="unread-dot">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </RouterLink>

          <div class="user-menu-wrap">
            <button
              type="button"
              class="user-chip"
              :aria-expanded="userMenuOpen"
              @click.stop="toggleUserMenu"
            >
              <img v-if="auth.user?.avatarUrl" :src="auth.user.avatarUrl" :alt="auth.user.nickname || '头像'" class="chip-avatar" />
              <span v-else class="chip-avatar chip-avatar--text">{{ userInitial }}</span>
              <span class="chip-name">{{ auth.user?.nickname || '我的' }}</span>
              <svg class="chevron" viewBox="0 0 12 12" fill="none" aria-hidden="true">
                <path d="M2.5 4.5L6 8L9.5 4.5" stroke="currentColor" stroke-width="1.3" />
              </svg>
            </button>

            <Transition name="dropdown">
              <div v-if="userMenuOpen" class="user-dropdown">
                <div class="user-dropdown-head">
                  <strong>{{ auth.user?.nickname || '承艺用户' }}</strong>
                  <span>{{ roleLabel }}</span>
                </div>
                <div class="user-dropdown-list">
                  <RouterLink to="/me" @click="closeMenus">个人中心</RouterLink>
                  <RouterLink to="/checkin" @click="closeMenus">每日签到</RouterLink>
                  <RouterLink to="/points" @click="closeMenus">积分与勋章</RouterLink>
                  <RouterLink to="/bookings" @click="closeMenus">我的预约</RouterLink>
                  <RouterLink to="/messages" @click="closeMenus">私信会话</RouterLink>
                  <RouterLink to="/growth-report" @click="closeMenus">成长报告</RouterLink>
                </div>
                <div v-if="auth.user?.role === 'MASTER' || auth.isAdmin" class="user-dropdown-list user-dropdown-sep">
                  <RouterLink to="/master/workbench" @click="closeMenus">传承人工作台</RouterLink>
                  <RouterLink v-if="auth.isAdmin" to="/admin" @click="closeMenus">运营管理后台</RouterLink>
                </div>
                <div class="user-dropdown-foot">
                  <button type="button" class="dropdown-logout" @click="handleLogout">退出登录</button>
                </div>
              </div>
            </Transition>
          </div>
        </template>

        <RouterLink v-else to="/login" class="cy-btn-solid login-btn">登录 / 注册</RouterLink>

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

    <CommandSearch v-model="searchOpen" />

    <Teleport to="body">
      <Transition name="drawer">
        <div v-if="menuOpen" class="drawer" @click.self="menuOpen = false">
          <nav id="mobile-nav" class="drawer-panel" aria-label="移动端导航">
            <div class="drawer-top">
              <p class="drawer-title">导航目录</p>
              <button type="button" class="drawer-close" aria-label="关闭菜单" @click="menuOpen = false">×</button>
            </div>
            <div v-for="group in mobileGroups" :key="group.title" class="drawer-group">
              <p class="drawer-group-title">{{ group.title }}</p>
              <RouterLink v-for="item in group.items" :key="item.to" :to="item.to">
                {{ item.label }}
              </RouterLink>
            </div>
            <div class="drawer-actions">
              <template v-if="auth.isLoggedIn">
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
  border-bottom: 1px solid rgba(38, 34, 28, 0.06);
  background: rgba(246, 243, 236, 0.88);
  backdrop-filter: blur(14px);
  transition: background-color var(--dur) ease, border-color var(--dur) ease, box-shadow var(--dur) ease;
}

.header.scrolled {
  border-bottom-color: var(--line);
  background: rgba(246, 243, 236, 0.96);
  box-shadow: 0 8px 28px rgba(38, 34, 28, 0.07);
}

/* 首页首屏顶部：透明暗墨玻璃无缝融入主视觉，滚动后平滑过渡回宣纸白（sticky 负底距避免滚动跳动） */
.header.header--hero {
  margin-bottom: calc(-1 * var(--header-h));
  border-bottom-color: rgba(248, 243, 231, 0.09);
  background: rgba(18, 17, 13, 0.34);
  backdrop-filter: blur(12px);
}

.header--hero .brand-name {
  color: var(--cream);
}

.header--hero .brand-sub {
  border-left-color: rgba(248, 243, 231, 0.24);
  color: rgba(248, 243, 231, 0.68);
}

.header--hero .nav-trigger {
  color: rgba(248, 243, 231, 0.86);
}

.header--hero .nav-trigger::after {
  background: var(--gold);
}

.header--hero .nav-trigger:hover,
.header--hero .nav-trigger.active,
.header--hero .nav-trigger.open {
  color: var(--gold);
}

.header--hero .search-trigger {
  border-color: rgba(248, 243, 231, 0.22);
  background: rgba(248, 243, 231, 0.08);
  color: rgba(248, 243, 231, 0.82);
}

.header--hero .search-trigger:hover {
  border-color: var(--gold);
  background: rgba(248, 243, 231, 0.14);
  color: var(--cream);
}

.header--hero .search-kbd {
  border-color: rgba(248, 243, 231, 0.22);
  background: rgba(18, 17, 13, 0.42);
  color: rgba(248, 243, 231, 0.72);
}

.header--hero .icon-btn,
.header--hero .user-chip {
  border-color: rgba(248, 243, 231, 0.2);
  background: rgba(248, 243, 231, 0.08);
  color: var(--cream);
}

.header--hero .icon-btn:hover,
.header--hero .user-chip:hover {
  border-color: var(--gold);
  color: var(--gold);
}

.header--hero .login-btn {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

.header--hero .login-btn:hover {
  border-color: var(--cinnabar-deep);
  background: var(--cinnabar-deep);
}

.header--hero .menu-toggle {
  border-color: rgba(248, 243, 231, 0.28);
  background: rgba(248, 243, 231, 0.08);
}

.header--hero .menu-bars i {
  background: var(--cream);
}

.header-inner {
  display: flex;
  height: var(--header-h);
  align-items: center;
  gap: clamp(16px, 2.2vw, 32px);
}

.brand {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 5px;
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
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.2);
  color: #fff;
  font-size: 17px;
  line-height: 1;
  transition: transform var(--dur) var(--ease-spring);
}

.brand:hover .brand-seal {
  transform: rotate(-5deg) scale(1.05);
}

.brand-name {
  font-size: 24px;
  line-height: 1;
}

.brand-sub {
  margin-left: 8px;
  padding-left: 10px;
  border-left: 1px solid var(--border-strong);
  color: var(--dai-soft);
  font-family: var(--sans);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.nav {
  display: flex;
  align-items: center;
  gap: clamp(6px, 1.3vw, 18px);
  margin-left: 12px;
}

.nav-slot {
  position: relative;
}

.nav-trigger {
  position: relative;
  display: inline-flex;
  height: var(--header-h);
  align-items: center;
  gap: 4px;
  padding: 0 8px;
  color: var(--ink-2);
  font-size: 14px;
  letter-spacing: 0.02em;
  white-space: nowrap;
  transition: color var(--dur-fast) ease;
}

.nav-btn {
  border: none;
  background: transparent;
  cursor: pointer;
}

.nav-trigger::after {
  position: absolute;
  right: 8px;
  bottom: 0;
  left: 8px;
  height: 2px;
  background: var(--cinnabar);
  content: '';
  transform: scaleX(0);
  transform-origin: center;
  transition: transform var(--dur) var(--ease-out);
}

.nav-trigger:hover,
.nav-trigger.active,
.nav-trigger.open {
  color: var(--cinnabar);
}

.nav-trigger.active::after,
.nav-trigger.open::after {
  transform: scaleX(1);
}

.chevron {
  width: 11px;
  height: 11px;
  opacity: 0.65;
  transition: transform var(--dur-fast) ease;
}

.nav-trigger.open .chevron {
  transform: rotate(180deg);
}

.dropdown-panel {
  position: absolute;
  top: calc(100% - 4px);
  left: -8px;
  z-index: 60;
  min-width: 248px;
  padding: 8px;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  box-shadow: var(--shadow-lift);
}

.dropdown-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 12px;
  border-radius: 2px;
  transition: background-color var(--dur-fast) ease, color var(--dur-fast) ease;
}

.dropdown-item:hover,
.dropdown-item.router-link-active {
  background: var(--paper-2);
}

.dropdown-item strong {
  color: var(--ink);
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.03em;
}

.dropdown-item:hover strong,
.dropdown-item.router-link-active strong {
  color: var(--cinnabar);
}

.dropdown-item small {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.4;
}

.actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 10px;
  margin-left: auto;
  font-size: 14px;
}

.search-trigger {
  display: inline-flex;
  height: 34px;
  align-items: center;
  gap: 7px;
  padding: 0 10px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: rgba(252, 250, 245, 0.8);
  color: var(--ink-3);
  font-size: 13px;
  cursor: pointer;
}

.search-trigger:hover {
  border-color: var(--border-strong);
  background: var(--surface-elevated);
  color: var(--ink);
}

.search-trigger svg {
  width: 15px;
  height: 15px;
}

.search-kbd {
  padding: 1px 5px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--bg);
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 10px;
  line-height: 1.3;
}

.icon-btn {
  position: relative;
  display: inline-flex;
  width: 34px;
  height: 34px;
  align-items: center;
  justify-content: center;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  color: var(--dai);
}

.icon-btn:hover {
  border-color: var(--line);
  background: var(--surface-elevated);
  color: var(--cinnabar);
}

.icon-btn svg {
  width: 18px;
  height: 18px;
}

.unread-dot {
  position: absolute;
  top: -3px;
  right: -4px;
  display: inline-grid;
  min-width: 16px;
  height: 16px;
  place-items: center;
  padding: 0 4px;
  border-radius: 999px;
  background: var(--cinnabar);
  color: #fff;
  font-size: 10px;
  line-height: 1;
}

.user-menu-wrap {
  position: relative;
}

.user-chip {
  display: inline-flex;
  height: 36px;
  align-items: center;
  gap: 8px;
  padding: 3px 10px 3px 4px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  color: var(--ink);
  font-size: 13px;
  cursor: pointer;
}

.user-chip:hover {
  border-color: var(--border-strong);
}

.chip-avatar {
  display: grid;
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  place-items: center;
  border-radius: 2px;
  object-fit: cover;
}

.chip-avatar--text {
  background: var(--dai);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 13px;
}

.chip-name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-dropdown {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 60;
  width: 210px;
  overflow: hidden;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  box-shadow: var(--shadow-lift);
}

.user-dropdown-head {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--line-soft);
  background: var(--paper-2);
}

.user-dropdown-head strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-dropdown-head span {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.user-dropdown-list {
  display: flex;
  flex-direction: column;
  padding: 6px;
}

.user-dropdown-sep {
  border-top: 1px solid var(--line-soft);
}

.user-dropdown-list a {
  padding: 8px 10px;
  border-radius: 2px;
  color: var(--ink-2);
  font-size: 13px;
}

.user-dropdown-list a:hover,
.user-dropdown-list a.router-link-active {
  background: var(--paper-2);
  color: var(--cinnabar);
}

.user-dropdown-foot {
  padding: 6px;
  border-top: 1px solid var(--line-soft);
}

.dropdown-logout {
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 2px;
  background: transparent;
  color: var(--cinnabar);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}

.dropdown-logout:hover {
  background: var(--cinnabar-tint);
}

.login-btn {
  height: 34px;
  padding: 0 16px;
  white-space: nowrap;
}

.menu-toggle {
  display: none;
  width: 36px;
  height: 34px;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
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
}

.dropdown-enter-active,
.dropdown-leave-active {
  transition: opacity var(--dur-fast) ease, transform var(--dur-fast) var(--ease-out);
}

.dropdown-enter-from,
.dropdown-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.drawer {
  position: fixed;
  inset: 0;
  z-index: var(--z-overlay);
  display: flex;
  justify-content: flex-end;
  background: rgba(18, 17, 13, 0.36);
  backdrop-filter: blur(2px);
}

.drawer-panel {
  display: flex;
  width: min(360px, 88vw);
  height: 100%;
  flex-direction: column;
  overflow-y: auto;
  padding: 20px 22px 32px;
  border-left: 1px solid var(--line);
  background: var(--paper);
  box-shadow: -18px 0 48px rgba(18, 17, 13, 0.16);
}

.drawer-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line);
}

.drawer-title {
  margin: 0;
  color: var(--cinnabar);
  font-size: var(--fs-xs);
  letter-spacing: 0.24em;
}

.drawer-close {
  width: 32px;
  height: 32px;
  border: 1px solid var(--line);
  background: transparent;
  color: var(--ink);
  font-size: 20px;
  line-height: 1;
  cursor: pointer;
}

.drawer-group {
  display: flex;
  flex-direction: column;
  padding: 16px 0 6px;
}

.drawer-group-title {
  margin: 0 0 6px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.drawer-group a {
  padding: 10px 4px;
  border-bottom: 1px solid var(--line-soft);
  color: var(--ink-2);
  font-family: var(--serif);
  font-size: 16px;
  transition: color var(--dur-fast) ease, padding-left var(--dur) var(--ease-out);
}

.drawer-group a:hover,
.drawer-group a.router-link-active {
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

@media (max-width: 1140px) {
  .brand-sub,
  .search-kbd {
    display: none;
  }
}

@media (max-width: 960px) {
  .nav,
  .search-label {
    display: none;
  }

  .menu-toggle {
    display: inline-flex;
  }
}

@media (max-width: 520px) {
  .chip-name,
  .user-chip .chevron {
    display: none;
  }

  .user-chip {
    padding: 3px;
  }
}
</style>
