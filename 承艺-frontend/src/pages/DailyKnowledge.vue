<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchTodayKnowledge, fetchKnowledgeList, type DailyKnowledge } from '@/api/knowledge'
import { useToast } from '@/composables/useToast'

const { toast } = useToast()

const today = ref<DailyKnowledge | null>(null)
const list = ref<DailyKnowledge[]>([])
const loading = ref(true)
const error = ref('')
const activeCategory = ref('')
const activeItem = ref<DailyKnowledge | null>(null)

const categoryText: Record<string, string> = {
  CRAFT: '技艺',
  HISTORY: '历史',
  GENERAL: '综合',
}

const filteredList = computed(() => {
  if (!activeCategory.value) return list.value
  return list.value.filter((item) => item.category === activeCategory.value)
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [t, l] = await Promise.all([fetchTodayKnowledge(), fetchKnowledgeList(24)])
    today.value = t
    list.value = l
  } catch {
    error.value = '每日知识加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function copyShare(item: DailyKnowledge) {
  const text = `【承艺 · 每日非遗知识】${item.title}\n\n${item.content}\n—— ${item.publishDate}`
  try {
    await navigator.clipboard.writeText(text)
    toast('已复制知识卡片文案，可直接分享', 'success')
  } catch {
    toast('当前浏览器不支持自动复制', 'info')
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="日新 / KNOWLEDGE"
      title="每日非遗知识"
      description="每天阅读一则非遗文化小百科，日积月累见真章。点击往期卡片可展开阅读全文。"
    />

    <section class="cy-container knowledge-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="detail" />

      <template v-else>
        <article v-if="today" class="today-card cy-grain">
          <div class="today-top">
            <span class="today-tag">今日精选</span>
            <button type="button" class="copy-btn" @click="copyShare(today)">复制分享</button>
          </div>
          <h1>{{ today.title }}</h1>
          <p class="today-meta">
            {{ categoryText[today.category] || today.category }} · {{ today.publishDate }}
          </p>
          <div class="today-rule" aria-hidden="true" />
          <div class="today-content">{{ today.content }}</div>
        </article>
        <CyEmptyState v-else seal="知" title="暂无今日知识" variant="compact" />

        <div class="list-head">
          <h2>往期回顾</h2>
          <div class="filter-bar" role="tablist" aria-label="知识分类筛选">
            <button type="button" :class="{ active: !activeCategory }" @click="activeCategory = ''">全部</button>
            <button
              v-for="(label, key) in categoryText"
              :key="key"
              type="button"
              :class="{ active: activeCategory === key }"
              @click="activeCategory = key"
            >
              {{ label }}
            </button>
          </div>
        </div>

        <CyEmptyState
          v-if="!filteredList.length"
          seal="卷"
          title="该分类暂无往期知识"
          variant="compact"
        />

        <div v-else class="knowledge-grid">
          <button
            v-for="k in filteredList"
            :key="k.id"
            type="button"
            class="cy-card cy-card--hover knowledge-card"
            @click="activeItem = k"
          >
            <div class="card-head">
              <span class="card-cat">{{ categoryText[k.category] || k.category }}</span>
              <span class="card-date">{{ k.publishDate }}</span>
            </div>
            <h3>{{ k.title }}</h3>
            <p>{{ k.content }}</p>
            <span class="read-more">阅读全文 →</span>
          </button>
        </div>
      </template>
    </section>

    <Teleport to="body">
      <Transition name="reader">
        <div
          v-if="activeItem"
          class="reader-mask"
          role="dialog"
          aria-modal="true"
          :aria-label="activeItem.title"
          @click.self="activeItem = null"
        >
          <article class="reader-panel">
            <div class="reader-head">
              <span class="card-cat">{{ categoryText[activeItem.category] || activeItem.category }}</span>
              <span class="card-date">{{ activeItem.publishDate }}</span>
              <button type="button" class="reader-close" aria-label="关闭阅读" @click="activeItem = null">×</button>
            </div>
            <h2>{{ activeItem.title }}</h2>
            <div class="reader-rule" aria-hidden="true" />
            <div class="reader-body">{{ activeItem.content }}</div>
            <div class="reader-foot">
              <button type="button" class="cy-btn" @click="copyShare(activeItem)">复制分享</button>
              <button type="button" class="cy-btn-solid" @click="activeItem = null">关闭</button>
            </div>
          </article>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
.knowledge-page {
  max-width: 960px;
  padding: 40px 0 80px;
}

.today-card {
  position: relative;
  overflow: hidden;
  padding: clamp(28px, 4vw, 44px);
  margin-bottom: 44px;
  border: 1px solid rgba(183, 137, 69, 0.35);
  border-radius: var(--radius-xs);
  background: var(--ink-deep);
  color: var(--cream);
}

.today-card::before {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(80% 70% at 95% 0%, rgba(183, 137, 69, 0.2), transparent 62%),
    radial-gradient(50% 60% at 0% 100%, rgba(166, 75, 60, 0.14), transparent 70%);
  content: '';
  pointer-events: none;
}

.today-top,
.today-card h1,
.today-meta,
.today-rule,
.today-content {
  position: relative;
  z-index: 2;
}

.today-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 20px;
}

.today-tag {
  display: inline-block;
  padding: 4px 12px;
  background: var(--cinnabar);
  color: var(--cream);
  font-size: 11px;
  letter-spacing: 0.18em;
}

.copy-btn {
  padding: 5px 12px;
  border: 1px solid rgba(248, 243, 231, 0.28);
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--cream-dim);
  font-size: 12px;
  cursor: pointer;
}

.copy-btn:hover {
  border-color: var(--gold);
  color: var(--gold);
}

.today-card h1 {
  margin: 0 0 12px;
  font-family: var(--serif);
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 600;
  line-height: 1.3;
}

.today-meta {
  margin: 0;
  color: var(--gold);
  font-size: 12px;
  letter-spacing: 0.14em;
}

.today-rule {
  width: 48px;
  height: 1px;
  margin: 20px 0;
  background: rgba(183, 137, 69, 0.6);
}

.today-content {
  color: rgba(248, 243, 231, 0.9);
  font-size: 15px;
  line-height: 2;
  white-space: pre-wrap;
}

.list-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 20px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
}

