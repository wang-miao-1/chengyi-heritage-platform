<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import {
  fetchMasterReviewWorks,
  fetchMyMasterReviews,
  saveMasterWorkReview,
  type MasterReviewWork,
  type MasterWorkReview,
  type MasterWorkReviewPayload,
} from '@/api/master-review'
import { fetchProtectedObjectUrl } from '@/api/ai'

type Mode = 'pending' | 'mine'
type ScoreKey = 'craftsmanshipScore' | 'culturalExpressionScore' | 'creativityScore' | 'completenessScore'
type ReviewForm = Record<ScoreKey, number | null> & { comment: string }

const scoreFields: Array<{ key: ScoreKey; label: string; hint: string }> = [
  { key: 'craftsmanshipScore', label: '工艺规范', hint: '工序、技法与工艺准确性' },
  { key: 'culturalExpressionScore', label: '文化表达', hint: '文化内涵与门类特征表达' },
  { key: 'creativityScore', label: '创意表现', hint: '构思、创新与个人表达' },
  { key: 'completenessScore', label: '完成度', hint: '整体完成质量与细节处理' },
]

const mode = ref<Mode>('pending')
const works = ref<MasterReviewWork[]>([])
const reviews = ref<MasterWorkReview[]>([])
const selectedWorkId = ref<number | null>(null)
const imageUrls = ref<Record<number, string>>({})
const loading = ref(false)
const saving = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const form = reactive<ReviewForm>({
  craftsmanshipScore: 80,
  culturalExpressionScore: 80,
  creativityScore: 80,
  completenessScore: 80,
  comment: '',
})

const selectedPending = computed(() => mode.value === 'pending'
  ? works.value.find(item => item.workId === selectedWorkId.value) ?? null
  : null)
const selectedReview = computed(() => mode.value === 'mine'
  ? reviews.value.find(item => item.workId === selectedWorkId.value) ?? null
  : null)
const hasSelection = computed(() => Boolean(selectedPending.value || selectedReview.value))
const selectedTitle = computed(() => selectedPending.value?.title || selectedReview.value?.workTitle || '作品信息不可用')
const selectedImage = computed(() => {
  const id = selectedPending.value?.workId ?? selectedReview.value?.workId
  return id == null ? '' : imageUrls.value[id] || ''
})
const previewTotal = computed(() => {
  let sum = 0
  for (const field of scoreFields) {
    const value = form[field.key]
    if (!isValidScore(value)) return null
    sum += value
  }
  return Math.round(sum / scoreFields.length)
})

function isValidScore(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0 && value <= 100
}

function resolveError(error: unknown) {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { message?: string } | undefined
    if (error.response?.status === 403) return data?.message || '仅传承人可复核作品，请切换传承人账号'
    return data?.message || (!error.response ? '无法连接作品复核服务，请检查网络后重试' : '操作失败，请稍后重试')
  }
  return error instanceof Error ? error.message : '操作失败，请稍后重试'
}

function formatDate(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString('zh-CN')
}

function resetForm() {
  for (const field of scoreFields) form[field.key] = 80
  form.comment = ''
}

function fillForm(item: MasterWorkReview) {
  for (const field of scoreFields) form[field.key] = item[field.key]
  form.comment = item.comment || ''
}

function selectPending(item: MasterReviewWork) {
  if (saving.value) return
  selectedWorkId.value = item.workId
  resetForm()
  errorMsg.value = ''
  successMsg.value = ''
}

function selectReview(item: MasterWorkReview) {
  if (saving.value) return
  selectedWorkId.value = item.workId
  fillForm(item)
  errorMsg.value = ''
  successMsg.value = ''
}

function switchMode(next: Mode) {
  if (saving.value || mode.value === next) return
  mode.value = next
  selectedWorkId.value = null
  resetForm()
  errorMsg.value = ''
  successMsg.value = ''
  if (next === 'pending' && works.value[0]) selectPending(works.value[0])
  if (next === 'mine' && reviews.value[0]) selectReview(reviews.value[0])
}

