<script setup lang="ts">
import axios from 'axios'
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import { useAuthStore } from '@/stores/auth'
import {
  fetchWrongQuestions,
  retryWrongQuestion,
  type QuizQuestionType,
  type WrongQuestion,
  type WrongQuestionRetryResult,
} from '@/api/quiz'

interface ApiErrorBody {
  message?: string
}

const auth = useAuthStore()
const route = useRoute()
const records = ref<WrongQuestion[]>([])
const selectedCourseId = ref(0)
const selectedOptions = ref<Record<number, string[]>>({})
const retryFeedback = ref<Record<number, WrongQuestionRetryResult>>({})
const retryErrors = ref<Record<number, string>>({})
const recentlyMastered = ref<number[]>([])
const loading = ref(false)
const retryingId = ref<number | null>(null)
const loadError = ref('')
let loadVersion = 0

const questionTypeNames: Record<QuizQuestionType, string> = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  TRUE_FALSE: '判断题',
}

const courseOptions = computed(() => Array.from(
  new Set(records.value.map((item) => item.courseId)),
).sort((a, b) => a - b))

const activeCount = computed(() => records.value.filter((item) => item.status === 'ACTIVE').length)

const visibleQuestions = computed(() => records.value.filter((item) => {
  const shouldShow = item.status === 'ACTIVE' || recentlyMastered.value.includes(item.id)
  return shouldShow && (selectedCourseId.value === 0 || item.courseId === selectedCourseId.value)
}))

function errorText(error: unknown, fallback: string) {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const message = error.response?.data?.message
    if (message) return message
    if (error.response?.status === 403) return '没有权限访问错题本'
    if (error.response?.status === 401) return '登录状态已失效，请重新登录'
  }
  return fallback
}

