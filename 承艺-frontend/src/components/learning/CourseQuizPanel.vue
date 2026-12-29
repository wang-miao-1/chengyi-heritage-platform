<script setup lang="ts">
import axios from 'axios'
import { computed, ref, watch } from 'vue'
import {
  fetchMyQuizAttempts,
  fetchPublicCourseQuiz,
  fetchPublicQuiz,
  submitQuizAttempt,
  type PublicCourseQuiz,
  type QuizAttemptResult,
  type QuizQuestionType,
} from '@/api/quiz'

interface ApiErrorBody {
  message?: string
}

const props = defineProps<{ courseId: number }>()

const quiz = ref<PublicCourseQuiz | null>(null)
const attempts = ref<QuizAttemptResult[]>([])
const latestResult = ref<QuizAttemptResult | null>(null)
const selectedOptions = ref<Record<number, string[]>>({})
const loading = ref(true)
const historyLoading = ref(false)
const submitting = ref(false)
const restarting = ref(false)
const loadError = ref('')
const historyError = ref('')
const actionError = ref('')
let loadVersion = 0

const answeredCount = computed(() => quiz.value?.questions.filter(
  (question) => (selectedOptions.value[question.id]?.length ?? 0) > 0,
).length ?? 0)

const questionTypeNames: Record<QuizQuestionType, string> = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  TRUE_FALSE: '判断题',
}

function errorText(error: unknown, fallback: string) {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const message = error.response?.data?.message
    if (message) return message
    if (error.response?.status === 403) return '没有权限访问此测验'
    if (error.response?.status === 401) return '登录状态已失效，请重新登录'
  }
  return fallback
}

async function loadAttempts(quizId: number, version = loadVersion) {
  historyLoading.value = true
  historyError.value = ''
  try {
    const result = await fetchMyQuizAttempts(quizId)
    if (version !== loadVersion) return
    attempts.value = result
  } catch (error) {
    if (version !== loadVersion) return
    historyError.value = errorText(error, '历史成绩加载失败，请稍后重试')
  } finally {
    if (version === loadVersion) historyLoading.value = false
  }
}

