<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import {
  fetchQuestion,
  fetchAnswers,
  createAnswer,
  acceptAnswer,
  type Question,
  type Answer,
} from '@/api/question'
import { useAuthStore } from '@/stores/auth'
import { confirmDialog } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { toast } = useToast()

const question = ref<Question | null>(null)
const answers = ref<Answer[]>([])
const loading = ref(true)
const error = ref('')
const answerInput = ref('')
const submitting = ref(false)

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
  const id = Number(route.params.id)
  loading.value = true
  error.value = ''
  try {
    question.value = await fetchQuestion(id)
    answers.value = await fetchAnswers(id)
  } catch {
    error.value = '问题详情加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function onAnswer() {
  if (!question.value) return
  const text = answerInput.value.trim()
  if (!text) {
    toast('请输入回答内容', 'error')
    return
  }
  if (!auth.isLoggedIn) {
    toast('登录后即可提交回答', 'info')
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  submitting.value = true
  try {
    await createAnswer(question.value.id, text)
    answerInput.value = ''
    toast('回答已提交', 'success')
    await load()
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '提交失败'
    error.value = msg
    toast(msg, 'error')
  } finally {
    submitting.value = false
  }
}

async function onAccept(answerId: number) {
  const ok = await confirmDialog({
    title: '采纳回答',
    message: '确定采纳该回答为最佳答案吗？采纳后问题将标记为已解决。',
    confirmText: '确认采纳',
    danger: false,
  })
  if (!ok) return
  try {
    await acceptAnswer(answerId)
    toast('已采纳该回答', 'success')
    await load()
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '操作失败'
    error.value = msg
    toast(msg, 'error')
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}

onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="问道 / DETAIL"
      :title="question?.title || '问题详情'"
      :description="question ? `${categoryText[question.category] || question.category} · ${question.userNickname} 提问于 ${formatDate(question.createdAt)}` : ''"
    >
      <RouterLink to="/questions" class="back-link">← 返回问答社区</RouterLink>
    </PageHero>

    <section class="cy-container question-detail">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="detail" />

      <template v-else-if="question">
        <article class="cy-card q-card">
          <div class="q-head">
            <span :class="['q-status', question.status.toLowerCase()]">
              {{ statusText[question.status] || question.status }}
            </span>
            <span class="q-meta-item">{{ categoryText[question.category] || question.category }}</span>
            <span class="q-meta-item">{{ question.viewCount }} 次浏览</span>
          </div>
          <div class="q-content">{{ question.content }}</div>
        </article>

        <div class="answers-head">
          <h2>{{ answers.length }} 个回答</h2>
        </div>

        <CyEmptyState
          v-if="!answers.length"
          seal="答"
          title="还没有回答"
          description="如果你了解这道技艺问题，欢迎写下你的经验与见解。"
          variant="compact"
        />

        <ul v-else class="answer-list">
          <li v-for="a in answers" :key="a.id" :class="['cy-card answer-item', { accepted: a.accepted }]">
            <div class="answer-head">
              <span class="answer-avatar">{{ a.userNickname?.charAt(0) || '友' }}</span>
              <span class="answerer">{{ a.userNickname }}</span>
              <span v-if="a.accepted" class="accepted-tag">最佳回答 · 已采纳</span>
              <span class="answer-time">{{ formatDate(a.createdAt) }}</span>
              <button
                v-if="question.userId === auth.user?.id && !a.accepted && question.status !== 'CLOSED'"
                type="button"
                class="cy-btn accept-btn"
                @click="onAccept(a.id)"
              >
                采纳
              </button>
            </div>
            <div class="answer-content">{{ a.content }}</div>
          </li>
        </ul>

        <div v-if="question.status !== 'CLOSED'" class="cy-card answer-form">
          <h3>写下你的回答</h3>
          <textarea
            v-model="answerInput"
            class="cy-field"
            rows="5"
            placeholder="分享你的实践经验、参考档案或学习建议…"
          />
          <div class="form-foot">
            <button
              type="button"
              class="cy-btn-cinnabar"
              :disabled="submitting || !answerInput.trim()"
              @click="onAnswer"
            >
              {{ submitting ? '提交中…' : '提交回答' }}
            </button>
          </div>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.back-link {
  display: inline-block;
  margin-top: 20px;
  color: var(--gold);
  font-size: 13px;
  letter-spacing: 0.08em;
}

.back-link:hover {
  text-decoration: underline;
}

.question-detail {
  max-width: 860px;
  padding: 40px 0 80px;
}

.q-card {
  padding: 26px 28px;
  margin-bottom: 32px;
  border-top: 3px solid var(--dai);
}

.q-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line-soft);
}

.q-status {
  padding: 3px 10px;
  border: 1px solid var(--line);
  background: var(--paper-2);
  color: var(--dai);
  font-size: 11px;
  letter-spacing: 0.06em;
}

.q-status.resolved {
  border-color: rgba(60, 110, 87, 0.35);
  background: var(--jade-tint);
  color: var(--jade);
}

.q-meta-item {
  color: var(--ink-3);
  font-size: 12px;
}

.q-content {
  color: var(--ink-2);
  font-size: 15px;
  line-height: 1.9;
  white-space: pre-wrap;
}

.answers-head {
  margin-bottom: 16px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
}

.answers-head h2 {
  margin: 0;
  padding-left: 12px;
  border-left: 3px solid var(--cinnabar);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.answer-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.answer-item {
  padding: 20px 22px;
}

.answer-item.accepted {
  border-color: var(--jade);
  border-left: 3px solid var(--jade);
  background: linear-gradient(90deg, var(--jade-tint), var(--paper) 28%);
}

.answer-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.answer-avatar {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  background: var(--dai);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 13px;
}

.answerer {
  font-weight: 600;
  font-size: 14px;
}

.accepted-tag {
  padding: 2px 8px;
  background: var(--jade);
  color: var(--cream);
  font-size: 11px;
  letter-spacing: 0.06em;
}

.answer-time {
  margin-left: auto;
  color: var(--ink-3);
  font-size: 12px;
}

.accept-btn {
  height: 30px;
  padding: 0 12px;
  font-size: 12px;
}

.answer-content {
  color: var(--ink-2);
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.answer-form {
  margin-top: 32px;
  padding: 24px;
}

.answer-form h3 {
  margin: 0 0 12px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.answer-form textarea {
  resize: vertical;
}

.form-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
