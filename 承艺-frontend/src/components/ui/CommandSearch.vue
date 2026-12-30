<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>()

const router = useRouter()
const auth = useAuthStore()
const query = ref('')
const activeIndex = ref(0)
const inputRef = ref<HTMLInputElement | null>(null)

interface QuickItem {
  group: string
  seal: string
  title: string
  desc: string
  to: string
  keywords: string
}

const baseItems: QuickItem[] = [
  { group: '非遗典藏', seal: '档', title: '非遗档案', desc: '查阅工序、工具与历史脉络', to: '/archives', keywords: 'archive 档案 技艺 工序' },
  { group: '非遗典藏', seal: '图', title: '非遗地图', desc: '按地区探索非遗技艺分布', to: '/heritage-map', keywords: 'map 地图 地区 分布' },
  { group: '非遗典藏', seal: '策', title: '专题策展', desc: '策划与浏览主题作品展陈', to: '/curations', keywords: 'curation 策展 专题' },
  { group: '非遗典藏', seal: '知', title: '每日知识', desc: '每日一则非遗文化小百科', to: '/daily-knowledge', keywords: 'knowledge 知识 百科' },
  { group: 'AI 工坊与展厅', seal: '坊', title: 'AI 工坊', desc: '识艺、拆招、四维点评与生纹', to: '/studio', keywords: 'ai studio 工坊 点评 识艺 拆招 生纹' },
  { group: 'AI 工坊与展厅', seal: '展', title: '数字展厅', desc: '浏览传承人原作与学员练习', to: '/gallery', keywords: 'gallery 展厅 作品' },
  { group: '研习课堂', seal: '课', title: '精品课程', desc: '系统化学习与章节打卡', to: '/courses', keywords: 'course 课程 视频 学习' },
  { group: '研习课堂', seal: '路', title: '学习路径', desc: '从入门到进阶的推荐路径', to: '/learning-path', keywords: 'path 路径 规划' },
  { group: '研习课堂', seal: '答', title: '答题闯关', desc: '趣味问答巩固非遗知识赚积分', to: '/heritage-quiz', keywords: 'quiz 答题 闯关 测试' },
  { group: '研习课堂', seal: '历', title: '文化日历', desc: '节庆、仪式、展览与工坊活动', to: '/heritage-calendar', keywords: 'calendar 日历 活动 节庆' },
  { group: '艺林社区', seal: '社', title: '社区动态', desc: '交流创作心得与非遗见闻', to: '/posts', keywords: 'post 社区 动态 话题' },
  { group: '艺林社区', seal: '问', title: '问答社区', desc: '向传承人与学友请教技艺难题', to: '/questions', keywords: 'question 问答 提问' },
  { group: '艺林社区', seal: '榜', title: '排行榜', desc: '积分榜、作品榜与粉丝榜', to: '/leaderboard', keywords: 'leaderboard 排行 榜单' },
  { group: '个人服务', seal: '签', title: '每日签到', desc: '连续签到解锁递增积分奖励', to: '/checkin', keywords: 'checkin 签到 打卡' },
  { group: '个人服务', seal: '搜', title: '全站检索', desc: '检索档案、作品、课程与用户', to: '/search', keywords: 'search 搜索 查找' },
]

const allItems = computed<QuickItem[]>(() => {
  const list = [...baseItems]
  if (auth.isLoggedIn) {
    list.push(
      { group: '个人服务', seal: '我', title: '个人中心', desc: '资料、作品、收藏夹与设置', to: '/me', keywords: 'me 个人 资料 收藏' },
      { group: '个人服务', seal: '勋', title: '积分与勋章', desc: '等级进度、勋章墙与收支记录', to: '/points', keywords: 'points 积分 勋章 等级' },
      { group: '个人服务', seal: '信', title: '私信会话', desc: '与传承人、学友直接交流', to: '/messages', keywords: 'message 私信 聊天' },
      { group: '个人服务', seal: '约', title: '我的预约', desc: '查看与管理传承体验预约', to: '/bookings', keywords: 'booking 预约 体验' },
    )
    if (auth.user?.role === 'MASTER' || auth.isAdmin) {
      list.push({ group: '管理入口', seal: '台', title: '传承人工作台', desc: '档案、课程、点评与时段管理', to: '/master/workbench', keywords: 'master workbench 工作台' })
    }
    if (auth.isAdmin) {
      list.push({ group: '管理入口', seal: '管', title: '运营管理后台', desc: '内容审核、用户与系统配置', to: '/admin', keywords: 'admin 后台 管理 审核' })
    }
  }
  return list
})

const filtered = computed(() => {
  const q = query.value.trim().toLowerCase()
  if (!q) return allItems.value
  return allItems.value.filter((item) =>
    `${item.title} ${item.desc} ${item.group} ${item.keywords}`.toLowerCase().includes(q),
  )
})

const flatOptions = computed(() => {
  const q = query.value.trim()
  const items: Array<QuickItem & { isSearch?: boolean }> = [...filtered.value]
  if (q) {
    items.unshift({
      group: '全站检索',
      seal: '搜',
      title: `搜索 “${q}”`,
      desc: '前往检索页查找匹配的档案、作品、课程与社区动态',
      to: `/search?q=${encodeURIComponent(q)}`,
      keywords: q,
      isSearch: true,
    })
  }
  return items
})

const grouped = computed(() => {
  const map = new Map<string, Array<{ item: QuickItem & { isSearch?: boolean }; index: number }>>()
  flatOptions.value.forEach((item, index) => {
    const arr = map.get(item.group) ?? []
    arr.push({ item, index })
    map.set(item.group, arr)
  })
  return Array.from(map.entries())
})

function close() {
  emit('update:modelValue', false)
}

function go(to: string) {
  close()
  void router.push(to)
}