async function loadImages(entries: Array<{ id: number; url: string | null }>) {
  Object.values(imageUrls.value).forEach(url => url && URL.revokeObjectURL(url))
  imageUrls.value = {}
  const unique = new Map<number, string>()
  entries.forEach(entry => { if (entry.url && !unique.has(entry.id)) unique.set(entry.id, entry.url) })
  await Promise.all(Array.from(unique, async ([id, url]) => {
    try {
      imageUrls.value[id] = await fetchProtectedObjectUrl(url)
    } catch {
      imageUrls.value[id] = ''
    }
  }))
}

async function load() {
  if (loading.value || saving.value) return
  loading.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const [pending, mine] = await Promise.all([fetchMasterReviewWorks(), fetchMyMasterReviews()])
    works.value = pending
    reviews.value = mine
    await loadImages([
      ...pending.map(item => ({ id: item.workId, url: item.imageUrl })),
      ...mine.map(item => ({ id: item.workId, url: item.workImageUrl })),
    ])
    selectedWorkId.value = null
    if (mode.value === 'pending' && pending[0]) selectPending(pending[0])
    else if (mode.value === 'mine' && mine[0]) selectReview(mine[0])
  } catch (error) {
    works.value = []
    reviews.value = []
    selectedWorkId.value = null
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (saving.value || selectedWorkId.value == null) return
  const invalid = scoreFields.find(field => !isValidScore(form[field.key]))
  const comment = form.comment.trim()
  if (invalid) {
    errorMsg.value = `请为“${invalid.label}”填写 0-100 的整数评分`
    return
  }
  if (!comment) {
    errorMsg.value = '请填写复核意见'
    return
  }
  if (comment.length > 2000) {
    errorMsg.value = '复核意见最多 2000 字符'
    return
  }

  const workId = selectedWorkId.value
  const creating = mode.value === 'pending'
  const payload: MasterWorkReviewPayload = {
    craftsmanshipScore: Number(form.craftsmanshipScore),
    culturalExpressionScore: Number(form.culturalExpressionScore),
    creativityScore: Number(form.creativityScore),
    completenessScore: Number(form.completenessScore),
    comment,
  }
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const saved = await saveMasterWorkReview(workId, payload)
    reviews.value = [saved, ...reviews.value.filter(item => item.workId !== saved.workId)]
    works.value = works.value.filter(item => item.workId !== saved.workId)
    mode.value = 'mine'
    selectedWorkId.value = saved.workId
    fillForm(saved)
    successMsg.value = creating
      ? `已提交对《${saved.workTitle || selectedTitle.value}》的复核，可在“我的复核记录”中继续更新`
      : `已更新对《${saved.workTitle || selectedTitle.value}》的复核`
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    saving.value = false
  }
}

onMounted(load)
onUnmounted(() => Object.values(imageUrls.value).forEach(url => url && URL.revokeObjectURL(url)))
</script>

