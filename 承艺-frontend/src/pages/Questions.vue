<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchQuestions, createQuestion, type Question } from '@/api/question'
import { useAuthStore } from '@/stores/auth'
import { useToast } from '@/composables/useToast'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()

const questions = ref<Question[]>([])
const loading = ref(true)
const error = ref('')
const category = ref('')
const keyword = ref('')
const showForm = ref(false)
const submitting = ref(false)
const form = ref({ title: '', content: '', category: 'GENERAL' })

const categoryText: Record<string, string> = {
  GENERAL: '综合',
  TECHNIQUE: '技法',
  MATERIAL: '材料',
  HISTORY: '历史',
  MASTER: '传承人',
}
const statusText: Record<string, string> = {
  OPEN: '待回答',
  RESOLVED: '已解决',
  CLOSED: '已关闭',
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    questions.value = await fetchQuestions(category.value || undefined, undefined, keyword.value || undefined)
  } catch {
    error.value = '问答列表加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function toggleForm() {
  if (!auth.isLoggedIn) {
    toast('登录后即可发布问题', 'info')
    void router.push({ name: 'login', query: { redirect: '/questions' } })
    return
  }
  showForm.value = !showForm.value
}

function selectCategory(next: string) {
  category.value = next
  void load()
}

async function onSubmit() {
  if (!form.value.title.trim() || !form.value.content.trim()) {
    toast('请填写问题标题和详细内容', 'error')
    return
  }
  submitting.value = true
  error.value = ''
  try {
    await createQuestion(form.value.title.trim(), form.value.content.trim(), form.value.category)
    form.value = { title: '', content: '', category: 'GENERAL' }
    showForm.value = false
    toast('问题发布成功', 'success')
    await load()
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '发布失败'
    error.value = msg
    toast(msg, 'error')
  } finally {
    submitting.value = false
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleDateString('zh-CN')
}

onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="问道 / Q&amp;A"
      title="问答社区"
      description="提出非遗学习中的技艺、材料与历史疑惑，与传承人和学友共同探讨。"
    />

    <section class="cy-container questions-page">
      <div class="toolbar">
        <div class="category-pills" role="tablist" aria-label="问题分类">
          <button type="button" :class="{ active: !category }" @click="selectCategory('')">全部</button>
          <button
            v-for="(label, key) in categoryText"
            :key="key"
            type="button"
            :class="{ active: category === key }"
            @click="selectCategory(key)"
          >
            {{ label }}
          </button>
        </div>

        <div class="toolbar-right">
          <div class="search-box">
            <input
              v-model="keyword"
              type="search"
              class="cy-field"
              placeholder="搜索问题关键词…"
              @keyup.enter="load"
            />
            <button type="button" class="cy-btn" @click="load">搜索</button>
          </div>
          <button type="button" class="cy-btn-cinnabar" @click="toggleForm">
            {{ showForm ? '收起表单' : '提出问题' }}
          </button>
        </div>
      </div>

      <Transition name="ask">
        <form v-if="showForm" class="cy-card ask-form" @submit.prevent="onSubmit">
          <div class="ask-head">
            <h3>发布新问题</h3>
            <span>清晰的标题与工艺背景更容易获得准确解答</span>
          </div>
          <div class="ask-row">
            <input
              v-model="form.title"
              type="text"
              class="cy-field"
              placeholder="问题标题（不超过 200 字）"
              maxlength="200"
            />
            <select v-model="form.category" class="cy-field ask-cat">
              <option v-for="(label, key) in categoryText" :key="key" :value="key">{{ label }}</option>
            </select>
          </div>
          <textarea
            v-model="form.content"
            class="cy-field"
            rows="5"
            placeholder="详细描述你在学习或创作中遇到的困难…"
          />
          <div class="ask-actions">
            <button type="button" class="cy-btn" @click="showForm = false">取消</button>
            <button type="submit" class="cy-btn-cinnabar" :disabled="submitting">
              {{ submitting ? '发布中…' : '发布问题' }}
            </button>
          </div>
        </form>
      </Transition>

      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="list" :count="5" />

      <CyEmptyState
        v-else-if="!questions.length"
        seal="问"
        title="暂无相关问题"
        description="换个关键词试试，或提出你的第一个问题。"
      >
        <button type="button" class="cy-btn" @click="toggleForm">提出问题</button>
      </CyEmptyState>

      <ul v-else class="question-list">
        <li v-for="q in questions" :key="q.id">
          <RouterLink :to="`/questions/${q.id}`" class="cy-card cy-card--hover q-link">
            <div class="q-main">
              <div class="q-title">
                <span :class="['q-status', q.status.toLowerCase()]">{{ statusText[q.status] || q.status }}</span>
                <strong>{{ q.title }}</strong>
              </div>
              <p class="q-content">{{ q.content }}</p>
              <div class="q-meta">
                <span>{{ q.userNickname }}</span>
                <span class="meta-dot">·</span>
                <span>{{ categoryText[q.category] || q.category }}</span>
                <span class="meta-dot">·</span>
                <span>{{ formatDate(q.createdAt) }}</span>
              </div>
            </div>
            <div class="q-stats">
              <div class="stat-box" :class="{ solved: q.status === 'RESOLVED' }">
                <strong>{{ q.answerCount }}</strong>
                <small>回答</small>
              </div>
              <div class="stat-box">
                <strong>{{ q.viewCount }}</strong>
                <small>浏览</small>
              </div>
            </div>
          </RouterLink>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.questions-page {
  padding: 40px 0 80px;
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 24px;
}

.category-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.category-pills button {
  padding: 6px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
  color: var(--ink-2);
  font-size: 13px;
  cursor: pointer;
}

.category-pills button.active {
  border-color: var(--ink-deep);
  background: var(--ink-deep);
  color: var(--cream);
}

.toolbar-right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.search-box {
  display: flex;
  gap: 8px;
}

.search-box .cy-field {
  width: 220px;
  height: 40px;
}

.ask-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px;
  margin-bottom: 24px;
  border-top: 3px solid var(--cinnabar);
}

