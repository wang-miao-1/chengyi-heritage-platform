<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import {
  fetchRandomHeritageQuestions,
  submitHeritageAnswer,
  fetchHeritageQuizStats,
  type HeritageQuizQuestion,
  type HeritageQuizResult,
  type HeritageQuizStats,
} from '@/api/heritageQuiz'
import { useAuthStore } from '@/stores/auth'
import { useToast } from '@/composables/useToast'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()

const questions = ref<HeritageQuizQuestion[]>([])
const index = ref(0)
const selected = ref<string | null>(null)
const result = ref<HeritageQuizResult | null>(null)
const stats = ref<HeritageQuizStats | null>(null)
const correctCount = ref(0)
const answeredCount = ref(0)
const earnedTotal = ref(0)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const finished = ref(false)

const current = computed(() => questions.value[index.value] ?? null)
const progress = computed(() =>
  questions.value.length ? Math.round(((index.value + (result.value ? 1 : 0)) / questions.value.length) * 100) : 0,
)
const scoreRate = computed(() =>
  questions.value.length ? Math.round((correctCount.value / questions.value.length) * 100) : 0,
)
const ringOffset = computed(() => 2 * Math.PI * 52 * (1 - scoreRate.value / 100))
const gradeText = computed(() => {
  if (scoreRate.value === 100) return '博古通今，全题答对！'
  if (scoreRate.value >= 80) return '功底扎实，非遗达人。'
  if (scoreRate.value >= 60) return '循序渐进，继续精进。'
  return '多读档案，下轮更进一步。'
})

const difficultyText: Record<string, string> = { EASY: '入门', MEDIUM: '进阶', HARD: '挑战' }
const categoryText: Record<string, string> = { CRAFT: '技艺', HISTORY: '历史', GENERAL: '综合' }