<template>
  <section class="master-review" aria-labelledby="master-work-review-title">
    <header class="review-head">
      <div>
        <p class="eyebrow">已公开作品 / 人工四维评价</p>
        <h2 id="master-work-review-title">作品复核</h2>
        <p>面向已审核公开的作品，从工艺规范、文化表达、创意表现和完成度独立复核。这里不同于“学员练习点评”的课程指导，也不替代 AI 自动点评。</p>
      </div>
      <button class="cy-btn refresh" type="button" :disabled="loading || saving" @click="load">
        {{ loading ? '加载中…' : '刷新' }}
      </button>
    </header>

    <div v-if="errorMsg" class="message error" role="alert">
      <span>{{ errorMsg }}</span>
      <button v-if="!saving" type="button" @click="load">重试</button>
    </div>
    <p v-if="successMsg" class="message success" role="status">{{ successMsg }}</p>

    <nav class="review-switch" aria-label="复核列表切换">
      <button type="button" :class="{ active: mode === 'pending' }" :disabled="saving" @click="switchMode('pending')">
        待复核作品 <span>{{ works.length }}</span>
      </button>
      <button type="button" :class="{ active: mode === 'mine' }" :disabled="saving" @click="switchMode('mine')">
        我的复核记录 <span>{{ reviews.length }}</span>
      </button>
    </nav>

    <div v-if="loading" class="empty" aria-live="polite">正在读取待复核作品与我的复核记录…</div>
    <div v-else-if="errorMsg && !works.length && !reviews.length" class="empty">复核数据暂不可用，请根据上方提示处理后重试。</div>
    <div v-else-if="mode === 'pending' && !works.length" class="empty">
      暂无待复核作品。已公开且尚未由您复核的作品会出现在这里。
    </div>
    <div v-else-if="mode === 'mine' && !reviews.length" class="empty">
      暂无复核记录。可切换到“待复核作品”完成第一份四维复核。
    </div>

    <div v-else class="review-layout">
      <aside class="work-list" :aria-label="mode === 'pending' ? '待复核作品列表' : '我的复核记录列表'">
        <template v-if="mode === 'pending'">
          <button
            v-for="item in works"
            :key="item.workId"
            type="button"
            class="work-choice"
            :class="{ selected: selectedWorkId === item.workId }"
            :aria-pressed="selectedWorkId === item.workId"
            :disabled="saving"
            @click="selectPending(item)"
          >
            <img v-if="imageUrls[item.workId]" :src="imageUrls[item.workId]" :alt="item.title" loading="lazy" />
            <span v-else class="image-fallback">作品图片<br />暂不可读</span>
            <span class="choice-info">
              <strong>{{ item.title }}</strong>
              <small>{{ item.ownerNickname || `用户 ${item.ownerId}` }}</small>
              <time>{{ formatDate(item.createdAt) }}</time>
            </span>
          </button>
        </template>
        <template v-else>
          <button
            v-for="item in reviews"
            :key="item.id"
            type="button"
            class="work-choice"
            :class="{ selected: selectedWorkId === item.workId }"
            :aria-pressed="selectedWorkId === item.workId"
            :disabled="saving"
            @click="selectReview(item)"
          >
            <img v-if="imageUrls[item.workId]" :src="imageUrls[item.workId]" :alt="item.workTitle || '已复核作品'" loading="lazy" />
            <span v-else class="image-fallback">作品图片<br />暂不可读</span>
            <span class="choice-info">
              <strong>{{ item.workTitle || `作品 #${item.workId}` }}</strong>
              <small>综合 {{ item.totalScore }} / 100</small>
              <time>更新于 {{ formatDate(item.updatedAt) }}</time>
            </span>
          </button>
        </template>
      </aside>

      <section v-if="hasSelection" class="review-editor" aria-label="作品四维复核表单">
        <div class="work-detail">
          <img v-if="selectedImage" :src="selectedImage" :alt="selectedTitle" />
          <div v-else class="detail-image-fallback">作品图片暂不可读</div>
          <div class="work-copy">
            <p class="work-kind">{{ mode === 'pending' ? '待复核 · 已公开' : '我的复核 · 可更新' }}</p>
            <h3>{{ selectedTitle }}</h3>
            <template v-if="selectedPending">
              <p class="meta">作者：{{ selectedPending.ownerNickname || `用户 ${selectedPending.ownerId}` }} · 发布于 {{ formatDate(selectedPending.createdAt) }}</p>
              <div v-if="selectedPending.description" class="work-text"><strong>作品说明</strong><p>{{ selectedPending.description }}</p></div>
              <div v-if="selectedPending.craftStory" class="work-text"><strong>工艺故事</strong><p>{{ selectedPending.craftStory }}</p></div>
              <p v-if="!selectedPending.description && !selectedPending.craftStory" class="meta">作者未填写作品说明或工艺故事。</p>
            </template>
            <template v-else-if="selectedReview">
              <p class="meta">作品编号 #{{ selectedReview.workId }} · {{ selectedReview.workStatus === 'APPROVED' ? '已公开' : selectedReview.workStatus || '状态未知' }}</p>
              <p class="meta">首次复核 {{ formatDate(selectedReview.createdAt) }}<br />最近更新 {{ formatDate(selectedReview.updatedAt) }}</p>
            </template>
          </div>
        </div>

        <form class="score-form" @submit.prevent="submit">
          <div class="score-grid">
            <label v-for="field in scoreFields" :key="field.key">
              <span>{{ field.label }} <small>0–100 分</small></span>
              <input
                v-model.number="form[field.key]"
                type="number"
                min="0"
                max="100"
                step="1"
                inputmode="numeric"
                :disabled="saving"
                :aria-label="`${field.label}评分`"
                required
              />
              <small>{{ field.hint }}</small>
            </label>
          </div>

          <label class="comment-field">
            <span>复核意见 <small>必填，最多 2000 字符</small></span>
            <textarea
              v-model="form.comment"
              rows="6"
              maxlength="2000"
              :disabled="saving"
              placeholder="结合真实作品说明四维评分依据、工艺亮点与可改进之处"
              required
            />
            <small class="counter">{{ form.comment.length }} / 2000</small>
          </label>

          <div class="submit-row">
            <p>当前四维平均 <strong>{{ previewTotal ?? '—' }}</strong> / 100<br /><small>最终综合得分由服务端按四维平均取整保存</small></p>
            <button class="cy-btn-solid" type="submit" :disabled="saving || !hasSelection">
              {{ saving ? '提交中…' : mode === 'mine' ? '更新复核' : '提交复核' }}
            </button>
          </div>
        </form>
      </section>
    </div>
  </section>