function onKeydown(event: KeyboardEvent) {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    emit('update:modelValue', !props.modelValue)
    return
  }
  if (!props.modelValue) return
  if (event.key === 'Escape') {
    event.preventDefault()
    close()
  } else if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (flatOptions.value.length) {
      activeIndex.value = (activeIndex.value + 1) % flatOptions.value.length
    }
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    if (flatOptions.value.length) {
      activeIndex.value = (activeIndex.value - 1 + flatOptions.value.length) % flatOptions.value.length
    }
  } else if (event.key === 'Enter') {
    const target = flatOptions.value[activeIndex.value]
    if (target) {
      event.preventDefault()
      go(target.to)
    }
  }
}

watch(query, () => { activeIndex.value = 0 })

watch(
  () => props.modelValue,
  async (open) => {
    if (open) {
      query.value = ''
      activeIndex.value = 0
      document.body.style.overflow = 'hidden'
      await nextTick()
      inputRef.value?.focus()
    } else {
      document.body.style.overflow = ''
    }
  },
)

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  document.body.style.overflow = ''
})
</script>

<template>
  <Teleport to="body">
    <Transition name="cmd">
      <div v-if="modelValue" class="cmd-mask" role="dialog" aria-modal="true" aria-label="快捷导航与全站搜索" @click.self="close">
        <div class="cmd-panel">
          <div class="cmd-input-wrap">
            <svg class="cmd-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <circle cx="9" cy="9" r="5.8" stroke="currentColor" stroke-width="1.5" />
              <path d="M13.5 13.5L17 17" stroke="currentColor" stroke-width="1.5" stroke-linecap="square" />
            </svg>
            <input
              ref="inputRef"
              v-model="query"
              type="text"
              placeholder="搜索档案、作品、课程，或跳转任意功能…"
              autocomplete="off"
            />
            <kbd class="cmd-kbd">Esc</kbd>
          </div>

          <div class="cmd-body">
            <div v-for="[group, entries] in grouped" :key="group" class="cmd-group">
              <p class="cmd-group-title">{{ group }}</p>
              <button
                v-for="{ item, index } in entries"
                :key="item.to + item.title"
                type="button"
                class="cmd-item"
                :class="{ active: activeIndex === index, 'cmd-item--search': item.isSearch }"
                @mouseenter="activeIndex = index"
                @click="go(item.to)"
              >
                <span class="cmd-seal">{{ item.seal }}</span>
                <span class="cmd-text">
                  <strong>{{ item.title }}</strong>
                  <small>{{ item.desc }}</small>
                </span>
                <span class="cmd-enter" aria-hidden="true">↵</span>
              </button>
            </div>
          </div>

          <div class="cmd-foot">
            <span><kbd>↑</kbd><kbd>↓</kbd> 选择</span>
            <span><kbd>Enter</kbd> 前往</span>
            <span><kbd>Esc</kbd> 关闭</span>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.cmd-mask {
  position: fixed;
  inset: 0;
  z-index: calc(var(--z-toast) + 5);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: min(12vh, 88px) 16px 24px;
  background: rgba(18, 17, 13, 0.56);
  backdrop-filter: blur(4px);
}

.cmd-panel {
  display: flex;
  width: min(600px, 100%);
  max-height: min(74vh, 560px);
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  box-shadow: 0 28px 64px rgba(18, 17, 13, 0.28);
}

.cmd-input-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);
  background: var(--paper);
}

.cmd-icon {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  color: var(--dai-soft);
}

.cmd-input-wrap input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  color: var(--ink);
  font-size: 15px;
  outline: none;
}

.cmd-input-wrap input::placeholder {
  color: var(--dai-soft);
}

.cmd-kbd,
.cmd-foot kbd {
  display: inline-grid;
  min-width: 22px;
  height: 22px;
  place-items: center;
  padding: 0 6px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--bg);
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 11px;
  line-height: 1;
}

.cmd-body {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}

.cmd-group + .cmd-group {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--line-soft);
}

.cmd-group-title {
  margin: 0 0 6px;
  padding: 0 10px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.cmd-item {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}

.cmd-item.active {
  border-color: var(--line);
  background: var(--paper-2);
}

.cmd-item--search .cmd-seal {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

.cmd-seal {
  display: grid;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  place-items: center;
  border: 1px solid var(--line);
  background: var(--bg);
  color: var(--dai);
  font-family: var(--serif);
  font-size: 14px;
}

.cmd-item.active .cmd-seal {
  border-color: var(--cinnabar);
  color: var(--cinnabar);
}

.cmd-item--search.active .cmd-seal {
  color: var(--cream);
}

.cmd-text {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.cmd-text strong {
  font-size: 14px;
  font-weight: 500;
}

.cmd-text small {
  overflow: hidden;
  color: var(--ink-3);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cmd-enter {
  color: var(--cinnabar);
  font-size: 13px;
  opacity: 0;
  transition: opacity var(--dur-fast) ease;
}

.cmd-item.active .cmd-enter {
  opacity: 1;
}

.cmd-foot {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 10px 18px;
  border-top: 1px solid var(--line);
  background: var(--paper);
  color: var(--ink-3);
  font-size: 11px;
}

.cmd-foot span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.cmd-enter-active,
.cmd-leave-active {
  transition: opacity var(--dur) ease;
}

.cmd-enter-active .cmd-panel,
.cmd-leave-active .cmd-panel {
  transition: transform var(--dur) var(--ease-out), opacity var(--dur) ease;
}

.cmd-enter-from,
.cmd-leave-to {
  opacity: 0;
}

.cmd-enter-from .cmd-panel,
.cmd-leave-to .cmd-panel {
  opacity: 0;
  transform: translateY(-10px) scale(0.98);
}
</style>
