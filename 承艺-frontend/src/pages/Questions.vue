<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import { fetchQuestions, createQuestion, type Question } from '@/api/question'

const questions = ref<Question[]>([])
const loading = ref(true)
const error = ref('')
const category = ref('')
const keyword = ref('')
const showForm = ref(false)
const submitting = ref(false)
const form = ref({ title: '', content: '', category: 'GENERAL' })

const categoryText: Record<string, string> = {
  GENERAL: '综合', TECHNIQUE: '技法', MATERIAL: '材料', HISTORY: '历史', MASTER: '传承人',
}
const statusText: Record<string, string> = {
  OPEN: '待回答', RESOLVED: '已解决', CLOSED: '已关闭',
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    questions.value = await fetchQuestions(category.value || undefined, undefined, keyword.value || undefined)
  } catch {
    error.value = '问题加载失败'
  } finally {
    loading.value = false
  }
}

async function onSubmit() {
  if (!form.value.title.trim() || !form.value.content.trim()) {
    error.value = '标题和内容不能为空'
    return
  }
  submitting.value = true
  try {
    await createQuestion(form.value.title.trim(), form.value.content.trim(), form.value.category)
    form.value = { title: '', content: '', category: 'GENERAL' }
    showForm.value = false
    await load()
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '发布失败'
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
  <PageHero title="问答社区" subtitle="提出非遗学习中的疑惑，与传承人和学友共同探讨" />
  <section class="cy-container questions-page">
    <div class="toolbar">
      <div class="filters">
        <select v-model="category" @change="load">
          <option value="">全部分类</option>
          <option v-for="(label, key) in categoryText" :key="key" :value="key">{{ label }}</option>
        </select>
        <input v-model="keyword" placeholder="搜索问题…" @keyup.enter="load" />
        <button class="cy-btn" @click="load">搜索</button>
      </div>
      <button class="cy-btn-solid" @click="showForm = !showForm">
        {{ showForm ? '取消' : '提出问题' }}
      </button>
    </div>

    <form v-if="showForm" class="ask-form" @submit.prevent="onSubmit">
      <input v-model="form.title" placeholder="问题标题（不超过 200 字）" maxlength="200" />
      <select v-model="form.category">
        <option v-for="(label, key) in categoryText" :key="key" :value="key">{{ label }}</option>
      </select>
      <textarea v-model="form.content" rows="6" placeholder="详细描述你的问题…" />
      <button class="cy-btn-solid" :disabled="submitting" type="submit">
        {{ submitting ? '发布中' : '发布问题' }}
      </button>
    </form>

    <p v-if="error" class="cy-error">{{ error }}</p>

    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="!questions.length" class="empty">暂无问题，来提出第一个吧</div>
    <ul v-else class="question-list">
      <li v-for="q in questions" :key="q.id">
        <RouterLink :to="`/questions/${q.id}`" class="q-link">
          <div class="q-main">
            <div class="q-title">
              <span :class="['q-status', q.status.toLowerCase()]">{{ statusText[q.status] }}</span>
              {{ q.title }}
            </div>
            <p class="q-content">{{ q.content.length > 120 ? q.content.slice(0, 120) + '…' : q.content }}</p>
            <div class="q-meta">
              <span>{{ q.userNickname }}</span>
              <span>{{ categoryText[q.category] }}</span>
              <span>{{ formatDate(q.createdAt) }}</span>
            </div>
          </div>
          <div class="q-stats">
            <span>{{ q.answerCount }} 回答</span>
            <span>{{ q.viewCount }} 浏览</span>
          </div>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.questions-page { padding: 32px 0 64px; }
.toolbar { display: flex; justify-content: space-between; gap: 16px; margin-bottom: 20px; flex-wrap: wrap; }
.filters { display: flex; gap: 10px; flex-wrap: wrap; }
.filters select, .filters input {
  padding: 8px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 14px;
  background: var(--paper);
}
.ask-form {
  display: flex; flex-direction: column; gap: 12px;
  padding: 20px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  margin-bottom: 20px;
}
.ask-form input, .ask-form select, .ask-form textarea {
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 14px;
  font-family: inherit;
}
.ask-form textarea { resize: vertical; }
.question-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 12px; }
.question-list li {
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  transition: border-color var(--dur) ease;
}
.question-list li:hover { border-color: var(--cinnabar); }
.q-link { display: flex; justify-content: space-between; gap: 16px; padding: 18px 20px; color: inherit; text-decoration: none; }
.q-main { flex: 1; min-width: 0; }
.q-title { font-size: 17px; font-weight: 600; margin-bottom: 8px; display: flex; align-items: center; gap: 8px; }
.q-status {
  font-size: 11px; padding: 2px 8px; border-radius: 10px;
  background: var(--paper-2); color: var(--dai);
}
.q-status.resolved { background: rgba(76, 175, 80, 0.12); color: #2e7d32; }
.q-status.closed { background: rgba(158, 158, 158, 0.15); color: #616161; }
.q-content { margin: 0 0 10px; color: var(--dai); font-size: 14px; line-height: 1.6; }
.q-meta { display: flex; gap: 16px; font-size: 12px; color: var(--dai-soft); }
.q-stats { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; font-size: 13px; color: var(--dai-soft); white-space: nowrap; }
.empty { padding: 48px; text-align: center; color: var(--dai-soft); }
</style>