.list-head h2 {
  margin: 0;
  padding-left: 12px;
  border-left: 3px solid var(--cinnabar);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.filter-bar {
  display: inline-flex;
  gap: 6px;
}

.filter-bar button {
  padding: 5px 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
  color: var(--ink-2);
  font-size: 12px;
  cursor: pointer;
}

.filter-bar button.active {
  border-color: var(--ink-deep);
  background: var(--ink-deep);
  color: var(--cream);
}

.knowledge-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(270px, 1fr));
  gap: 18px;
}

.knowledge-card {
  display: flex;
  flex-direction: column;
  padding: 20px;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.card-head {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.card-cat {
  padding: 2px 8px;
  background: var(--cinnabar-tint);
  color: var(--cinnabar);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.card-date {
  color: var(--ink-3);
  font-size: 12px;
}

.knowledge-card h3 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  line-height: 1.4;
}

.knowledge-card:hover h3 {
  color: var(--cinnabar);
}

.knowledge-card p {
  display: -webkit-box;
  margin: 0 0 16px;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.7;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.read-more {
  margin-top: auto;
  color: var(--dai);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.knowledge-card:hover .read-more {
  color: var(--cinnabar);
}

.reader-mask {
  position: fixed;
  inset: 0;
  z-index: var(--z-overlay);
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(18, 17, 13, 0.56);
  backdrop-filter: blur(3px);
}

.reader-panel {
  width: min(640px, 100%);
  max-height: 82vh;
  overflow-y: auto;
  padding: 28px 30px;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  box-shadow: var(--shadow-lift);
}

.reader-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.reader-close {
  margin-left: auto;
  width: 30px;
  height: 30px;
  border: 1px solid var(--line);
  background: transparent;
  color: var(--ink);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
}

.reader-panel h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 24px;
  font-weight: 600;
  line-height: 1.35;
}

.reader-rule {
  width: 40px;
  height: 1px;
  margin: 18px 0;
  background: var(--cinnabar);
}

.reader-body {
  color: var(--ink-2);
  font-size: 15px;
  line-height: 1.95;
  white-space: pre-wrap;
}

.reader-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 26px;
  padding-top: 16px;
  border-top: 1px solid var(--line-soft);
}

.reader-enter-active,
.reader-leave-active {
  transition: opacity var(--dur) ease;
}

.reader-enter-from,
.reader-leave-to {
  opacity: 0;
}
</style>
