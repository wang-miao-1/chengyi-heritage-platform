<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import type { CourseChapter } from '@/api/course'
import {
  createCheckIn,
  fetchCheckIns,
  fetchCheckInStats,
  type LearningCheckIn,
  type LearningCheckInStats,
} from '@/api/learning'

const props = defineProps<{
  courseId: number
  courseTitle: string
  chapters: CourseChapter[]
  activeChapterId: number | null
}>()

const records = ref<LearningCheckIn[]>([])
const stats = ref<LearningCheckInStats | null>(null)
const selectedChapterId = ref(props.activeChapterId ?? props.chapters[0]?.id ?? 0)
const durationMinutes = ref(30)
const reflection = ref('')
const loading = ref(true)
const submitting = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const recentRecords = computed(() => records.value.slice(0, 6))
const today = computed(() => {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
})
const hasTodayCheckIn = computed(() => records.value.some((item) => item.checkInDate === today.value))

function errorText(error: unknown, fallback: string) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? fallback : fallback
}

function hydrateToday() {
  const record = records.value.find((item) => item.checkInDate === today.value)
  if (!record) return
  selectedChapterId.value = record.chapterId
  durationMinutes.value = record.durationMinutes
  reflection.value = record.reflection ?? ''
}

async function load(showLoading = true) {
  if (showLoading) loading.value = true
  errorMsg.value = ''
  try {
    const [history, summary] = await Promise.all([
      fetchCheckIns({ courseId: props.courseId }),
      fetchCheckInStats(props.courseId),
    ])
    records.value = history
    stats.value = summary
    if (showLoading) hydrateToday()
  } catch (error) {
    errorMsg.value = errorText(error, '打卡数据加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (submitting.value) return
  const minutes = Number(durationMinutes.value)
  if (!selectedChapterId.value) {
    errorMsg.value = '请选择本次学习的章节'
    return
  }
  if (!Number.isInteger(minutes) || minutes < 1 || minutes > 1440) {
    errorMsg.value = '学习时长须为 1 至 1440 分钟的整数'
    return
  }
  submitting.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await createCheckIn({
      courseId: props.courseId,
      chapterId: selectedChapterId.value,
      durationMinutes: minutes,
      reflection: reflection.value.trim() || undefined,
    })
    successMsg.value = hasTodayCheckIn.value ? '今日打卡已更新。' : '今日学习打卡成功。'
    await load(false)
  } catch (error) {
    errorMsg.value = errorText(error, '打卡保存失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

function chapterTitle(chapterId: number) {
  return props.chapters.find((item) => item.id === chapterId)?.title ?? `章节 ${chapterId}`
}

function formatDate(value: string) {
  const [year, month, day] = value.split('-')
  return `${year} 年 ${Number(month)} 月 ${Number(day)} 日`
}

function formatDuration(minutes: number) {
  if (minutes < 60) return `${minutes} 分钟`
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return rest ? `${hours} 小时 ${rest} 分钟` : `${hours} 小时`
}

watch(() => props.activeChapterId, (chapterId) => {
  if (chapterId) selectedChapterId.value = chapterId
})
watch(() => props.courseId, () => {
  selectedChapterId.value = props.activeChapterId ?? props.chapters[0]?.id ?? 0
  durationMinutes.value = 30
  reflection.value = ''
  successMsg.value = ''
  void load()
})
onMounted(() => void load())
</script>

<template>
  <section class="check-in-panel" aria-labelledby="check-in-title">
    <header class="panel-head">
      <div>
        <p class="eyebrow">学习 / CHECK IN</p>
        <h2 id="check-in-title">今日学习打卡</h2>
      </div>
      <span v-if="hasTodayCheckIn" class="today-mark">今日已打卡</span>
    </header>
    <p class="intro">记录真实学习过程。同一课程每天仅保留一条记录，再次提交会更新今天的时长、章节与心得。</p>

    <div v-if="loading" class="state" aria-busy="true">打卡数据加载中…</div>
    <template v-else>
      <div v-if="stats" class="stats" aria-label="本课程打卡统计">
        <div><strong>{{ stats.currentStreakDays }}</strong><span>连续打卡 / 天</span></div>
        <div><strong>{{ stats.checkInCount }}</strong><span>累计打卡 / 次</span></div>
        <div><strong class="duration-value">{{ formatDuration(stats.totalDurationMinutes) }}</strong><span>累计学习时长</span></div>
      </div>

      <form class="check-in-form" @submit.prevent="submit">
        <label>
          <span>课程</span>
          <input :value="courseTitle" type="text" readonly aria-readonly="true" />
        </label>
        <label>
          <span>学习章节</span>
          <select v-model.number="selectedChapterId" required :disabled="submitting || !chapters.length">
            <option :value="0" disabled>请选择章节</option>
            <option v-for="chapter in chapters" :key="chapter.id" :value="chapter.id">{{ chapter.title }}</option>
          </select>
        </label>
        <label>
          <span>学习时长（分钟）</span>
          <input v-model.number="durationMinutes" type="number" min="1" max="1440" step="1" required :disabled="submitting" />
        </label>
        <label class="reflection-field">
          <span>学习心得 <small>{{ reflection.length }} / 1000</small></span>
          <textarea v-model="reflection" rows="4" maxlength="1000" :disabled="submitting" placeholder="记录今天掌握的工序、疑问或练习体会（选填）" />
        </label>
        <div class="form-footer">
          <p v-if="hasTodayCheckIn" class="idempotent-tip">再次提交将覆盖今天的打卡内容，不会新增次数。</p>
          <button type="submit" :disabled="submitting || !chapters.length">
            {{ submitting ? '正在保存…' : hasTodayCheckIn ? '更新今日打卡' : '完成今日打卡' }}
          </button>
        </div>
      </form>

      <p v-if="successMsg" class="success" role="status">{{ successMsg }}</p>
    </template>
    <div v-if="errorMsg" class="error" role="alert">
      <span>{{ errorMsg }}</span>
      <button v-if="!submitting" type="button" @click="load()">重新加载</button>
    </div>

    <section v-if="!loading" class="history" aria-labelledby="check-in-history-title">
      <h3 id="check-in-history-title">近期打卡记录 <small>最近 {{ recentRecords.length }} 条</small></h3>
      <ol v-if="recentRecords.length">
        <li v-for="record in recentRecords" :key="record.id">
          <time :datetime="record.checkInDate">{{ formatDate(record.checkInDate) }}</time>
          <div>
            <strong>{{ chapterTitle(record.chapterId) }}</strong>
            <span>{{ formatDuration(record.durationMinutes) }}</span>
            <p v-if="record.reflection">{{ record.reflection }}</p>
            <p v-else class="no-reflection">本次未填写学习心得</p>
          </div>
        </li>
      </ol>
      <div v-else class="empty">还没有本课程的打卡记录，从今天的学习开始吧。</div>
    </section>
  </section>
</template>

<style scoped>
.check-in-panel {
  padding-top: clamp(28px, 4vw, 40px);
  border-top: 1px solid var(--hair);
}

.panel-head {
  display: flex;
  align-items: flex-end;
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

.today-mark {
  color: #52745c;
  font-size: 11px;
  letter-spacing: 0.08em;
}

.intro {
  max-width: 66ch;
  margin: 12px 0 24px;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.85;
}

.stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-bottom: 28px;
  border-block: 1px solid var(--hair);
}

.stats > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
  padding: 18px 20px;
  border-left: 1px solid var(--hair);
}

.stats > div:first-child {
  padding-left: 0;
  border-left: 0;
}

.stats strong {
  font-family: var(--serif);
  font-size: 28px;
  font-weight: 600;
  line-height: 1.2;
}

.stats .duration-value {
  font-family: var(--sans);
  font-size: 18px;
  line-height: 1.85;
}

.stats span {
  color: var(--ink-3);
  font-size: 10px;
  letter-spacing: 0.08em;
}

.check-in-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px 24px;
}

.check-in-form label {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 7px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.check-in-form label:first-child {
  grid-column: 1 / -1;
}

.check-in-form label > span {
  display: flex;
  justify-content: space-between;
}

.check-in-form small {
  color: var(--ink-3);
  font-size: 10px;
  letter-spacing: 0;
}

input,
select,
textarea {
  width: 100%;
  padding: 9px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  outline-offset: 3px;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
  letter-spacing: 0;
}

input[readonly] {
  color: var(--ink-3);
}

textarea {
  padding: 10px;
  border: 1px solid var(--hair);
  line-height: 1.75;
  resize: vertical;
}

.reflection-field,
.form-footer {
  grid-column: 1 / -1;
}

.form-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.idempotent-tip {
  margin: 0;
  color: var(--ink-3);
  font-size: 11px;
}

.form-footer button,
.error button {
  flex-shrink: 0;
  min-height: 38px;
  padding: 0 20px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
}

.form-footer button:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.error,
.success {
  margin: 16px 0 0;
  padding-left: 12px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12px;
  line-height: 1.8;
}

.error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.error button {
  min-height: auto;
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: transparent;
  color: inherit;
}

.success {
  border-left-color: #52745c;
  color: #52745c;
}

.history {
  margin-top: 30px;
}

.history h3 {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.history h3 small {
  margin-left: 8px;
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 10px;
  font-weight: 400;
}

.history ol {
  margin: 0;
  padding: 0;
  list-style: none;
}

.history li {
  display: grid;
  grid-template-columns: 130px minmax(0, 1fr);
  gap: 18px;
  padding: 16px 0;
  border-top: 1px solid var(--hair);
}

.history time {
  color: var(--gold-deep);
  font-size: 11px;
}

.history strong {
  font-size: 13px;
  font-weight: 500;
}

.history li div > span {
  margin-left: 12px;
  color: var(--ink-3);
  font-size: 11px;
}

.history li p {
  margin: 7px 0 0;
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.75;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.history li p.no-reflection {
  color: var(--ink-3);
}

.state,
.empty {
  padding: 28px 0;
  color: var(--ink-3);
  font-size: 12px;
  text-align: center;
}

@media (max-width: 640px) {
  .stats > div {
    padding: 14px 10px;
  }

  .stats strong {
    font-size: 24px;
  }

  .stats .duration-value {
    font-size: 14px;
  }

  .check-in-form {
    grid-template-columns: 1fr;
  }

  .check-in-form label:first-child,
  .reflection-field,
  .form-footer {
    grid-column: auto;
  }

  .form-footer {
    align-items: flex-start;
    flex-direction: column;
  }

  .history li {
    grid-template-columns: 1fr;
    gap: 6px;
  }
}
</style>