</template>

<style scoped>
.master-review { min-width: 0; }
.review-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; padding-bottom: 22px; }
.eyebrow { margin: 0 0 7px; color: var(--gold-deep); font-size: 10px; letter-spacing: .18em; }
.review-head h2 { margin: 0; font-family: var(--serif); font-size: 23px; font-weight: 600; }
.review-head p:last-child { max-width: 760px; margin: 10px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.85; }
.refresh { flex: none; }
.message { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 14px !important; }
.message button { flex: none; padding: 0; border: 0; border-bottom: 1px solid currentColor; background: none; color: inherit; cursor: pointer; font: inherit; }
.review-switch { display: flex; gap: 28px; border-bottom: 1px solid var(--hair); }
.review-switch button { display: flex; align-items: center; gap: 9px; margin-bottom: -1px; padding: 13px 0; border: 0; border-bottom: 1px solid transparent; background: none; color: var(--ink-3); cursor: pointer; font-family: var(--serif); font-size: 16px; }
.review-switch button.active { border-bottom-color: var(--gold); color: var(--gold-deep); }
.review-switch button span { font-family: var(--sans); font-size: 11px; }
.review-layout { display: grid; grid-template-columns: minmax(250px, 310px) minmax(0, 1fr); gap: clamp(26px, 3vw, 42px); padding-top: 24px; }
.work-list { max-height: 780px; overflow-y: auto; border-top: 1px solid var(--hair); scrollbar-width: thin; }
.work-choice { display: grid; grid-template-columns: 68px minmax(0, 1fr); gap: 14px; width: 100%; padding: 15px 10px 15px 0; border: 0; border-bottom: 1px solid var(--hair); background: transparent; color: var(--ink); cursor: pointer; text-align: left; transition: background-color var(--dur) ease; }
.work-choice:hover, .work-choice.selected { background: rgba(143, 108, 54, .055); }
.work-choice.selected { box-shadow: inset 2px 0 var(--gold); }
.work-choice img, .image-fallback { width: 68px; height: 68px; border-radius: 2px; object-fit: cover; }
.image-fallback { display: grid; place-items: center; background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px); color: var(--ink-3); font-size: 10px; line-height: 1.5; text-align: center; }
.choice-info { display: flex; min-width: 0; flex-direction: column; gap: 5px; }
.choice-info strong { overflow: hidden; font-family: var(--serif); font-size: 16px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.choice-info small, .choice-info time { color: var(--ink-3); font-size: 10.5px; line-height: 1.5; }
.review-editor { min-width: 0; }
.work-detail { display: grid; grid-template-columns: minmax(160px, 220px) minmax(0, 1fr); gap: 24px; padding-bottom: 24px; border-bottom: 1px solid var(--hair); }
.work-detail > img, .detail-image-fallback { width: 100%; max-height: 300px; aspect-ratio: 1; border: 1px solid var(--hair); border-radius: 2px; object-fit: contain; }
.detail-image-fallback { display: grid; place-items: center; padding: 20px; background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px); color: var(--ink-3); font-size: 12px; text-align: center; }
.work-kind { margin: 0 0 8px; color: var(--gold-deep); font-size: 10px; letter-spacing: .12em; }
.work-copy h3 { margin: 0; font-family: var(--serif); font-size: 23px; font-weight: 600; }
.meta { color: var(--ink-3); font-size: 11px; line-height: 1.8; }
.work-text { margin-top: 14px; }
.work-text strong { color: var(--ink-2); font-size: 11px; font-weight: 500; letter-spacing: .08em; }
.work-text p { max-height: 130px; margin: 5px 0 0; overflow-y: auto; color: var(--ink-2); font-size: 12px; line-height: 1.8; white-space: pre-wrap; }
.score-form { padding-top: 24px; }
.score-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 22px 28px; }
.score-grid label > span, .comment-field > span { display: flex; justify-content: space-between; gap: 10px; }
.score-grid label > small { display: block; margin-top: 7px; color: var(--ink-3); font-size: 10px; letter-spacing: normal; line-height: 1.5; }
.score-grid input { font-family: var(--serif); font-size: 20px !important; }
.comment-field { position: relative; display: block; margin-top: 26px; }
.counter { position: absolute; right: 2px; bottom: 8px; color: var(--ink-3); font-size: 10px; letter-spacing: normal; }
.comment-field textarea { padding-right: 66px !important; }
.submit-row { display: flex; align-items: center; justify-content: space-between; gap: 20px; margin-top: 24px; padding-top: 18px; border-top: 1px solid var(--hair); }
.submit-row p { margin: 0; color: var(--ink-3); font-size: 11px; line-height: 1.7; }
.submit-row p strong { color: var(--cinnabar); font-family: var(--serif); font-size: 22px; font-weight: 600; }
.submit-row button { min-width: 120px; }
button:disabled { cursor: not-allowed; opacity: .55; }
@media (max-width: 1000px) {
  .review-layout { grid-template-columns: minmax(210px, 250px) minmax(0, 1fr); gap: 24px; }
  .work-detail { grid-template-columns: 1fr; }
  .work-detail > img, .detail-image-fallback { max-height: 260px; aspect-ratio: 16 / 10; }
}
@media (max-width: 760px) {
  .review-layout { grid-template-columns: 1fr; }
  .work-list { display: grid; grid-template-columns: 1fr 1fr; max-height: none; overflow: visible; gap: 0 16px; }
  .work-detail { grid-template-columns: minmax(140px, 190px) minmax(0, 1fr); }
}
@media (max-width: 600px) {
  .review-head { gap: 14px; }
  .review-head h2 { font-size: 21px; }
  .review-switch { gap: 22px; }
  .work-list { grid-template-columns: 1fr; }
  .work-choice { grid-template-columns: 60px minmax(0, 1fr); }
  .work-choice img, .image-fallback { width: 60px; height: 60px; }
  .work-detail { grid-template-columns: 1fr; gap: 16px; }
  .work-detail > img, .detail-image-fallback { max-height: 280px; aspect-ratio: 16 / 10; }
  .score-grid { grid-template-columns: 1fr 1fr; gap: 20px 16px; }
  .submit-row { align-items: stretch; flex-direction: column; }
  .submit-row button { width: 100%; }
}
</style>