async function load() {
  if (!auth.isLoggedIn) return
  const version = ++loadVersion
  loading.value = true
  loadError.value = ''
  try {
    const result = await fetchWrongQuestions()
    if (version !== loadVersion) return
    records.value = result
    selectedOptions.value = {}
    retryFeedback.value = {}
    retryErrors.value = {}
    recentlyMastered.value = []
    if (selectedCourseId.value && !result.some((item) => item.courseId === selectedCourseId.value)) {
      selectedCourseId.value = 0
    }
  } catch (error) {
    if (version !== loadVersion) return
    loadError.value = errorText(error, '错题本加载失败，请稍后重试')
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function isSelected(questionId: number, option: string) {
  return selectedOptions.value[questionId]?.includes(option) ?? false
}

function selectSingle(questionId: number, option: string) {
  if (retryingId.value !== null) return
  selectedOptions.value = { ...selectedOptions.value, [questionId]: [option] }
  clearRetryError(questionId)
}

function toggleMultiple(questionId: number, option: string) {
  if (retryingId.value !== null) return
  const current = selectedOptions.value[questionId] ?? []
  const next = current.includes(option)
    ? current.filter((item) => item !== option)
    : [...current, option]
  selectedOptions.value = { ...selectedOptions.value, [questionId]: next }
  clearRetryError(questionId)
}

function clearRetryError(wrongId: number) {
  if (!retryErrors.value[wrongId]) return
  const next = { ...retryErrors.value }
  delete next[wrongId]
  retryErrors.value = next
}

async function retry(item: WrongQuestion) {
  if (retryingId.value !== null || item.status === 'MASTERED') return
  const selected = selectedOptions.value[item.id] ?? []
  if (!selected.length) {
    retryErrors.value = { ...retryErrors.value, [item.id]: '请先选择答案，再提交重试' }
    return
  }

  retryingId.value = item.id
  clearRetryError(item.id)
  try {
    const result = await retryWrongQuestion(item.id, { selectedOptions: [...selected] })
    retryFeedback.value = { ...retryFeedback.value, [item.id]: result }
    records.value = records.value.map((record) => record.id === item.id ? {
      ...record,
      status: result.status,
      wrongCount: result.wrongCount,
      retryCount: result.retryCount,
      correctOptions: result.correctOptions,
      explanation: result.explanation,
      masteredAt: result.masteredAt,
    } : record)
    if (result.correct) {
      if (!recentlyMastered.value.includes(item.id)) {
        recentlyMastered.value = [...recentlyMastered.value, item.id]
      }
    } else {
      selectedOptions.value = { ...selectedOptions.value, [item.id]: [] }
    }
  } catch (error) {
    retryErrors.value = {
      ...retryErrors.value,
      [item.id]: errorText(error, '错题重试失败，请稍后重试'),
    }
  } finally {
    retryingId.value = null
  }
}

function formatOptions(options: string[]) {
  return options.join('；')
}

watch(() => auth.isLoggedIn, (loggedIn) => {
  if (loggedIn) {
    void load()
  } else {
    loadVersion += 1
    records.value = []
    loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <div class="wrong-questions-page">
    <PageHero
      eyebrow="复习 / WRONG QUESTIONS"
      title="我的错题本"
      description="集中复习课程测验中的待巩固题目。重试结果、掌握状态与次数均由服务端真实判分和记录。"
    >
      <p v-if="auth.isLoggedIn" class="hero-stat">当前待巩固 <strong>{{ activeCount }}</strong> 题</p>
    </PageHero>

    <main class="cy-container page-body">
      <section v-if="!auth.isLoggedIn" class="login-state" aria-labelledby="wrong-login-title">
        <p class="eyebrow">登录后复习</p>
        <h2 id="wrong-login-title">登录后查看你的专属错题本</h2>
        <p>错题来自你已提交的课程测验，不会在本地生成或判断成绩。</p>
        <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }">前往登录</RouterLink>
      </section>

      <template v-else>
        <div class="toolbar">
          <label>
            <span>按课程筛选</span>
            <select v-model.number="selectedCourseId" :disabled="loading || retryingId !== null">
              <option :value="0">全部课程</option>
              <option v-for="courseId in courseOptions" :key="courseId" :value="courseId">
                课程 #{{ courseId }}
              </option>
            </select>
          </label>
          <button type="button" :disabled="loading || retryingId !== null" @click="load">
            {{ loading ? '正在刷新…' : '刷新错题' }}
          </button>
        </div>

        <div v-if="loading && !records.length" class="loading-state" aria-busy="true">
          <div class="cy-skeleton loading-block" />
          <p>正在读取你的错题记录…</p>
        </div>

        <div v-else-if="loadError && !records.length" class="load-error" role="alert">
          <h2>错题本暂时无法加载</h2>
          <p>{{ loadError }}</p>
          <button type="button" :disabled="loading" @click="load">重新加载</button>
        </div>

        <template v-else>
          <p v-if="loadError" class="inline-error" role="alert">
            {{ loadError }}，当前展示上一次成功加载的数据。
          </p>
          <p v-if="loading" class="refreshing" role="status">正在更新错题记录…</p>

          <div v-if="!visibleQuestions.length" class="empty-state">
            <p class="eyebrow">复习清单</p>
            <h2>{{ selectedCourseId ? '该课程暂无待巩固错题' : '暂无待巩固错题' }}</h2>
            <p>新的测验错题会出现在这里；已掌握的题目默认不再列入复习清单。</p>
            <RouterLink to="/courses">继续学习课程</RouterLink>
          </div>

          <section v-else class="question-list" aria-label="待巩固错题列表">
            <article
              v-for="item in visibleQuestions"
              :key="item.id"
              class="wrong-card"
              :class="{ mastered: item.status === 'MASTERED' }"
            >
              <header class="card-head">
                <div>
                  <RouterLink :to="`/courses/${item.courseId}`">课程 #{{ item.courseId }}</RouterLink>
                  <span>{{ questionTypeNames[item.questionType] }}</span>
                </div>
                <span class="status" :class="item.status === 'MASTERED' ? 'is-mastered' : ''">
                  {{ item.status === 'MASTERED' ? '已掌握' : '待巩固' }}
                </span>
              </header>

              <dl class="attempt-stats">
                <div><dt>累计答错</dt><dd>{{ item.wrongCount }} 次</dd></div>
                <div><dt>已重试</dt><dd>{{ item.retryCount }} 次</dd></div>
              </dl>

              <h2 class="stem">{{ item.stem }}</h2>
              <p class="type-tip">{{ item.questionType === 'MULTIPLE' ? '多选题，请选择所有正确选项' : '请选择一个选项' }}</p>

              <fieldset :disabled="retryingId !== null || item.status === 'MASTERED'">
                <legend class="sr-only">{{ item.stem }}</legend>
                <div class="option-list">
                  <label
                    v-for="(option, optionIndex) in item.options"
                    :key="`${item.id}-${optionIndex}`"
                    class="option-item"
                    :class="{ selected: isSelected(item.id, option) }"
                  >
                    <input
                      v-if="item.questionType === 'MULTIPLE'"
                      type="checkbox"
                      :name="`wrong-${item.id}`"
                      :value="option"
                      :checked="isSelected(item.id, option)"
                      @change="toggleMultiple(item.id, option)"
                    />
                    <input
                      v-else
                      type="radio"
                      :name="`wrong-${item.id}`"
                      :value="option"
                      :checked="isSelected(item.id, option)"
                      @change="selectSingle(item.id, option)"
                    />
                    <span class="option-index">{{ String.fromCharCode(65 + optionIndex) }}</span>
                    <span>{{ option }}</span>
                  </label>
                </div>
              </fieldset>

              <div
                v-if="retryFeedback[item.id]"
                class="retry-feedback"
                :class="retryFeedback[item.id].correct ? 'correct' : 'incorrect'"
                role="status"
              >
                <strong>{{ retryFeedback[item.id].correct ? '回答正确，本题已掌握' : '回答错误，本题仍需巩固' }}</strong>
                <p><span>正确答案</span>{{ formatOptions(retryFeedback[item.id].correctOptions) }}</p>
                <p><span>题目解析</span>{{ retryFeedback[item.id].explanation || '本题暂未提供解析。' }}</p>
              </div>

              <p v-if="retryErrors[item.id]" class="retry-error" role="alert">{{ retryErrors[item.id] }}</p>

              <footer class="card-footer">
                <p v-if="item.status === 'MASTERED'">本次重试已由服务端判定正确，刷新后本题将移出待巩固清单。</p>
                <p v-else>提交后由服务端判分，页面不会预先在本地判断答案。</p>
                <button
                  type="button"
                  :disabled="retryingId !== null || item.status === 'MASTERED'"
                  @click="retry(item)"
                >
                  {{ item.status === 'MASTERED' ? '已掌握' : retryingId === item.id ? '正在提交…' : retryingId !== null ? '请稍候…' : retryFeedback[item.id] ? '再次重试' : '提交重试' }}
                </button>
              </footer>
            </article>
          </section>
        </template>
      </template>
    </main>
  </div>
</template>

<style scoped>
.hero-stat {
  margin: 20px 0 0;
  color: var(--gold);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.hero-stat strong {
  margin-inline: 4px;
  font-family: var(--serif);
  font-size: 24px;
  font-weight: 600;
}

.page-body {
  padding-block: clamp(40px, 5vw, 64px) clamp(64px, 8vw, 96px);
}

.toolbar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 28px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--hair);
}

.toolbar label {
  display: flex;
  min-width: min(100%, 260px);
  flex-direction: column;
  gap: 7px;
  color: var(--ink-3);
  font-size: 10px;
  letter-spacing: 0.08em;
}

.toolbar select {
  min-height: 38px;
  padding: 0 32px 0 10px;
  border: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 12px;
}

.toolbar > button,
.load-error button {
  min-height: 38px;
  padding: 0 16px;
  border: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 11px;
  cursor: pointer;
}

.toolbar > button:hover:not(:disabled),
.load-error button:hover:not(:disabled) {
  border-color: var(--ink);
}

button:disabled,
select:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.loading-state {
  min-height: 280px;
  text-align: center;
}

.loading-block {
  height: 140px;
}

.loading-state p,
.refreshing {
  color: var(--ink-3);
  font-size: 12px;
}

.load-error,
.login-state,
.empty-state {
  display: grid;
  min-height: 320px;
  place-content: center;
  justify-items: start;
}

.load-error h2,
.login-state h2,
.empty-state h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 600;
}

.load-error p,
.login-state > p:not(.eyebrow),
.empty-state > p:not(.eyebrow) {
  max-width: 58ch;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.9;
}

.load-error p {
  color: var(--cinnabar);
}

.login-state a,
.empty-state a {
  display: inline-flex;
  min-height: 40px;
  align-items: center;
  margin-top: 12px;
  padding: 0 20px;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.eyebrow {
  margin: 0 0 8px;
  color: var(--gold-deep);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.22em;
}

.inline-error,
.retry-error {
  padding-left: 12px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12px;
  line-height: 1.8;
}

.question-list {
  display: grid;
  gap: 24px;
}

.wrong-card {
  min-width: 0;
  padding: clamp(20px, 3vw, 30px);
  border: 1px solid var(--hair);
  background: rgba(252, 250, 245, 0.46);
}

.wrong-card.mastered {
  border-left: 3px solid #52745c;
}

.card-head,
.card-head > div,
.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}

.card-head > div {
  justify-content: flex-start;
}

.card-head a {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.06em;
}

.card-head > div > span {
  color: var(--ink-3);
  font-size: 10px;
}

.status {
  padding: 2px 8px;
  border: 1px solid currentColor;
  color: var(--cinnabar);
  font-size: 10px;
  letter-spacing: 0.08em;
}

.status.is-mastered {
  color: #52745c;
}

.attempt-stats {
  display: flex;
  gap: 24px;
  margin: 20px 0 0;
  padding: 13px 0;
  border-block: 1px solid var(--hair);
}

.attempt-stats > div {
  display: flex;
  align-items: baseline;
  gap: 7px;
}

.attempt-stats dt {
  color: var(--ink-3);
  font-size: 10px;
}

.attempt-stats dd {
  margin: 0;
  font-family: var(--serif);
  font-size: 16px;
}

.stem {
  margin: 22px 0 5px;
  font-size: 16px;
  font-weight: 500;
  line-height: 1.85;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.type-tip {
  margin: 0 0 15px;
  color: var(--ink-3);
  font-size: 10px;
}

fieldset {
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}

.option-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
}

.option-item {
  display: grid;
  grid-template-columns: 18px 24px minmax(0, 1fr);
  gap: 8px;
  align-items: center;
  min-height: 46px;
  padding: 9px 12px;
  border: 1px solid var(--hair);
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.6;
  cursor: pointer;
}

.option-item:hover {
  border-color: var(--gold-deep);
}

.option-item.selected {
  border-color: var(--gold);
  background: rgba(176, 137, 80, 0.07);
}

.option-item input {
  width: 15px;
  height: 15px;
  margin: 0;
  accent-color: var(--gold-deep);
}

.option-index {
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 12px;
}

fieldset:disabled .option-item {
  cursor: not-allowed;
  opacity: 0.65;
}

.retry-feedback {
  margin-top: 18px;
  padding: 15px 16px;
  border-left: 2px solid #52745c;
  background: rgba(82, 116, 92, 0.05);
}

.retry-feedback.incorrect {
  border-left-color: var(--cinnabar);
  background: rgba(164, 64, 52, 0.04);
}

.retry-feedback strong {
  color: #52745c;
  font-size: 13px;
}

.retry-feedback.incorrect strong {
  color: var(--cinnabar);
}

.retry-feedback p {
  display: grid;
  grid-template-columns: 70px minmax(0, 1fr);
  gap: 10px;
  margin: 9px 0 0;
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.retry-feedback p span {
  color: var(--ink-3);
}

.card-footer {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--hair);
}

.card-footer p {
  margin: 0;
  color: var(--ink-3);
  font-size: 10px;
  line-height: 1.7;
}

.card-footer button {
  min-height: 40px;
  flex-shrink: 0;
  padding: 0 20px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  cursor: pointer;
}

.card-footer button:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@media (max-width: 640px) {
  .toolbar,
  .card-footer {
    align-items: stretch;
    flex-direction: column;
  }

  .toolbar label {
    width: 100%;
  }

  .option-list {
    grid-template-columns: 1fr;
  }

  .card-footer button {
    width: 100%;
  }

  .retry-feedback p {
    grid-template-columns: 1fr;
    gap: 2px;
  }

  .attempt-stats {
    gap: 16px;
  }
}
</style>
