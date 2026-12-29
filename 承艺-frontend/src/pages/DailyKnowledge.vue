<script setup lang="ts">
import { onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import { fetchTodayKnowledge, fetchKnowledgeList, type DailyKnowledge } from '@/api/knowledge'

const today = ref<DailyKnowledge | null>(null)
const list = ref<DailyKnowledge[]>([])
const loading = ref(true)
const error = ref('')

const categoryText: Record<string, string> = {
  CRAFT: '技艺', HISTORY: '历史', GENERAL: '综合',
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [t, l] = await Promise.all([fetchTodayKnowledge(), fetchKnowledgeList(12)])
    today.value = t
    list.value = l
  } catch {
    error.value = '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <PageHero title="每日非遗知识" subtitle="每天一点非遗小知识，日积月累见真章" />
  <section class="cy-container knowledge-page">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <div v-if="loading" class="empty">加载中…</div>
    <template v-else>
      <article v-if="today" class="today-card">
        <span class="today-tag">今日知识</span>
        <h1>{{ today.title }}</h1>
        <p class="today-meta">{{ categoryText[today.category] || today.category }} · {{ today.publishDate }}</p>
        <div class="today-content">{{ today.content }}</div>
      </article>
      <div v-else class="empty">暂无今日知识</div>

      <h2 class="list-title">往期回顾</h2>
      <div class="knowledge-grid">
        <article v-for="k in list" :key="k.id" class="knowledge-card">
          <div class="card-head">
            <span class="card-cat">{{ categoryText[k.category] || k.category }}</span>
            <span class="card-date">{{ k.publishDate }}</span>
          </div>
          <h3>{{ k.title }}</h3>
          <p>{{ k.content.length > 80 ? k.content.slice(0, 80) + '…' : k.content }}</p>
        </article>
      </div>
    </template>
  </section>
</template>

<style scoped>
.knowledge-page { padding: 32px 0 64px; max-width: 900px; }
.today-card {
  position: relative;
  padding: 32px;
  border-radius: 18px;
  background: linear-gradient(135deg, #2b2b2b, #1a1a1a);
  color: #f5f0e6;
  margin-bottom: 36px;
}
.today-tag {
  display: inline-block;
  font-size: 12px;
  padding: 4px 12px;
  border-radius: 12px;
  background: var(--cinnabar);
  color: #fff;
  margin-bottom: 14px;
}
.today-card h1 { margin: 0 0 10px; font-size: 24px; }
.today-meta { margin: 0 0 18px; font-size: 13px; opacity: 0.6; }
.today-content { font-size: 15px; line-height: 1.9; white-space: pre-wrap; opacity: 0.9; }
.list-title { font-size: 18px; margin: 0 0 16px; padding-bottom: 8px; border-bottom: 1px solid var(--line-soft); }
.knowledge-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 16px; }
.knowledge-card { border: 1px solid var(--line); border-radius: 12px; background: var(--paper); padding: 18px; }
.card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.card-cat { font-size: 11px; padding: 2px 8px; border-radius: 8px; background: rgba(196, 78, 58, 0.08); color: var(--cinnabar); }
.card-date { font-size: 12px; color: var(--dai-soft); }
.knowledge-card h3 { margin: 0 0 8px; font-size: 15px; }
.knowledge-card p { margin: 0; font-size: 13px; color: var(--dai); line-height: 1.6; }
.empty { padding: 48px; text-align: center; color: var(--dai-soft); }
</style>
