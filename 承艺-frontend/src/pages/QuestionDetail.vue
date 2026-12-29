<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import {
  fetchQuestion, fetchAnswers, createAnswer, acceptAnswer,
  type Question, type Answer,
} from '@/api/question'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const question = ref<Question | null>(null)
const answers = ref<Answer[]>([])
const loading = ref(true)
const error = ref('')
const answerInput = ref('')
const submitting = ref(false)

const categoryText: Record<string, string> = {
  GENERAL: '综合', TECHNIQUE: '技法', MATERIAL: '材料', HISTORY: '历史', MASTER: '传承人',
}
const statusText: Record<string, string> = {
  OPEN: '待回答', RESOLVED: '已解决', CLOSED: '已关闭',
}

async function load() {
  const id = Number(route.params.id)
  loading.value = true
  error.value = ''
  try {
    question.value = await fetchQuestion(id)
    answers.value = await fetchAnswers(id)
  } catch {
    error.value = '加载失败'
  } finally {
    loading.value = false
  }
}

async function onAnswer() {
  if (!question.value) return
  const text = answerInput.value.trim()
  if (!text) { error.value = '回答内容不能为空'; return }
  if (!auth.isLoggedIn) { router.push({ name: 'login', query: { redirect: route.fullPath } }); return }
  submitting.value = true
  try {
    await createAnswer(question.value.id, text)
    answerInput.value = ''
    await load()
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '提交失败'
  } finally {
    submitting.value = false
  }
}

async function onAccept(answerId: number) {
  if (!confirm('确定采纳该回答吗？')) return
  try {
    await acceptAnswer(answerId)
    await load()
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '操作失败'
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

onMounted(load)
</script>

<template>
  <PageHero :title="question?.title || '问题详情'" />
  <section class="cy-container question-detail">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <div v-if="loading" class="empty">加载中…</div>
    <template v-else-if="question">
      <article class="q-card">
        <div class="q-head">
          <span :class="['q-status', question.status.toLowerCase()]">{{ statusText[question.status] }}</span>
          <h1>{{ question.title }}</h1>
        </div>
        <div class="q-meta">
          <span>{{ question.userNickname }}</span>
          <span>{{ categoryText[question.category] }}</span>
          <span>{{ formatDate(question.createdAt) }}</span>
          <span>{{ question.viewCount }} 浏览</span>
        </div>
        <div class="q-content">{{ question.content }}</div>
      </article>

      <h2 class="answers-title">{{ answers.length }} 个回答</h2>
      <div v-if="!answers.length" class="empty">还没有回答，快来抢沙发</div>
      <ul class="answer-list">
        <li v-for="a in answers" :key="a.id" :class="{ accepted: a.accepted }">
          <div class="answer-head">
            <span class="answerer">{{ a.userNickname }}</span>
            <span v-if="a.accepted" class="accepted-tag">✓ 已采纳</span>
            <span class="answer-time">{{ formatDate(a.createdAt) }}</span>
            <button
              v-if="question.userId === auth.user?.id && !a.accepted && question.status !== 'CLOSED'"
              class="cy-btn"
              @click="onAccept(a.id)"
            >采纳</button>
          </div>
          <div class="answer-content">{{ a.content }}</div>
        </li>
      </ul>

      <div v-if="question.status !== 'CLOSED'" class="answer-form">
        <h3>写下你的回答</h3>
        <textarea v-model="answerInput" rows="5" placeholder="分享你的见解…" />
        <button class="cy-btn-solid" :disabled="submitting || !answerInput.trim()" @click="onAnswer">
          {{ submitting ? '提交中' : '提交回答' }}
        </button>
      </div>
    </template>
  </section>
</template>

<style scoped>
.question-detail { padding: 32px 0 64px; max-width: 860px; }
.q-card {
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  padding: 24px;
  margin-bottom: 28px;
}
.q-head { display: flex; align-items: flex-start; gap: 12px; margin-bottom: 12px; }
.q-head h1 { margin: 0; font-size: 22px; flex: 1; }
.q-status {
  font-size: 12px; padding: 4px 10px; border-radius: 12px;
  background: var(--paper-2); color: var(--dai);
  white-space: nowrap; margin-top: 4px;
}
.q-status.resolved { background: rgba(76, 175, 80, 0.12); color: #2e7d32; }
.q-meta { display: flex; gap: 16px; font-size: 13px; color: var(--dai-soft); margin-bottom: 16px; flex-wrap: wrap; }
.q-content { font-size: 15px; line-height: 1.8; color: var(--ink-2); white-space: pre-wrap; }
.answers-title { font-size: 18px; margin: 0 0 16px; }
.answer-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 14px; }
.answer-list li {
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  padding: 18px 20px;
}
.answer-list li.accepted { border-color: #4caf50; background: rgba(76, 175, 80, 0.04); }
.answer-head { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; flex-wrap: wrap; }
.answerer { font-weight: 600; font-size: 14px; }
.accepted-tag { color: #2e7d32; font-size: 12px; }
.answer-time { font-size: 12px; color: var(--dai-soft); margin-left: auto; }
.answer-content { font-size: 14px; line-height: 1.7; white-space: pre-wrap; }
.answer-form { margin-top: 28px; padding: 20px; border: 1px solid var(--line); border-radius: 12px; background: var(--paper); }
.answer-form h3 { margin: 0 0 12px; font-size: 16px; }
.answer-form textarea {
  width: 100%; padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 14px;
  font-family: inherit;
  resize: vertical;
  margin-bottom: 12px;
}
.empty { padding: 32px; text-align: center; color: var(--dai-soft); }
</style>
