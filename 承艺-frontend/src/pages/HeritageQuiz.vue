<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import {
  fetchRandomHeritageQuestions, submitHeritageAnswer, fetchHeritageQuizStats,
  type HeritageQuizQuestion, type HeritageQuizResult, type HeritageQuizStats,
} from '@/api/heritageQuiz'
import { useAuthStore } from '@/stores/auth'
import { useRouter } from 'vue-router'

const auth = useAuthStore()
const router = useRouter()
const questions = ref<HeritageQuizQuestion[]>([])
const index = ref(0)
const selected = ref<string | null>(null)
const result = ref<HeritageQuizResult | null>(null)
const stats = ref<HeritageQuizStats | null>(null)
const correctCount = ref(0)
const answeredCount = ref(0)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const finished = ref(false)

const current = computed(() => questions.value[index.value] ?? null)
const progress = computed(() =>
  questions.value.length ? Math.round((index.value / questions.value.length) * 100) : 0,
)

const difficultyText: Record<string, string> = { EASY: '简单', MEDIUM: '中等', HARD: '困难' }
const categoryText: Record<string, string> = {
  CRAFT: '技艺', HISTORY: '历史', GENERAL: '综合',
}

async function loadQuestions() {
  loading.value = true
  error.value = ''
  finished.value = false
  index.value = 0
  selected.value = null
  result.value = null
  correctCount.value = 0
  answeredCount.value = 0
  try {
    questions.value = await fetchRandomHeritageQuestions(5)
  } catch {
    error.value = '题目加载失败'
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  if (!auth.isLoggedIn) return
  try { stats.value = await fetchHeritageQuizStats() } catch { /* ignore */ }
}

async function choose(optionKey: string) {
  if (result.value || !current.value) return
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: '/heritage-quiz' } })
    return
  }
  selected.value = optionKey
  submitting.value = true
  try {
    const res = await submitHeritageAnswer(current.value.id, optionKey)
    result.value = res
    answeredCount.value++
    if (res.correct) correctCount.value++
    await loadStats()
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '提交失败'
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

onMounted(() => {
  void loadQuestions()
  void loadStats()
})
</script>

<template>
  <PageHero title="非遗答题闯关" subtitle="边玩边学，答对可赚取积分" />
  <section class="cy-container quiz-page">
    <p v-if="error" class="cy-error">{{ error }}</p>

    <div v-if="stats" class="stats-bar">
      <span>已答 {{ stats.answered }} 题</span>
      <span>正确 {{ stats.correct }} 题</span>
      <span>正确率 {{ stats.accuracy }}%</span>
      <span>题库 {{ stats.totalQuestions }} 题</span>
    </div>

    <div v-if="loading" class="empty">加载中…</div>

    <div v-else-if="finished" class="finish-card">
      <h2>闯关完成</h2>
      <p class="finish-score">{{ correctCount }} / {{ questions.length }}</p>
      <p class="finish-hint">本次答对 {{ correctCount }} 题，继续加油！</p>
      <button class="cy-btn-solid" @click="loadQuestions">再来一组</button>
    </div>

    <div v-else-if="current" class="quiz-card">
      <div class="quiz-head">
        <span class="badge">{{ categoryText[current.category] || current.category }}</span>
        <span class="badge diff">{{ difficultyText[current.difficulty] }}</span>
        <span class="quiz-progress">{{ index + 1 }} / {{ questions.length }}</span>
      </div>
      <div class="progress-wrap"><div class="progress-bar" :style="{ width: progress + '%' }"></div></div>
      <h2 class="question-text">{{ current.question }}</h2>

      <div class="options">
        <button
          v-for="opt in current.options"
          :key="opt.key"
          :class="[
            'option',
            {
              selected: selected === opt.key,
              correct: result && opt.key === result.correctOption,
              wrong: result && selected === opt.key && !result.correct,
            },
          ]"
          :disabled="!!result || submitting"
          @click="choose(opt.key)"
        >
          <span class="opt-key">{{ opt.key }}</span>
          <span class="opt-text">{{ opt.text }}</span>
        </button>
      </div>

      <div v-if="result" class="result-box" :class="{ ok: result.correct, no: !result.correct }">
        <p class="result-title">
          {{ result.correct ? '✓ 回答正确' : '✗ 回答错误' }}
          <span v-if="result.earnedPoints > 0"> +{{ result.earnedPoints }} 积分</span>
        </p>
        <p v-if="result.explanation" class="result-explain">{{ result.explanation }}</p>
      </div>

      <div class="quiz-actions">
        <button v-if="result" class="cy-btn-solid" @click="next">
          {{ index + 1 >= questions.length ? '查看结果' : '下一题' }}
        </button>
      </div>
    </div>

    <div v-else class="empty">暂无题目</div>
  </section>