async function loadQuestions() {
  loading.value = true
  error.value = ''
  finished.value = false
  index.value = 0
  selected.value = null
  result.value = null
  correctCount.value = 0
  answeredCount.value = 0
  earnedTotal.value = 0
  try {
    questions.value = await fetchRandomHeritageQuestions(5)
  } catch {
    error.value = '题目加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  if (!auth.isLoggedIn) return
  try {
    stats.value = await fetchHeritageQuizStats()
  } catch {
    // 统计加载失败不阻塞答题流程
  }
}

async function choose(optionKey: string) {
  if (result.value || !current.value || submitting.value) return
  if (!auth.isLoggedIn) {
    toast('登录后即可作答并累计积分', 'info')
    void router.push({ name: 'login', query: { redirect: '/heritage-quiz' } })
    return
  }
  selected.value = optionKey
  submitting.value = true
  error.value = ''
  try {
    const res = await submitHeritageAnswer(current.value.id, optionKey)
    result.value = res
    answeredCount.value++
    if (res.correct) {
      correctCount.value++
      if (res.earnedPoints > 0) {
        earnedTotal.value += res.earnedPoints
        toast(`回答正确，+${res.earnedPoints} 积分`, 'success')
      }
    }
    await loadStats()
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '提交失败'
    error.value = msg
    toast(msg, 'error')
  } finally {
    submitting.value = false
  }
}

function next() {
  if (index.value + 1 >= questions.value.length) {
    finished.value = true
  } else {
    index.value++
    selected.value = null
    result.value = null
  }
}

function onKeydown(event: KeyboardEvent) {
  if (loading.value || finished.value || !current.value) return
  const tag = (event.target as HTMLElement | null)?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA') return

  if (result.value && event.key === 'Enter') {
    event.preventDefault()
    next()
    return
  }
  if (result.value) return

  const key = event.key.toUpperCase()
  const idxMap: Record<string, number> = { '1': 0, '2': 1, '3': 2, '4': 3 }
  const opt = key in idxMap
    ? current.value.options[idxMap[key]]
    : current.value.options.find((item) => item.key.toUpperCase() === key)
  if (opt) {
    event.preventDefault()
    void choose(opt.key)
  }
}

onMounted(() => {
  void loadQuestions()
  void loadStats()
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div>
    <PageHero
      eyebrow="研习 / QUIZ"
      title="非遗答题闯关"
      description="每轮随机抽取 5 道非遗知识题，答对可获积分。支持键盘快捷键 A–D / 1–4 作答，Enter 切换下一题。"
    />

    <section class="cy-container quiz-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <div v-if="stats" class="stats-grid">
        <div class="cy-card stat-cell"><span>累计作答</span><strong>{{ stats.answered }}</strong></div>
        <div class="cy-card stat-cell"><span>累计答对</span><strong>{{ stats.correct }}</strong></div>
        <div class="cy-card stat-cell"><span>正确率</span><strong>{{ stats.accuracy }}<small>%</small></strong></div>
        <div class="cy-card stat-cell"><span>题库总量</span><strong>{{ stats.totalQuestions }}</strong></div>
      </div>

      <CySkeleton v-if="loading" variant="detail" />

      <div v-else-if="finished" class="cy-card finish-card">
        <span class="finish-eyebrow">ROUND COMPLETE</span>
        <div class="ring-wrap">
          <svg viewBox="0 0 120 120" class="score-ring" aria-hidden="true">
            <circle cx="60" cy="60" r="52" fill="none" stroke="var(--line-soft)" stroke-width="6" />
            <circle
              cx="60"
              cy="60"
              r="52"
              fill="none"
              stroke="var(--cinnabar)"
              stroke-width="6"
              stroke-dasharray="326.73"
              :stroke-dashoffset="ringOffset"
              stroke-linecap="square"
              transform="rotate(-90 60 60)"
            />
          </svg>
          <div class="ring-text">
            <strong>{{ correctCount }} / {{ questions.length }}</strong>
            <span>{{ scoreRate }}%</span>
          </div>
        </div>
        <h2>{{ gradeText }}</h2>
        <p class="finish-hint">
          本轮答对 {{ correctCount }} 题<template v-if="earnedTotal > 0">，累计获得 <strong>+{{ earnedTotal }}</strong> 积分</template>。
        </p>
        <div class="finish-actions">
          <button type="button" class="cy-btn-cinnabar" @click="loadQuestions">再来一组</button>
          <RouterLink to="/daily-knowledge" class="cy-btn">阅读每日知识</RouterLink>
        </div>
      </div>

      <div v-else-if="current" class="cy-card quiz-card">
        <div class="quiz-head">
          <span class="badge">{{ categoryText[current.category] || current.category }}</span>
          <span class="badge diff">{{ difficultyText[current.difficulty] || current.difficulty }}</span>
          <span class="quiz-progress">第 {{ index + 1 }} / {{ questions.length }} 题</span>
        </div>

        <div class="progress-wrap" aria-hidden="true">
          <div class="progress-bar" :style="{ width: `${progress}%` }" />
        </div>

        <h2 class="question-text">{{ current.question }}</h2>

        <div class="options">
          <button
            v-for="opt in current.options"
            :key="opt.key"
            type="button"
            :class="[
              'option',
              {
                selected: selected === opt.key,
                correct: result && opt.key === result.correctOption,
                wrong: result && selected === opt.key && !result.correct,
              },
            ]"
            :disabled="Boolean(result) || submitting"
            @click="choose(opt.key)"
          >
            <span class="opt-key">{{ opt.key }}</span>
            <span class="opt-text">{{ opt.text }}</span>
          </button>
        </div>

        <div v-if="result" class="result-box" :class="result.correct ? 'ok' : 'no'">
          <p class="result-title">
            {{ result.correct ? '回答正确' : `回答有误，正确答案是 ${result.correctOption}` }}
            <span v-if="result.earnedPoints > 0" class="earned-tag">+{{ result.earnedPoints }} 积分</span>
          </p>
          <p v-if="result.explanation" class="result-explain">{{ result.explanation }}</p>
        </div>

        <div class="quiz-foot">
          <span class="key-hint">快捷键：<kbd>A–D</kbd> 作答 · <kbd>Enter</kbd> 下一题</span>
          <button v-if="result" type="button" class="cy-btn-cinnabar" @click="next">
            {{ index + 1 >= questions.length ? '查看成绩' : '下一题 →' }}
          </button>
        </div>
      </div>

      <CyEmptyState v-else seal="题" title="暂无可用题目" description="题库内容正在补充中，请稍后再来。" />
    </section>
  </div>
</template>

<style scoped>
.quiz-page {
  max-width: 820px;
  padding: 40px 0 80px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 24px;
}

.stat-cell {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
}

.stat-cell span {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.stat-cell strong {
  color: var(--ink);
  font-family: var(--serif);
  font-size: 26px;
  font-weight: 600;
  line-height: 1;
}

.stat-cell small {
  margin-left: 2px;
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 12px;
}

.quiz-card {
  padding: 28px 30px;
}

.quiz-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
}

.badge {
  padding: 3px 9px;
  border-radius: 2px;
  background: var(--dai-tint);
  color: var(--dai);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.badge.diff {
  background: var(--cinnabar-tint);
  color: var(--cinnabar);
}

.quiz-progress {
  margin-left: auto;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.progress-wrap {
  height: 3px;
  margin-bottom: 24px;
  background: var(--line-soft);
}

.progress-bar {
  height: 100%;
  background: var(--cinnabar);
  transition: width var(--dur-slow) var(--ease-out);
}

.question-text {
  margin: 0 0 24px;
  font-family: var(--serif);
  font-size: clamp(20px, 2.4vw, 24px);
  font-weight: 600;
  line-height: 1.5;
}

.options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.option {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  color: var(--ink);
  font-size: 15px;
  text-align: left;
  cursor: pointer;
}

.option:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--paper-2);
}

.option.selected {
  border-color: var(--cinnabar);
  background: var(--cinnabar-tint);
}

.option.correct {
  border-color: var(--jade);
  background: var(--jade-tint);
}

.option.wrong {
  border-color: var(--cinnabar);
  background: var(--cinnabar-tint-strong);
}

.opt-key {
  display: grid;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  place-items: center;
  border: 1px solid var(--line);
  background: var(--bg);
  color: var(--dai);
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
}

.option.correct .opt-key {
  border-color: var(--jade);
  background: var(--jade);
  color: var(--cream);
}

.option.wrong .opt-key {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

.result-box {
  margin-top: 20px;
  padding: 16px 18px;
  border-left: 3px solid var(--dai);
  border-radius: var(--radius-xs);
}

.result-box.ok {
  border-left-color: var(--jade);
  background: var(--jade-tint);
}

.result-box.no {
  border-left-color: var(--cinnabar);
  background: var(--cinnabar-tint);
}

.result-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin: 0;
  font-weight: 600;
  font-size: 14px;
}

.earned-tag {
  padding: 2px 8px;
  background: var(--gold-tint);
  color: var(--gold-deep);
  font-size: 12px;
}

.result-explain {
  margin: 8px 0 0;
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.75;
}

.quiz-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px solid var(--line-soft);
}

.key-hint {
  color: var(--ink-3);
  font-size: 12px;
}

.key-hint kbd {
  padding: 1px 5px;
  border: 1px solid var(--line);
  background: var(--bg);
  font-family: var(--sans);
  font-size: 11px;
}

.finish-card {
  padding: 48px 28px;
  text-align: center;
}

.finish-eyebrow {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.28em;
}

.ring-wrap {
  position: relative;
  width: 132px;
  height: 132px;
  margin: 22px auto 18px;
}

.score-ring {
  width: 100%;
  height: 100%;
}

.ring-text {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ring-text strong {
  font-family: var(--serif);
  font-size: 26px;
  line-height: 1;
}

.ring-text span {
  margin-top: 4px;
  color: var(--ink-3);
  font-size: 12px;
}

.finish-card h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 24px;
}

.finish-hint {
  margin: 10px 0 28px;
  color: var(--ink-3);
  font-size: 14px;
}

.finish-hint strong {
  color: var(--cinnabar);
}

.finish-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
}

@media (max-width: 640px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .quiz-card {
    padding: 20px 18px;
  }
}
</style>