.ask-head h3 {
  margin: 0 0 4px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
}

.ask-head span {
  color: var(--ink-3);
  font-size: 12px;
}

.ask-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px;
  gap: 12px;
}

.ask-form textarea {
  resize: vertical;
}

.ask-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.question-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.q-link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 20px 22px;
  color: inherit;
}

.q-main {
  flex: 1;
  min-width: 0;
}

.q-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.q-title strong {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  line-height: 1.4;
}

.q-link:hover .q-title strong {
  color: var(--cinnabar);
}

.q-status {
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--paper-2);
  color: var(--dai);
  font-size: 11px;
  white-space: nowrap;
}

.q-status.resolved {
  border-color: rgba(60, 110, 87, 0.35);
  background: var(--jade-tint);
  color: var(--jade);
}

.q-status.closed {
  color: var(--ink-3);
}

.q-content {
  display: -webkit-box;
  margin: 0 0 10px;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.q-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  color: var(--ink-3);
  font-size: 12px;
}

.meta-dot {
  opacity: 0.45;
}

.q-stats {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.stat-box {
  display: flex;
  width: 60px;
  flex-direction: column;
  align-items: center;
  padding: 8px 6px;
  border: 1px solid var(--line-soft);
  background: var(--bg);
}

.stat-box.solved {
  border-color: rgba(60, 110, 87, 0.35);
  background: var(--jade-tint);
  color: var(--jade);
}

.stat-box strong {
  font-family: var(--serif);
  font-size: 19px;
  line-height: 1.1;
}

.stat-box small {
  margin-top: 2px;
  color: var(--ink-3);
  font-size: 11px;
}

.stat-box.solved small {
  color: var(--jade);
}

.ask-enter-active,
.ask-leave-active {
  transition: opacity var(--dur) ease, transform var(--dur) var(--ease-out);
}

.ask-enter-from,
.ask-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

@media (max-width: 720px) {
  .ask-row {
    grid-template-columns: 1fr;
  }

  .q-link {
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
  }

  .search-box .cy-field {
    width: 160px;
  }
}
</style>