</template>

<style scoped>
.quiz-page { padding: 32px 0 64px; max-width: 760px; }
.stats-bar {
  display: flex; gap: 18px; flex-wrap: wrap;
  padding: 12px 18px;
  background: var(--paper-2);
  border-radius: 10px;
  margin-bottom: 20px;
  font-size: 13px;
  color: var(--dai);
}
.quiz-card {
  border: 1px solid var(--line);
  border-radius: 16px;
  background: var(--paper);
  padding: 28px;
}
.quiz-head { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
.badge { font-size: 12px; padding: 3px 10px; border-radius: 10px; background: var(--paper-2); color: var(--dai); }
.badge.diff { color: var(--cinnabar); background: rgba(196, 78, 58, 0.08); }
.quiz-progress { margin-left: auto; font-size: 13px; color: var(--dai-soft); }
.progress-wrap { height: 6px; background: var(--line-soft); border-radius: 3px; overflow: hidden; margin-bottom: 22px; }
.progress-bar { height: 100%; background: var(--cinnabar); transition: width var(--dur) ease; }
.question-text { font-size: 20px; line-height: 1.5; margin: 0 0 22px; }
.options { display: flex; flex-direction: column; gap: 12px; }
.option {
  display: flex; align-items: center; gap: 14px;
  padding: 14px 18px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--paper);
  font-size: 15px;
  text-align: left;
  cursor: pointer;
  transition: all var(--dur) ease;
}
.option:hover:not(:disabled) { border-color: var(--cinnabar); }
.option.selected { border-color: var(--cinnabar); background: rgba(196, 78, 58, 0.05); }
.option.correct { border-color: #2e7d32; background: rgba(76, 175, 80, 0.1); }
.option.wrong { border-color: var(--cinnabar); background: rgba(196, 78, 58, 0.1); }
.opt-key {
  width: 28px; height: 28px; border-radius: 50%;
  background: var(--paper-2);
  display: grid; place-items: center;
  font-weight: 700; font-size: 14px; flex-shrink: 0;
}
.option.correct .opt-key { background: #2e7d32; color: #fff; }
.option.wrong .opt-key { background: var(--cinnabar); color: #fff; }
.result-box { margin-top: 20px; padding: 16px; border-radius: 10px; }
.result-box.ok { background: rgba(76, 175, 80, 0.08); }
.result-box.no { background: rgba(196, 78, 58, 0.06); }
.result-title { margin: 0 0 8px; font-weight: 600; }
.result-explain { margin: 0; font-size: 14px; color: var(--dai); line-height: 1.6; }
.quiz-actions { margin-top: 20px; text-align: right; }
.finish-card {
  text-align: center;
  padding: 48px;
  border: 1px solid var(--line);
  border-radius: 16px;
  background: var(--paper);
}
.finish-card h2 { margin: 0 0 16px; }
.finish-score { font-size: 48px; font-weight: 700; color: var(--cinnabar); margin: 0; }
.finish-hint { color: var(--dai-soft); margin: 12px 0 24px; }
.empty { padding: 48px; text-align: center; color: var(--dai-soft); }
</style>