async function load() {
  const version = ++loadVersion
  loading.value = true
  historyLoading.value = false
  loadError.value = ''
  historyError.value = ''
  actionError.value = ''
  quiz.value = null
  attempts.value = []
  latestResult.value = null
  selectedOptions.value = {}
  try {
    const result = await fetchPublicCourseQuiz(props.courseId)
    if (version !== loadVersion) return
    quiz.value = result
    if (result) await loadAttempts(result.id, version)
  } catch (error) {
    if (version !== loadVersion) return
    loadError.value = errorText(error, '课程测验加载失败，请稍后重试')
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function isSelected(questionId: number, option: string) {
  return selectedOptions.value[questionId]?.includes(option) ?? false
}

function selectSingle(questionId: number, option: string) {
  if (submitting.value) return
  selectedOptions.value = { ...selectedOptions.value, [questionId]: [option] }
  actionError.value = ''
}

function toggleMultiple(questionId: number, option: string) {
  if (submitting.value) return
  const current = selectedOptions.value[questionId] ?? []
  const next = current.includes(option)
    ? current.filter((item) => item !== option)
    : [...current, option]
  selectedOptions.value = { ...selectedOptions.value, [questionId]: next }
  actionError.value = ''
}

async function submit() {
  const currentQuiz = quiz.value
  if (!currentQuiz || submitting.value || restarting.value || !currentQuiz.questions.length) return
  submitting.value = true
  actionError.value = ''
  try {
    const result = await submitQuizAttempt(currentQuiz.id, {
      answers: currentQuiz.questions.map((question) => ({
        questionId: question.id,
        selectedOptions: [...(selectedOptions.value[question.id] ?? [])],
      })),
    })
    latestResult.value = result
    attempts.value = [result, ...attempts.value.filter((item) => item.attemptId !== result.attemptId)]
  } catch (error) {
    actionError.value = errorText(error, '测验提交失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

async function restart() {
  const currentQuiz = quiz.value
  if (!currentQuiz || restarting.value || submitting.value) return
  restarting.value = true
  actionError.value = ''
  try {
    const freshQuiz = await fetchPublicQuiz(currentQuiz.id)
    quiz.value = freshQuiz
    latestResult.value = null
    selectedOptions.value = {}
  } catch (error) {
    actionError.value = errorText(error, '无法开始新的测验，请稍后重试')
  } finally {
    restarting.value = false
  }
}

function formatOptions(options: string[]) {
  return options.length ? options.join('；') : '未作答'
}

function formatScore(value: number) {
  return String(Number(value.toFixed(2)))
}

function formatDateTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}

watch(() => props.courseId, () => void load(), { immediate: true })
</script>

<template>
  <section class="quiz-panel" aria-labelledby="course-quiz-heading">
    <header class="panel-head">
      <div>
        <p class="eyebrow">检验 / COURSE QUIZ</p>
        <h2 id="course-quiz-heading">课程测验</h2>
      </div>
      <span v-if="quiz" class="pass-rule">{{ quiz.passScore }} 分合格</span>
    </header>

    <div v-if="loading" class="state" aria-busy="true">正在加载课程测验…</div>
    <div v-else-if="loadError" class="error-state" role="alert">
      <p>{{ loadError }}</p>
      <button type="button" @click="load">重新加载</button>
    </div>
    <div v-else-if="!quiz" class="state empty">本课程暂未发布测验，发布后即可在这里作答。</div>

    <template v-else>
      <div class="quiz-summary">
        <div>
          <h3>{{ quiz.title }}</h3>
          <p>共 {{ quiz.questions.length }} 题，满分 100 分。成绩与逐题解析均由服务端在提交后返回。</p>
        </div>
        <span>{{ quiz.questions.length }} QUESTIONS</span>
      </div>

      <div v-if="latestResult" class="result-section" aria-live="polite">
        <div class="score-card" :class="latestResult.passed ? 'passed' : 'failed'">
          <div class="score-main">
            <span>本次得分</span>
            <strong>{{ formatScore(latestResult.score) }}<small>分</small></strong>
          </div>
          <div class="score-meta">
            <strong>{{ latestResult.passed ? '测验通过' : '暂未通过' }}</strong>
            <span>答对 {{ latestResult.correctCount }} / {{ latestResult.questionCount }} 题 · 合格线 {{ latestResult.passScore }} 分</span>
            <time :datetime="latestResult.submittedAt">{{ formatDateTime(latestResult.submittedAt) }}</time>
          </div>
          <button type="button" :disabled="restarting" @click="restart">
            {{ restarting ? '正在准备…' : '重新测验' }}
          </button>
        </div>

        <div class="answer-review">
          <h4>逐题结果与解析</h4>
          <article
            v-for="answer in latestResult.answers"
            :key="answer.questionId"
            class="review-item"
            :class="answer.correct ? 'is-correct' : 'is-wrong'"
          >
            <header>
              <span>第 {{ answer.seq }} 题 · {{ questionTypeNames[answer.questionType] }}</span>
              <strong>{{ answer.correct ? '回答正确' : '回答错误' }}</strong>
            </header>
            <h5>{{ answer.stem }}</h5>
            <dl>
              <div><dt>你的答案</dt><dd>{{ formatOptions(answer.selectedOptions) }}</dd></div>
              <div><dt>正确答案</dt><dd>{{ formatOptions(answer.correctOptions) }}</dd></div>
            </dl>
            <div class="explanation">
              <span>解析</span>
              <p>{{ answer.explanation || '本题暂未提供解析。' }}</p>
            </div>
          </article>
          <div v-if="!latestResult.answers.length" class="state">本次作答没有可展示的逐题结果。</div>
        </div>
      </div>

      <form v-else-if="quiz.questions.length" class="quiz-form" @submit.prevent="submit">
        <fieldset
          v-for="question in quiz.questions"
          :key="question.id"
          class="question-card"
          :disabled="submitting"
        >
          <legend>
            <span>第 {{ question.seq }} 题</span>
            <small>{{ questionTypeNames[question.questionType] }}</small>
          </legend>
          <p class="stem">{{ question.stem }}</p>
          <p v-if="question.questionType === 'MULTIPLE'" class="question-tip">请选择所有正确选项</p>
          <p v-else class="question-tip">请选择一个选项</p>
          <div class="option-list">
            <label
              v-for="(option, optionIndex) in question.options"
              :key="`${question.id}-${optionIndex}`"
              class="option-item"
              :class="{ selected: isSelected(question.id, option) }"
            >
              <input
                v-if="question.questionType === 'MULTIPLE'"
                type="checkbox"
                :name="`question-${question.id}`"
                :value="option"
                :checked="isSelected(question.id, option)"
                @change="toggleMultiple(question.id, option)"
              />
              <input
                v-else
                type="radio"
                :name="`question-${question.id}`"
                :value="option"
                :checked="isSelected(question.id, option)"
                @change="selectSingle(question.id, option)"
              />
              <span class="option-index">{{ String.fromCharCode(65 + optionIndex) }}</span>
              <span>{{ option }}</span>
            </label>
          </div>
        </fieldset>

        <div class="submit-row">
          <p>已作答 {{ answeredCount }} / {{ quiz.questions.length }} 题；未作答题目将由服务端按错误计分。</p>
          <button type="submit" :disabled="submitting || restarting">
            {{ submitting ? '正在提交并评分…' : '提交测验' }}
          </button>
        </div>
      </form>
      <div v-else class="state empty">测验暂未配置题目，暂时无法作答。</div>

      <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>

      <section class="history-section" aria-labelledby="quiz-history-heading">
        <div class="history-head">
          <h3 id="quiz-history-heading">历史成绩</h3>
          <span v-if="attempts.length">共 {{ attempts.length }} 次作答</span>
        </div>
        <div v-if="historyLoading" class="history-state" aria-busy="true">历史成绩加载中…</div>
        <div v-else-if="historyError" class="history-error" role="alert">
          <span>{{ historyError }}</span>
          <button type="button" @click="quiz && loadAttempts(quiz.id)">重试</button>
        </div>
        <div v-else-if="!attempts.length" class="history-state">还没有作答记录，提交后可在这里查看成绩。</div>
        <div v-else class="history-table-wrap">
          <table>
            <thead><tr><th scope="col">提交时间</th><th scope="col">得分</th><th scope="col">答对题数</th><th scope="col">结果</th></tr></thead>
            <tbody>
              <tr v-for="attempt in attempts" :key="attempt.attemptId">
                <td><time :datetime="attempt.submittedAt">{{ formatDateTime(attempt.submittedAt) }}</time></td>
                <td><strong>{{ formatScore(attempt.score) }}</strong> / 100</td>
                <td>{{ attempt.correctCount }} / {{ attempt.questionCount }}</td>
                <td><span :class="attempt.passed ? 'pass-text' : 'fail-text'">{{ attempt.passed ? '通过' : '未通过' }}</span></td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </template>
  </section>
</template>

<style scoped>
.quiz-panel {
  padding-top: clamp(28px, 4vw, 40px);
  border-top: 1px solid var(--hair);
}

.panel-head,
.history-head,
.question-card legend,
.review-item header,
.submit-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.eyebrow {
  margin: 0 0 7px;
  color: var(--gold-deep);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.22em;
}

h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(22px, 2.4vw, 27px);
  font-weight: 600;
}

.pass-rule {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.quiz-summary {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  margin: 22px 0 28px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--hair);
}

.quiz-summary h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.quiz-summary p {
  max-width: 62ch;
  margin: 9px 0 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.8;
}

.quiz-summary > span {
  flex-shrink: 0;
  color: var(--ink-3);
  font-size: 9px;
  letter-spacing: 0.16em;
}

.quiz-form {
  display: grid;
  gap: 22px;
}

.question-card {
  min-width: 0;
  margin: 0;
  padding: 0 0 24px;
  border: 0;
  border-bottom: 1px solid var(--hair);
}

.question-card legend {
  width: 100%;
  padding: 0;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.question-card legend small {
  color: var(--ink-3);
  font-size: 10px;
}

.stem {
  margin: 15px 0 5px;
  color: var(--ink);
  font-size: 15px;
  font-weight: 500;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.question-tip {
  margin: 0 0 13px;
  color: var(--ink-3);
  font-size: 10px;
}

.option-list {
  display: grid;
  gap: 8px;
}

.option-item {
  display: grid;
  grid-template-columns: 18px 26px minmax(0, 1fr);
  gap: 8px;
  align-items: center;
  min-height: 46px;
  padding: 9px 12px;
  border: 1px solid var(--hair);
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.6;
  cursor: pointer;
  transition: border-color var(--dur) ease, background var(--dur) ease;
}

.option-item:hover {
  border-color: var(--gold-deep);
}

.option-item.selected {
  border-color: var(--gold);
  background: rgba(176, 137, 80, 0.07);
  color: var(--ink);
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

.submit-row {
  align-items: center;
}

.submit-row p {
  margin: 0;
  color: var(--ink-3);
  font-size: 11px;
  line-height: 1.7;
}

.submit-row button,
.score-card > button {
  min-height: 42px;
  flex-shrink: 0;
  padding: 0 22px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
}

.submit-row button:hover:not(:disabled),
.score-card > button:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

button:disabled,
fieldset:disabled .option-item {
  cursor: not-allowed;
  opacity: 0.58;
}

.score-card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: clamp(20px, 4vw, 40px);
  align-items: center;
  padding: 24px;
  border: 1px solid var(--hair);
  border-left: 3px solid #52745c;
  background: rgba(82, 116, 92, 0.04);
}

.score-card.failed {
  border-left-color: var(--cinnabar);
  background: rgba(164, 64, 52, 0.035);
}

.score-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.score-main > span,
.score-meta span,
.score-meta time {
  color: var(--ink-3);
  font-size: 10px;
  line-height: 1.7;
}

.score-main strong {
  font-family: var(--serif);
  font-size: 42px;
  font-weight: 600;
  line-height: 1;
}

.score-main small {
  margin-left: 4px;
  font-family: var(--sans);
  font-size: 11px;
  font-weight: 400;
}

.score-meta {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 5px;
}

.score-meta strong {
  color: #52745c;
  font-family: var(--serif);
  font-size: 19px;
}

.failed .score-meta strong {
  color: var(--cinnabar);
}

.answer-review {
  margin-top: 30px;
}

.answer-review > h4 {
  margin: 0 0 12px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.review-item {
  padding: 20px 0;
  border-top: 1px solid var(--hair);
}

.review-item header > span {
  color: var(--ink-3);
  font-size: 10px;
  letter-spacing: 0.08em;
}

.review-item header > strong {
  color: #52745c;
  font-size: 11px;
  font-weight: 500;
}

.review-item.is-wrong header > strong {
  color: var(--cinnabar);
}

.review-item h5 {
  margin: 12px 0;
  font-size: 14px;
  font-weight: 500;
  line-height: 1.8;
  white-space: pre-wrap;
}

.review-item dl {
  display: grid;
  gap: 6px;
  margin: 0;
}

.review-item dl > div {
  display: grid;
  grid-template-columns: 70px minmax(0, 1fr);
  gap: 12px;
  font-size: 12px;
  line-height: 1.75;
}

.review-item dt {
  color: var(--ink-3);
}

.review-item dd {
  margin: 0;
  overflow-wrap: anywhere;
}

.explanation {
  margin-top: 13px;
  padding: 12px 14px;
  background: rgba(38, 34, 28, 0.035);
}

.explanation > span {
  color: var(--gold-deep);
  font-size: 10px;
  letter-spacing: 0.12em;
}

.explanation p {
  margin: 5px 0 0;
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.history-section {
  margin-top: 34px;
  padding-top: 22px;
  border-top: 1px solid var(--hair);
}

.history-head {
  margin-bottom: 12px;
}

.history-head h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.history-head > span {
  color: var(--ink-3);
  font-size: 10px;
}

.history-table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 520px;
  border-collapse: collapse;
  font-size: 11px;
}

th,
td {
  padding: 12px 10px;
  border-bottom: 1px solid var(--hair);
  text-align: left;
  font-variant-numeric: tabular-nums;
}

th {
  color: var(--ink-3);
  font-size: 10px;
  font-weight: 400;
}

td strong {
  font-family: var(--serif);
  font-size: 17px;
}

.pass-text {
  color: #52745c;
}

.fail-text,
.action-error,
.error-state,
.history-error {
  color: var(--cinnabar);
}

.action-error {
  margin: 18px 0 0;
  padding-left: 12px;
  border-left: 2px solid var(--cinnabar);
  font-size: 12px;
  line-height: 1.8;
}

.state,
.history-state {
  padding: 28px 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.8;
  text-align: center;
}

.empty {
  border-block: 1px solid var(--hair);
}

.error-state,
.history-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 0;
  font-size: 12px;
}

.error-state p {
  margin: 0;
}

.error-state button,
.history-error button {
  flex-shrink: 0;
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: transparent;
  color: inherit;
  font-size: 11px;
  cursor: pointer;
}

@media (max-width: 640px) {
  .quiz-summary,
  .submit-row {
    align-items: flex-start;
    flex-direction: column;
  }

  .quiz-summary > span {
    display: none;
  }

  .submit-row button {
    width: 100%;
  }

  .score-card {
    grid-template-columns: 1fr;
    gap: 18px;
    padding: 20px;
  }

  .score-card > button {
    width: 100%;
  }

  .review-item dl > div {
    grid-template-columns: 1fr;
    gap: 2px;
  }

  .option-item {
    grid-template-columns: 18px 22px minmax(0, 1fr);
    padding-inline: 10px;
  }
}
</style>
