<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  fetchAiWorkComparison,
  fetchMyTasks,
  fetchProtectedObjectUrl,
  type AiComparisonDimension,
  type AiTask,
  type AiWorkComparisonScores,
  type AiWorkComparisonVO,
  type ReviewResult,
} from '@/api/ai'
import { fetchMyWorks, type Work } from '@/api/work'
import { aiErrorMessage } from './useAiTask'

const emit = defineEmits<{ 'start-review': [] }>()

type ScoreKey = keyof AiWorkComparisonScores
const scoreRows: Array<{ key: ScoreKey; label: string; max: number }> = [
  { key: 'composition', label: '构图', max: 25 },
  { key: 'linework', label: '线条 / 刀法', max: 25 },
  { key: 'craft', label: '工艺特征', max: 30 },
  { key: 'completeness', label: '完成度', max: 20 },
  { key: 'totalScore', label: '总分', max: 100 },
]
const dimensionLabels: Record<AiComparisonDimension, string> = {
  composition: '构图',
  linework: '线条 / 刀法',
  craft: '工艺特征',
  completeness: '完成度',
}

const works = ref<Work[]>([])
const tasks = ref<AiTask<ReviewResult>[]>([])
const baseWorkId = ref<number | null>(null)
const targetWorkId = ref<number | null>(null)
const comparison = ref<AiWorkComparisonVO | null>(null)
const imageUrls = ref<Record<number, string>>({})
const loading = ref(false)
const comparing = ref(false)
const loadError = ref('')
const compareError = ref('')
const loadedImageIds = new Set<number>()
const pendingImageIds = new Set<number>()

const successfulTasks = computed(() => {
  const result = new Map<number, AiTask<ReviewResult>>()
  for (const task of tasks.value) {
    if (task.status !== 'SUCCESS' || task.workId == null || !task.result) continue
    const previous = result.get(task.workId)
    if (!previous || task.id > previous.id) result.set(task.workId, task)
  }
  return result
})
const successfulWorks = computed(() => works.value.filter(work => successfulTasks.value.has(work.id)))
const baseWork = computed(() => works.value.find(work => work.id === baseWorkId.value) ?? null)
const targetWork = computed(() => works.value.find(work => work.id === targetWorkId.value) ?? null)
const sameWork = computed(() => baseWorkId.value != null && baseWorkId.value === targetWorkId.value)
const missingReviewWorks = computed(() => [baseWork.value, targetWork.value].filter((work): work is Work => (
  Boolean(work && !successfulTasks.value.has(work.id))
)))
const canCompare = computed(() => Boolean(
  baseWorkId.value != null && targetWorkId.value != null && !sameWork.value && !loading.value && !comparing.value,
))
const totalDelta = computed(() => comparison.value?.delta.totalScore ?? 0)
const improvedDetails = computed(() => comparison.value?.improvedDimensions.map(key => ({
  key,
  label: dimensionLabels[key] || key,
  delta: comparison.value?.delta[key] ?? 0,
})) ?? [])
const regressedDetails = computed(() => comparison.value?.regressedDimensions.map(key => ({
  key,
  label: dimensionLabels[key] || key,
  delta: comparison.value?.delta[key] ?? 0,
})) ?? [])

function formatDate(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString('zh-CN')
}

function formatDelta(value: number) {
  return value > 0 ? `+${value}` : String(value)
}

function deltaClass(value: number) {
  return value > 0 ? 'positive' : value < 0 ? 'negative' : 'neutral'
}

function workOptionLabel(work: Work) {
  const task = successfulTasks.value.get(work.id)
  return `${work.title} · ${task ? `AI ${task.result?.score ?? '—'} 分` : '暂无成功 AI 点评'}`
}

function taskStatus(workId: number) {
  if (successfulTasks.value.has(workId)) return '已有成功 AI 点评'
  const latest = tasks.value.filter(task => task.workId === workId).sort((a, b) => b.id - a.id)[0]
  if (!latest) return '尚未发起 AI 点评'
  if (latest.status === 'PENDING' || latest.status === 'RUNNING') return 'AI 点评进行中'
  if (latest.status === 'FAILED') return '最近一次 AI 点评失败'
  if (latest.status === 'CANCELED') return '最近一次 AI 点评已取消'
  return '暂无成功 AI 点评'
}

function clearImages() {
  Object.values(imageUrls.value).forEach(url => url && URL.revokeObjectURL(url))
  imageUrls.value = {}
  loadedImageIds.clear()
  pendingImageIds.clear()
}

async function ensureImage(workId: number | null) {
  if (workId == null || loadedImageIds.has(workId) || pendingImageIds.has(workId)) return
  const work = works.value.find(item => item.id === workId)
  if (!work?.imageUrl) {
    imageUrls.value[workId] = ''
    loadedImageIds.add(workId)
    return
  }
  pendingImageIds.add(workId)
  try {
    imageUrls.value[workId] = await fetchProtectedObjectUrl(work.imageUrl)
  } catch {
    imageUrls.value[workId] = ''
  } finally {
    pendingImageIds.delete(workId)
    loadedImageIds.add(workId)
  }
}

function selectionChanged() {
  comparison.value = null
  compareError.value = ''
  void ensureImage(baseWorkId.value)
  void ensureImage(targetWorkId.value)
}

function initialiseSelection() {
  if (!works.value.some(work => work.id === baseWorkId.value)) {
    baseWorkId.value = successfulWorks.value[0]?.id ?? works.value[0]?.id ?? null
  }
  if (!works.value.some(work => work.id === targetWorkId.value) || targetWorkId.value === baseWorkId.value) {
    targetWorkId.value = successfulWorks.value.find(work => work.id !== baseWorkId.value)?.id
      ?? works.value.find(work => work.id !== baseWorkId.value)?.id
      ?? null
  }
  selectionChanged()
}

async function load() {
  if (loading.value || comparing.value) return
  loading.value = true
  loadError.value = ''
  compareError.value = ''
  comparison.value = null
  try {
    const [workPage, taskPage] = await Promise.all([
      fetchMyWorks({ page: 1, size: 100 }),
      fetchMyTasks<ReviewResult>({ page: 1, size: 100, taskType: 'REVIEW' }),
    ])
    works.value = workPage.records
    tasks.value = taskPage.records
    clearImages()
    initialiseSelection()
  } catch (error) {
    works.value = []
    tasks.value = []
    baseWorkId.value = null
    targetWorkId.value = null
    clearImages()
    loadError.value = aiErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function compare() {
  if (!canCompare.value || baseWorkId.value == null || targetWorkId.value == null) return
  if (missingReviewWorks.value.length) {
    const titles = missingReviewWorks.value.map(work => `《${work.title}》`).join('、')
    compareError.value = `${titles} 暂无成功的 AI 点评。请先完成点评，再刷新本页后对比。`
    return
  }

  comparing.value = true
  compareError.value = ''
  comparison.value = null
  try {
    comparison.value = await fetchAiWorkComparison(baseWorkId.value, targetWorkId.value)
    await Promise.all([
      ensureImage(comparison.value.base.workId),
      ensureImage(comparison.value.target.workId),
    ])
  } catch (error) {
    compareError.value = aiErrorMessage(error)
  } finally {
    comparing.value = false
  }
}

onMounted(load)
onUnmounted(clearImages)
</script>

<template>
  <section class="comparison-panel" aria-labelledby="comparison-title">
    <header class="comparison-head">
      <div>
        <p class="eyebrow">同一账号 / 最近一次成功 AI 点评</p>
        <h2 id="comparison-title">作品版本对比</h2>
        <p>选择两个不同作品，对比服务端保存的四维评分与总分。所有差值均为“对比版 − 基准版”，不生成接口之外的分析。</p>
      </div>
      <button class="cy-btn refresh" type="button" :disabled="loading || comparing" @click="load">
        {{ loading ? '刷新中…' : '刷新作品与任务' }}
      </button>
    </header>

    <div v-if="loadError" class="comparison-error" role="alert">
      <span>{{ loadError }}</span>
      <button type="button" :disabled="loading" @click="load">重新加载</button>
    </div>

    <div v-if="loading" class="comparison-state" aria-live="polite">
      <span class="loading-line" /><span class="loading-line short" />
      <p>正在读取我的作品与 AI 点评任务…</p>
    </div>
    <div v-else-if="loadError" class="comparison-state">
      <p>作品或 AI 任务暂不可用，请根据上方错误提示重试。</p>
    </div>
    <div v-else-if="!works.length" class="comparison-state">
      <h3>还没有可对比的作品</h3>
      <p>先在“AI 点评”中上传练习作品并完成一次真实点评；至少两个不同作品都有成功点评后才能对比。</p>
      <button class="cy-btn-solid" type="button" @click="emit('start-review')">去完成 AI 点评</button>
    </div>

    <template v-else>
      <div class="selector-area">
        <div class="selectors">
          <label>
            <span>基准版 <small>BASE</small></span>
            <select v-model="baseWorkId" :disabled="comparing" @change="selectionChanged">
              <option :value="null" disabled>请选择基准作品</option>
              <option v-for="work in works" :key="work.id" :value="work.id" :disabled="work.id === targetWorkId">
                {{ workOptionLabel(work) }}
              </option>
            </select>
          </label>
          <span class="versus" aria-hidden="true">VS</span>
          <label>
            <span>对比版 <small>TARGET</small></span>
            <select v-model="targetWorkId" :disabled="comparing" @change="selectionChanged">
              <option :value="null" disabled>请选择对比作品</option>
              <option v-for="work in works" :key="work.id" :value="work.id" :disabled="work.id === baseWorkId">
                {{ workOptionLabel(work) }}
              </option>
            </select>
          </label>
        </div>

        <p v-if="works.length < 2" class="selection-note warning">当前只有 1 个作品，至少需要再上传并完成另 1 个作品的 AI 点评。</p>
        <p v-else-if="sameWork" class="selection-note warning">请选择两个不同的作品版本。</p>
        <div v-else-if="missingReviewWorks.length" class="selection-note warning">
          <p>当前选择中，{{ missingReviewWorks.map(work => `《${work.title}》`).join('、') }}没有成功的 AI 点评，暂不能形成真实对比。</p>
          <button type="button" @click="emit('start-review')">先去完成 AI 点评 →</button>
        </div>
        <p v-else-if="successfulWorks.length < 2" class="selection-note warning">目前成功 AI 点评的作品不足 2 个，可查看下方所选作品的任务状态并完成点评。</p>

        <div class="selected-versions">
          <article v-for="work in [baseWork, targetWork]" :key="work?.id ?? 'empty'" class="selected-work">
            <template v-if="work">
              <img v-if="imageUrls[work.id]" :src="imageUrls[work.id]" :alt="work.title" />
              <div v-else class="image-fallback">作品图片暂不可读</div>
              <div>
                <span class="version-label">{{ work.id === baseWorkId ? '基准版' : '对比版' }}</span>
                <h3>{{ work.title }}</h3>
                <p>作品 #{{ work.id }} · {{ taskStatus(work.id) }}</p>
                <p v-if="successfulTasks.get(work.id)">最近成功任务 #{{ successfulTasks.get(work.id)?.id }} · {{ formatDate(successfulTasks.get(work.id)?.finishedAt) }}</p>
              </div>
            </template>
            <p v-else class="work-unselected">请选择一个作品版本</p>
          </article>
        </div>

        <button class="cy-btn-solid compare-button" type="button" :disabled="!canCompare" @click="compare">
          {{ comparing ? '正在读取真实对比…' : '开始版本对比' }}
        </button>
      </div>

      <div v-if="compareError" class="comparison-error" role="alert">
        <span>{{ compareError }}</span>
        <button v-if="missingReviewWorks.length" type="button" @click="emit('start-review')">去完成 AI 点评</button>
      </div>

      <div v-if="comparing" class="comparison-state compact" aria-live="polite">正在获取两版最近一次成功 AI 点评…</div>
      <p v-else-if="!comparison && !compareError" class="result-placeholder">确认两个版本后点击“开始版本对比”，这里会展示真实分数、差值与提升/回落维度。</p>

      <section v-if="comparison" class="comparison-result" aria-live="polite" aria-label="AI 点评版本对比结果">
        <div class="result-heading">
          <div><p class="eyebrow">COMPARISON RESULT</p><h2>对比结果</h2></div>
          <p>总分变化 <strong :class="deltaClass(totalDelta)">{{ formatDelta(totalDelta) }}</strong><span> / 100</span></p>
        </div>

        <div class="result-versions">
          <article v-for="(version, index) in [comparison.base, comparison.target]" :key="version.workId">
            <img v-if="imageUrls[version.workId]" :src="imageUrls[version.workId]" :alt="version.workTitle" />
            <div v-else class="image-fallback">作品图片暂不可读</div>
            <div>
              <span class="version-label">{{ index === 0 ? '基准版' : '对比版' }}</span>
              <h3>{{ version.workTitle }}</h3>
              <strong class="version-score">{{ version.scores.totalScore }}<small> / 100</small></strong>
              <p>AI 任务 #{{ version.taskId }} · 完成于 {{ formatDate(version.finishedAt) }}</p>
            </div>
          </article>
        </div>

        <div class="score-table-wrap">
          <table>
            <thead><tr><th scope="col">评分维度</th><th scope="col">基准版</th><th scope="col">对比版</th><th scope="col">差值</th></tr></thead>
            <tbody>
              <tr v-for="row in scoreRows" :key="row.key" :class="{ total: row.key === 'totalScore' }">
                <th scope="row">{{ row.label }} <small>/ {{ row.max }}</small></th>
                <td>{{ comparison.base.scores[row.key] }}</td>
                <td>{{ comparison.target.scores[row.key] }}</td>
                <td :class="deltaClass(comparison.delta[row.key])">{{ formatDelta(comparison.delta[row.key]) }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="dimension-insights">
          <article>
            <h3>目标版提升维度</h3>
            <ul v-if="improvedDetails.length" class="dimension-list improved">
              <li v-for="item in improvedDetails" :key="item.key"><span>{{ item.label }}</span><strong>+{{ item.delta }}</strong></li>
            </ul>
            <p v-else>本次对比没有评分提升的维度。</p>
          </article>
          <article>
            <h3>目标版回落维度 / 复盘建议</h3>
            <ul v-if="regressedDetails.length" class="dimension-list regressed">
              <li v-for="item in regressedDetails" :key="item.key"><span>{{ item.label }}</span><strong>{{ item.delta }}</strong></li>
            </ul>
            <p v-if="regressedDetails.length">建议优先复盘以上回落维度；具体修改方法以对应作品原始 AI 点评中的建议为准。</p>
            <p v-else>本次对比没有评分回落的维度。</p>
            <p v-if="!improvedDetails.length && !regressedDetails.length">四个维度均保持不变，可结合两次原始 AI 点评继续检查作品细节。</p>
          </article>
        </div>
        <p class="source-note">数据来自后端最近成功任务 #{{ comparison.base.taskId }} 与 #{{ comparison.target.taskId }}；提升和回落维度均为接口实际返回结果。</p>
      </section>
    </template>
  </section>
</template>

<style scoped>
.comparison-panel { min-width: 0; }
.comparison-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; padding-bottom: 22px; border-bottom: 1px solid var(--hair); }
.eyebrow { margin: 0 0 7px; color: var(--gold-deep); font-size: 10px; letter-spacing: .18em; }
.comparison-head h2, .result-heading h2 { margin: 0; font-family: var(--serif); font-size: 23px; font-weight: 600; }
.comparison-head p:last-child { max-width: 760px; margin: 10px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.85; }
.refresh { flex: none; height: auto; padding: 0 0 3px; border: 0; border-bottom: 1px solid var(--hair); background: none; color: var(--ink-3); font-size: 11px; }
.comparison-error { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-top: 16px; padding: 11px 14px; border: 1px solid var(--hair); border-left: 2px solid var(--cinnabar); color: var(--cinnabar); font-size: 12px; line-height: 1.7; }
.comparison-error button, .selection-note button { flex: none; padding: 0; border: 0; border-bottom: 1px solid currentColor; background: none; color: inherit; cursor: pointer; font: inherit; }
.comparison-state { display: grid; min-height: 300px; place-content: center; justify-items: center; gap: 12px; padding: 40px 20px; color: var(--ink-3); text-align: center; }
.comparison-state.compact { min-height: 120px; }
.comparison-state h3 { margin: 0; color: var(--ink); font-family: var(--serif); font-size: 20px; }
.comparison-state p { max-width: 580px; margin: 0; font-size: 12px; line-height: 1.8; }
.comparison-state .cy-btn-solid { margin-top: 10px; padding: 10px 22px; }
.loading-line { display: block; width: 260px; height: 2px; background: linear-gradient(90deg, var(--line-soft), var(--gold), var(--line-soft)); background-size: 200%; animation: loading-move 1.2s infinite; }
.loading-line.short { width: 180px; }
.selector-area { padding-top: 26px; }
.selectors { display: grid; grid-template-columns: minmax(0, 1fr) 42px minmax(0, 1fr); align-items: end; gap: 18px; }
.selectors label > span { display: flex; align-items: baseline; justify-content: space-between; color: var(--ink-2); font-family: var(--serif); font-size: 16px; }
.selectors label > span small { color: var(--gold-deep); font-family: var(--sans); font-size: 9px; letter-spacing: .18em; }
.selectors select { width: 100%; min-height: 42px; margin-top: 8px; padding-right: 22px; appearance: none; background-image: linear-gradient(45deg, transparent 50%, var(--ink-3) 50%), linear-gradient(135deg, var(--ink-3) 50%, transparent 50%); background-position: calc(100% - 10px) 50%, calc(100% - 5px) 50%; background-size: 5px 5px; background-repeat: no-repeat; }
.versus { align-self: end; padding-bottom: 11px; color: var(--gold); font-family: var(--serif); font-size: 14px; text-align: center; }
.selection-note { margin: 16px 0 0; padding-left: 12px; border-left: 1px solid var(--hair); color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.selection-note.warning { border-left-color: var(--gold); }
.selection-note p { margin: 0 0 5px; }
.selection-note button { color: var(--gold-deep); }
.selected-versions { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; margin-top: 24px; }
.selected-work { display: grid; grid-template-columns: 104px minmax(0, 1fr); align-items: center; gap: 16px; min-width: 0; padding: 16px 0; border-block: 1px solid var(--hair); }
.selected-work + .selected-work { border-left: 0; }
.selected-work img, .image-fallback { width: 104px; height: 104px; border: 1px solid var(--hair); border-radius: 2px; object-fit: cover; }
.image-fallback { display: grid; place-items: center; padding: 8px; background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px); color: var(--ink-3); font-size: 10px; text-align: center; }
.version-label { color: var(--gold-deep); font-size: 10px; letter-spacing: .14em; }
.selected-work h3, .result-versions h3 { margin: 5px 0; overflow-wrap: anywhere; font-family: var(--serif); font-size: 18px; font-weight: 600; }
.selected-work p, .result-versions p { margin: 4px 0 0; color: var(--ink-3); font-size: 10.5px; line-height: 1.6; }
.work-unselected { grid-column: 1 / -1; color: var(--ink-3); font-size: 12px; text-align: center; }
.compare-button { width: 100%; min-height: 44px; margin-top: 20px; }
.result-placeholder { display: grid; min-height: 120px; place-items: center; margin: 26px 0 0; padding: 24px; border-top: 1px solid var(--hair); color: var(--ink-3); font-size: 12px; line-height: 1.8; text-align: center; }
.comparison-result { margin-top: 32px; padding-top: 26px; border-top: 1px solid var(--hair); animation: result-enter .24s ease-out; }
.result-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
.result-heading > p { margin: 0; color: var(--ink-3); font-size: 11px; }
.result-heading > p strong { margin-left: 8px; font-family: var(--serif); font-size: 38px; font-weight: 600; }
.result-heading > p span { margin-left: 4px; }
.result-versions { display: grid; grid-template-columns: 1fr 1fr; gap: 0; margin-top: 22px; border-block: 1px solid var(--hair); }
.result-versions article { display: grid; grid-template-columns: 120px minmax(0, 1fr); align-items: center; gap: 20px; min-width: 0; padding: 20px 24px 20px 0; }
.result-versions article + article { padding-right: 0; padding-left: 24px; border-left: 1px solid var(--hair); }
.result-versions img, .result-versions .image-fallback { width: 120px; height: 120px; }
.version-score { display: block; margin-top: 8px; color: var(--cinnabar); font-family: var(--serif); font-size: 32px; font-weight: 600; line-height: 1; }
.version-score small { color: var(--ink-3); font-family: var(--sans); font-size: 10px; font-weight: 400; }
.score-table-wrap { margin-top: 24px; overflow-x: auto; }
table { width: 100%; min-width: 480px; border-collapse: collapse; font-size: 12px; }
th, td { padding: 13px 16px; border-bottom: 1px solid var(--hair); text-align: right; }
th:first-child { text-align: left; }
thead th { color: var(--ink-3); font-size: 10px; font-weight: 500; letter-spacing: .12em; }
tbody th { color: var(--ink-2); font-weight: 500; }
tbody th small { color: var(--ink-3); font-size: 10px; font-weight: 400; }
tbody td { min-width: 90px; font-family: var(--serif); font-size: 18px; }
tr.total th, tr.total td { border-bottom-color: var(--gold); font-weight: 600; }
.positive { color: #567f63 !important; }
.negative { color: var(--cinnabar) !important; }
.neutral { color: var(--ink-3) !important; }
.dimension-insights { display: grid; grid-template-columns: 1fr 1fr; gap: 32px; margin-top: 28px; }
.dimension-insights article + article { padding-left: 32px; border-left: 1px solid var(--hair); }
.dimension-insights h3 { margin: 0 0 12px; font-family: var(--serif); font-size: 17px; }
.dimension-insights p { margin: 10px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.dimension-list { margin: 0; padding: 0; list-style: none; }
.dimension-list li { display: flex; justify-content: space-between; gap: 12px; padding: 8px 0; border-bottom: 1px solid var(--hair); font-size: 12px; }
.dimension-list strong { font-family: var(--serif); font-size: 17px; }
.dimension-list.improved strong { color: #567f63; }
.dimension-list.regressed strong { color: var(--cinnabar); }
.source-note { margin: 24px 0 0; padding-top: 14px; border-top: 1px solid var(--hair); color: var(--ink-3); font-size: 10.5px; line-height: 1.7; }
button:disabled { cursor: not-allowed; opacity: .55; }
@keyframes loading-move { to { background-position: -200% 0; } }
@keyframes result-enter { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 760px) {
  .selected-versions, .result-versions, .dimension-insights { grid-template-columns: 1fr; }
  .selected-versions { gap: 0; }
  .result-versions article + article { padding-left: 0; border-top: 1px solid var(--hair); border-left: 0; }
  .dimension-insights { gap: 22px; }
  .dimension-insights article + article { padding-top: 22px; padding-left: 0; border-top: 1px solid var(--hair); border-left: 0; }
}
@media (max-width: 600px) {
  .comparison-head { flex-direction: column; gap: 12px; }
  .selectors { grid-template-columns: 1fr; gap: 12px; }
  .versus { padding: 0; line-height: 1; }
  .selected-work { grid-template-columns: 84px minmax(0, 1fr); }
  .selected-work img, .selected-work .image-fallback { width: 84px; height: 84px; }
  .result-heading { align-items: flex-start; }
  .result-heading > p strong { display: block; margin-left: 0; text-align: right; }
  .result-versions article { grid-template-columns: 92px minmax(0, 1fr); gap: 16px; padding-block: 16px; }
  .result-versions img, .result-versions .image-fallback { width: 92px; height: 92px; }
  .comparison-error { align-items: flex-start; flex-direction: column; }
}
@media (prefers-reduced-motion: reduce) {
  .loading-line, .comparison-result { animation: none; }
}
</style>
