<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { fetchArchives, type Archive } from '@/api/archive'
import { createWork, uploadFile } from '@/api/work'
import { startReview, fetchAiQuota, type ReviewResult, type AiUsageQuota } from '@/api/ai'
import ArchiveSelect from '@/components/studio/ArchiveSelect.vue'
import TaskStatus from '@/components/studio/TaskStatus.vue'
import ReviewOverlay from '@/components/studio/ReviewOverlay.vue'
import RecognizePanel from '@/components/studio/RecognizePanel.vue'
import BreakdownPanel from '@/components/studio/BreakdownPanel.vue'
import GeneratePanel from '@/components/studio/GeneratePanel.vue'
import HistoryPanel from '@/components/studio/HistoryPanel.vue'
import WorkComparisonPanel from '@/components/studio/WorkComparisonPanel.vue'
import PageHero from '@/components/PageHero.vue'
import { aiErrorMessage, useAiTask } from '@/components/studio/useAiTask'
import { useAuthStore } from '@/stores/auth'
import { useToast } from '@/composables/useToast'

type Tab = 'recognize' | 'breakdown' | 'review' | 'compare' | 'generate' | 'history'
const VALID_TABS: Tab[] = ['recognize', 'breakdown', 'review', 'compare', 'generate', 'history']
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { toast } = useToast()
const initialTab = VALID_TABS.includes(route.query.tab as Tab) ? (route.query.tab as Tab) : 'review'
const activeTab = ref<Tab>(initialTab)
const dragging = ref(false)

function selectTab(next: Tab) {
  activeTab.value = next
  void router.replace({ query: { ...route.query, tab: next } })
}

watch(
  () => route.query.tab,
  (val) => {
    if (VALID_TABS.includes(val as Tab) && val !== activeTab.value) {
      activeTab.value = val as Tab
    }
  },
)

function goLogin() {
  void router.push({ name: 'login', query: { redirect: route.fullPath } })
}
const archives = ref<Archive[]>([])
const quota = ref<AiUsageQuota | null>(null)
const quotaText = computed(() => {
  if (!auth.isLoggedIn) return '登录后可使用全部 AI 能力'
  if (!quota.value) return '每日成功任务有配额限制 · 失败不占配额'
  return `今日剩余 ${quota.value.remainingToday} / ${quota.value.dailyQuota} 次 · 失败不占配额`
})

async function loadQuota() {
  if (!auth.isLoggedIn) return
  try {
    quota.value = await fetchAiQuota()
  } catch {
    quota.value = null
  }
}
const archiveId = ref<number | null>(null)
const courseId = ref<number | null>(null)
const chapterId = ref<number | null>(null)
const file = ref<File | null>(null)
const preview = ref('')
const title = ref('')
const workId = ref<number | null>(null)
const submitting = ref(false)
const review = useAiTask<ReviewResult>()
const task = review.task
const errorMsg = review.error
const result = computed(() => task.value?.result ?? null)
const busy = computed(() => submitting.value || review.busy.value)
const selectedArchive = computed(() => archives.value.find((item) => item.id === archiveId.value) ?? null)
const tabs: Array<{ key: Tab; label: string; intro: string }> = [
  { key: 'recognize', label: 'AI 识艺', intro: '识别工艺类别、材质与置信度' },
  { key: 'breakdown', label: 'AI 拆招', intro: '动作视频抽帧、步骤文案与 TTS' },
  { key: 'review', label: 'AI 点评', intro: '档案标准四维评分与图像叠加' },
  { key: 'compare', label: '版本对比', intro: '两版真实评分、差值与提升回落' },
  { key: 'generate', label: 'AI 生纹', intro: '文本与参考图生成可下载纹样' },
  { key: 'history', label: '任务历史', intro: '调用记录、结果与失败重试' },
]
const dimensions = [
  { key: 'composition', label: '构图', max: 25 },
  { key: 'linework', label: '线条 / 刀法', max: 25 },
  { key: 'craft', label: '工艺特征', max: 30 },
  { key: 'completeness', label: '完成度', max: 20 },
] as const

onMounted(async () => {
  window.addEventListener('paste', onPaste)
  void loadQuota()
  try {
    archives.value = (await fetchArchives({ page: 1, size: 50 })).records
    const preset = Number(route.query.archiveId)
    archiveId.value = archives.value.some((item) => item.id === preset) ? preset : archives.value[0]?.id ?? null
    const presetCourse = Number(route.query.courseId)
    const presetChapter = Number(route.query.chapterId)
    courseId.value = Number.isFinite(presetCourse) && presetCourse > 0 ? presetCourse : null
    chapterId.value = courseId.value && Number.isFinite(presetChapter) && presetChapter > 0 ? presetChapter : null
  } catch (cause) {
    errorMsg.value = aiErrorMessage(cause)
  }
})
onUnmounted(() => {
  window.removeEventListener('paste', onPaste)
  if (preview.value) URL.revokeObjectURL(preview.value)
})

function applyChosenFile(chosen: File) {
  if (!/^image\/(jpeg|png|webp)$/.test(chosen.type) || chosen.size > 10 * 1024 * 1024) {
    const msg = '仅支持 10MB 内的 JPG / PNG / WebP 图片'
    errorMsg.value = msg
    toast(msg, 'error')
    return
  }
  if (preview.value) URL.revokeObjectURL(preview.value)
  file.value = chosen
  preview.value = URL.createObjectURL(chosen)
  if (!title.value) title.value = chosen.name.replace(/\.[^.]+$/, '') || '练习作品'
  errorMsg.value = ''
}

function pickFile(event: Event) {
  const chosen = (event.target as HTMLInputElement).files?.[0]
  if (chosen) applyChosenFile(chosen)
}

function onDrop(event: DragEvent) {
  dragging.value = false
  if (busy.value) return
  const chosen = event.dataTransfer?.files?.[0]
  if (chosen) applyChosenFile(chosen)
}

function onPaste(event: ClipboardEvent) {
  if (activeTab.value !== 'review' || busy.value || !auth.isLoggedIn) return
  const items = Array.from(event.clipboardData?.items ?? [])
  const imageItem = items.find((item) => item.type.startsWith('image/'))
  const pasted = imageItem?.getAsFile()
  if (pasted) {
    applyChosenFile(pasted)
    toast('已从剪贴板导入图片', 'success')
  }
}

function clearFile() {
  if (preview.value) URL.revokeObjectURL(preview.value)
  file.value = null
  preview.value = ''
}

async function start() {
  if (!file.value || !title.value.trim()) {
    errorMsg.value = !file.value ? '请先选择一张练习作品图片' : '请填写作品标题'
    return
  }
  review.reset()
  submitting.value = true
  workId.value = null
  try {
    const uploaded = await uploadFile(file.value)
    const work = await createWork({
      title: title.value.trim(),
      fileId: uploaded.id,
      archiveId: archiveId.value ?? undefined,
      courseId: courseId.value ?? undefined,
      chapterId: chapterId.value ?? undefined,
    })
    workId.value = work.id
    review.start(await startReview(work.id))
  } catch (cause) {
    errorMsg.value = aiErrorMessage(cause)
  } finally {
    submitting.value = false
  }
}

function resetReview() {
  review.reset()
  workId.value = null
}
</script>

<template>
  <div class="studio-page">
    <PageHero
      eyebrow="工坊 / STUDIO"
      title="AI 工坊"
      description="识艺、拆招、点评、版本对比、生纹与语音讲解，围绕你的每一次练习完整展开。"
    >
      <p class="hero-quota">{{ quotaText }}</p>
    </PageHero>

    <div v-if="!auth.isLoggedIn" class="cy-container studio-guest">
      <p class="guest-eyebrow">需要登录 / SIGN IN</p>
      <h2>AI 工坊按账号记录配额与任务</h2>
      <p>登录后可上传练习作品、查看四维评分与历史任务；失败任务不占配额。</p>
      <button type="button" class="cy-btn-solid guest-btn" @click="goLogin">登录后使用</button>
      <RouterLink class="guest-link" to="/archives">先去看看非遗档案 →</RouterLink>
    </div>

    <div v-else class="cy-container studio-body">
      <nav class="studio-tabs" aria-label="AI 工坊功能">
        <button
          v-for="(tab, index) in tabs"
          :key="tab.key"
          type="button"
          :class="{ active: activeTab === tab.key }"
          @click="selectTab(tab.key)"
        >
          <span class="tab-no">{{ String(index + 1).padStart(2, '0') }}</span>
          <strong>{{ tab.label }}</strong>
          <small>{{ tab.intro }}</small>
        </button>
      </nav>

      <main class="studio-main">
        <RecognizePanel v-show="activeTab === 'recognize'" :archives="archives" />
        <BreakdownPanel v-show="activeTab === 'breakdown'" :archives="archives" />
        <GeneratePanel v-show="activeTab === 'generate'" :archives="archives" />
        <HistoryPanel v-if="activeTab === 'history'" />
        <WorkComparisonPanel v-if="activeTab === 'compare'" @start-review="activeTab = 'review'" />

        <div v-show="activeTab === 'review'" class="review-layout">
          <section class="review-form">
            <h2>1. 选择参照档案</h2>
            <p v-if="courseId" class="tip">本次点评会关联课程章节，作品可在课程练习记录中回看。</p>
            <ArchiveSelect v-model="archiveId" :archives="archives" :disabled="busy" />
            <h2>2. 上传练习作品</h2>
            <label
              class="drop"
              :class="{ dragging, 'has-preview': Boolean(preview) }"
              @dragover.prevent="dragging = !busy"
              @dragleave.prevent="dragging = false"
              @drop.prevent="onDrop"
            >
              <input type="file" accept="image/jpeg,image/png,image/webp" hidden :disabled="busy" @change="pickFile" />
              <img v-if="preview" :src="preview" alt="练习作品预览" />
              <span v-else class="upload-hint">
                <span class="upload-plus" aria-hidden="true">＋</span>
                <strong>点击选择、拖拽至此，或 Ctrl/⌘+V 粘贴图片</strong>
                <small>支持 JPG / PNG / WebP，单张不超过 10MB</small>
              </span>
            </label>
            <div v-if="preview && !busy" class="file-actions">
              <span class="file-name">{{ file?.name || '已选择图片' }}</span>
              <button type="button" class="clear-file" @click="clearFile">移除重选</button>
            </div>
            <h2>3. 作品标题</h2>
            <input v-model="title" class="input" maxlength="100" placeholder="例如：百蝶团花" :disabled="busy" />
            <button class="cy-btn-solid submit" type="button" :disabled="busy" @click="start">
              {{ submitting ? '上传与建档中…' : busy ? '异步评审中…' : '开始 AI 点评' }}
            </button>
            <p class="tip">同一图片仅在同提示词版本、同档案与门类上下文下回放。</p>
          </section>

          <section class="review-result">
            <h2>评审结果</h2>
            <TaskStatus :show="busy" :status="task?.status" :error="errorMsg" :retryable="task?.retryable" text="模型正在按档案工序与四维标准评审…" @retry="review.retry" />
            <p v-if="!task && !busy && !errorMsg" class="placeholder">上传练习图并选择档案，评审结果与标准图叠加会显示在这里。</p>

            <div v-if="task?.status === 'SUCCESS' && result" class="result-success">
              <div v-if="result.isCraftWork === false" class="invalid" role="alert">
                <strong>门类不匹配：后端已将总分压至 40 分以下</strong>
                <p>{{ result.invalidReason || '图片主体不是当前档案对应门类的作品，本次分数不代表练习水平。' }}</p>
                <span>门类匹配度 {{ result.matchScore ?? 0 }} / 100</span>
              </div>
              <div class="score-row">
                <div class="score" :class="{ 'invalid-score': result.isCraftWork === false }"><span class="num">{{ result.score }}</span><span class="unit">/ 100</span></div>
                <div class="score-meta"><span class="chip">{{ result.craftType }}</span><span>置信度 {{ Math.round(result.confidence * 100) }}%</span></div>
              </div>
              <ul class="bars">
                <li v-for="item in dimensions" :key="item.key">
                  <div><span>{{ item.label }}</span><span>{{ result.dimensions[item.key] }} / {{ item.max }}</span></div>
                  <div class="bar"><i :style="{ width: `${(result.dimensions[item.key] / item.max) * 100}%` }" /></div>
                </li>
              </ul>
              <ReviewOverlay v-if="preview && selectedArchive?.coverUrl" :practice-url="preview" :standard-url="selectedArchive.coverUrl" />
              <p v-else-if="selectedArchive && !selectedArchive.coverUrl" class="archive-warning">当前档案没有真实标准封面，未生成伪造叠加图。</p>
              <div class="block"><h3>问题定位</h3><ul class="issues"><li v-for="(issue, index) in result.issues" :key="index"><strong>{{ issue.region }}</strong><p>{{ issue.problem }}</p><span>改法：{{ issue.suggestion }}</span></li></ul></div>
              <div class="block"><h3>练习建议</h3><ol class="suggests"><li v-for="(text, index) in result.suggestions" :key="index">{{ text }}</li></ol></div>
              <div class="actions"><RouterLink v-if="workId" :to="`/gallery/${workId}`" class="cy-btn primary">查看作品</RouterLink><RouterLink to="/gallery" class="cy-btn">去展厅</RouterLink><button class="cy-btn" type="button" @click="resetReview">再评一张</button></div>
            </div>
          </section>
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.studio-body {
  padding-block: clamp(48px, 5vw, 72px) clamp(64px, 8vw, 96px);
}

.hero-quota {
  margin: 16px 0 0;
  color: var(--cream-dim);
  font-size: 11px;
  letter-spacing: 0.12em;
  text-align: right;
}

/* 未登录引导：只说明能力与登录价值，不暴露操作面板 */
.studio-guest {
  max-width: 680px;
  padding-block: clamp(56px, 6vw, 88px) clamp(72px, 8vw, 112px);
}

.guest-eyebrow {
  margin: 0 0 16px;
  color: var(--gold-deep);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.24em;
  text-transform: uppercase;
}

.studio-guest h2 {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(24px, 3vw, 30px);
  font-weight: 600;
  letter-spacing: 0.02em;
}

.studio-guest p:not(.guest-eyebrow) {
  max-width: 46em;
  margin: 14px 0 0;
  color: var(--ink-3);
  font-size: 14px;
  line-height: 1.9;
}

.guest-btn {
  margin-top: 28px;
  padding: 12px 26px;
}

.guest-link {
  display: inline-block;
  margin-left: 20px;
  color: var(--ink-3);
  font-size: 13px;
  text-decoration: none;
  border-bottom: 1px solid var(--hair);
  padding-bottom: 2px;
}

.guest-link:hover {
  color: var(--ink);
  border-color: var(--gold);
}

/* 编辑式功能标签：金色序号 + 衬线名称，上下发丝线 */
.studio-tabs {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  border-block: 1px solid var(--hair);
}

.studio-tabs button {
  position: relative;
  padding: 20px 18px 18px 0;
  border: 0;
  background: none;
  color: var(--ink);
  cursor: pointer;
  text-align: left;
}

.studio-tabs button:last-child {
  padding-right: 0;
}

.studio-tabs button::after {
  position: absolute;
  right: 0;
  bottom: -1px;
  left: 0;
  height: 1px;
  background: var(--gold);
  content: '';
  transform: scaleX(0);
  transform-origin: left;
  transition: transform var(--dur) var(--ease-out);
}

.studio-tabs button.active::after {
  transform: scaleX(1);
}

.tab-no {
  display: block;
  color: var(--gold);
  font-size: 11px;
  letter-spacing: 0.24em;
  line-height: 1;
}

.studio-tabs strong {
  display: block;
  margin-top: 10px;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
  transition: color var(--dur) ease;
}

.studio-tabs small {
  display: block;
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 10.5px;
  line-height: 1.6;
  letter-spacing: 0.02em;
}

.studio-tabs button:hover strong {
  color: var(--cinnabar);
}

.studio-tabs button.active strong {
  color: var(--gold-deep);
}

.studio-main {
  min-height: 520px;
  padding-top: clamp(28px, 3vw, 32px);
}

.studio-main > * {
  animation: panel-in .22s ease-out;
}

.review-layout {
  display: grid;
  grid-template-columns: minmax(0, .9fr) minmax(0, 1.1fr);
  gap: clamp(24px, 3vw, 40px);
}

.review-result {
  border-left: 1px solid var(--hair);
  padding-left: clamp(24px, 3vw, 40px);
}

.review-form h2,
.review-result h2 {
  margin: 28px 0 12px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.review-form h2:first-child,
.review-result h2:first-child {
  margin-top: 0;
}

.input {
  width: 100%;
  height: 40px;
  padding: 0 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  box-sizing: border-box;
  color: var(--ink);
  font-size: 13px;
  outline-offset: 4px;
  transition: border-color var(--dur) ease;
}

.input:focus-visible {
  border-bottom-color: var(--gold);
}

.drop {
  display: grid;
  min-height: 220px;
  place-items: center;
  overflow: hidden;
  border: 1px dashed var(--border-strong);
  border-radius: var(--radius-xs);
  background: rgba(252, 250, 245, 0.72);
  cursor: pointer;
  transition: border-color var(--dur-fast) ease, background-color var(--dur-fast) ease;
}

.drop:hover,
.drop.dragging {
  border-color: var(--cinnabar);
  background: var(--cinnabar-tint);
}

.drop.has-preview {
  border-style: solid;
  border-color: var(--line);
  background: var(--bg);
}

.drop img {
  width: 100%;
  max-height: 290px;
  object-fit: contain;
}

.upload-hint {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px;
  text-align: center;
}

.upload-plus {
  color: var(--cinnabar);
  font-size: 28px;
  line-height: 1;
}

.upload-hint strong {
  color: var(--ink-2);
  font-size: 13px;
  font-weight: 500;
}

.upload-hint small {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.file-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  font-size: 12px;
}

.file-name {
  overflow: hidden;
  color: var(--ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.clear-file {
  flex-shrink: 0;
  border: none;
  background: transparent;
  color: var(--cinnabar);
  cursor: pointer;
}

.cy-btn-solid.submit {
  width: 100%;
  min-height: 46px;
  margin-top: 20px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 13px;
  letter-spacing: 0.12em;
}

.cy-btn-solid.submit:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.tip,
.placeholder,
.archive-warning {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.8;
}

.tip {
  margin: 14px 0 0;
}

.placeholder {
  display: grid;
  min-height: 280px;
  margin: 20px 0 0;
  padding: 24px;
  place-items: center;
  border: 1px solid var(--hair);
  border-radius: 2px;
  text-align: center;
}

.archive-warning {
  margin: 16px 0 0;
  padding-left: 12px;
  border-left: 1px solid var(--hair);
}

.invalid {
  margin-bottom: 20px;
  padding: 14px 16px;
  border: 1px solid var(--hair);
  border-left: 2px solid var(--cinnabar);
  border-radius: 2px;
  background: transparent;
  color: var(--cinnabar);
}

.invalid strong {
  font-size: 14px;
  letter-spacing: 0.02em;
}

.invalid p {
  color: var(--cinnabar-deep);
  line-height: 1.8;
}

.invalid span {
  font-size: 11px;
  letter-spacing: 0.1em;
}

.score-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--hair);
}

.score .num {
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: clamp(48px, 5vw, 60px);
  font-weight: 600;
  line-height: 1;
}

.score.invalid-score .num {
  color: #b42318;
}

.score .unit {
  margin-left: 6px;
  color: var(--ink-3);
  font-size: 12px;
}

.score-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.chip {
  padding: 2px 8px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  color: var(--ink-2);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.bars {
  margin: 0;
  padding: 20px 0 0;
  list-style: none;
}

.bars li {
  margin-bottom: 14px;
}

.bars li > div:first-child {
  display: flex;
  justify-content: space-between;
  color: var(--ink-3);
  font-size: 12px;
}

.bar {
  height: 2px;
  margin-top: 8px;
  background: var(--line-soft);
}

.bar i {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, var(--gold), var(--cinnabar));
}

.block {
  margin-top: 28px;
  padding-top: 20px;
  border-top: 1px solid var(--hair);
}

.block h3 {
  margin: 0 0 12px;
  padding: 0;
  border: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.issues {
  margin: 0;
  padding: 0;
  list-style: none;
}

.issues li {
  padding: 12px 0;
  border-bottom: 1px solid var(--hair);
  font-size: 13px;
}

.issues li strong {
  color: var(--gold-deep);
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0.14em;
}

.issues p,
.suggests {
  color: var(--ink-2);
  line-height: 1.8;
}

.issues p {
  margin: 6px 0 4px;
}

.issues span {
  color: var(--ink-3);
  font-size: 12px;
}

.suggests {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
}

.suggests li {
  margin-bottom: 6px;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  margin-top: 28px;
  padding-top: 20px;
  border-top: 1px solid var(--hair);
}

.actions .cy-btn {
  height: auto;
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: none;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.actions .cy-btn:hover {
  border-bottom-color: var(--gold);
  background: none;
  color: var(--gold-deep);
}

.actions .cy-btn.primary {
  height: 38px;
  padding: 0 22px;
  border: 1px solid var(--ink);
  background: var(--ink);
  color: var(--cream);
}

.actions .cy-btn.primary:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

/* 子面板收口：去卡片、下划线控件、hairline 结果区 */
.studio-main :deep(.field) {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.studio-main :deep(select),
.studio-main :deep(textarea) {
  padding: 9px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
  transition: border-color var(--dur) ease;
}

.studio-main :deep(select) {
  padding-right: 18px;
}

.studio-main :deep(select:focus-visible),
.studio-main :deep(textarea:focus-visible) {
  border-bottom-color: var(--gold);
  outline-offset: 4px;
}

.studio-main :deep(.upload),
.studio-main :deep(.video-picker),
.studio-main :deep(.reference) {
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: transparent;
}

.studio-main :deep(.upload) {
  color: var(--ink-3);
}

.studio-main :deep(.upload span) {
  color: var(--cinnabar);
}

.studio-main :deep(.upload small) {
  color: var(--ink-3);
}

.studio-main :deep(.video-picker) {
  color: var(--ink);
}

.studio-main :deep(.video-picker span) {
  color: var(--ink-3);
}

.studio-main :deep(.reference) {
  color: var(--ink-3);
}

.studio-main :deep(.result-panel) {
  border-left-color: var(--hair);
}

.studio-main :deep(h3) {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.studio-main :deep(.craft) {
  margin: 22px 0;
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 34px;
}

.studio-main :deep(.confidence) {
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
}

.studio-main :deep(.materials span) {
  padding: 3px 9px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  font-size: 11px;
  letter-spacing: 0.06em;
}

.studio-main :deep(.brief),
.studio-main :deep(.timeline p),
.studio-main :deep(.steps p) {
  color: var(--ink-2);
  line-height: 1.8;
}

.studio-main :deep(.meta),
.studio-main :deep(.hint),
.studio-main :deep(.empty) {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.8;
}

.studio-main :deep(.timeline article) {
  padding-top: 10px;
  border-top: 1px solid var(--hair);
}

.studio-main :deep(.timeline strong) {
  color: var(--gold-deep);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.1em;
}

.studio-main :deep(.frame-image),
.studio-main :deep(.generated) {
  overflow: hidden;
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: transparent;
}

.studio-main :deep(.steps) {
  color: var(--ink-3);
}

.studio-main :deep(.steps strong) {
  color: var(--ink);
  font-family: var(--serif);
  font-size: 15px;
  font-weight: 600;
}

.studio-main :deep(.overlay-title h3) {
  margin-bottom: 10px;
}

.studio-main :deep(.fabric-wrap) {
  border: 1px solid var(--hair);
  border-radius: 2px;
}

.studio-main :deep(.task-error) {
  border-left: 2px solid var(--cinnabar);
  background: transparent;
}

.studio-main :deep(.history-error) {
  padding: 10px 0 10px 12px;
  border-left: 2px solid var(--cinnabar);
  background: transparent;
}

.studio-main :deep(.toolbar) {
  align-items: flex-end;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
}

.studio-main :deep(.filter) {
  min-height: 34px;
  padding: 0 18px 0 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
}

.studio-main :deep(th) {
  padding: 10px 12px;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--ink-3);
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0.12em;
}

.studio-main :deep(td) {
  padding: 12px;
  border-bottom: 1px solid var(--hair);
}

.studio-main :deep(.status) {
  padding: 0;
  background: none;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.studio-main :deep(.status.SUCCESS) {
  background: none;
  color: #567f63;
}

.studio-main :deep(.status.FAILED),
.studio-main :deep(.status.CANCELED) {
  background: none;
  color: var(--cinnabar);
}

.studio-main :deep(.status.RUNNING),
.studio-main :deep(.status.PENDING) {
  color: var(--gold-deep);
}

.studio-main :deep(.cy-btn-solid) {
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.studio-main :deep(.cy-btn-solid:hover) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
  opacity: 1;
}

.studio-main :deep(.toolbar .cy-btn),
.studio-main :deep(.task-error .cy-btn),
.studio-main :deep(td .cy-btn) {
  height: auto;
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: none;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.1em;
}

.studio-main :deep(.toolbar .cy-btn:hover),
.studio-main :deep(.task-error .cy-btn:hover),
.studio-main :deep(td .cy-btn:hover) {
  border-bottom-color: var(--gold);
  background: none;
  color: var(--gold-deep);
}

@media (max-width: 950px) {
  .studio-tabs {
    grid-auto-columns: minmax(160px, 1fr);
    grid-auto-flow: column;
    grid-template-columns: none;
    overflow-x: auto;
  }

  .review-layout {
    grid-template-columns: 1fr;
  }

  .review-result {
    padding: 28px 0 0;
    border-top: 1px solid var(--hair);
    border-left: 0;
  }
}

@media (max-width: 640px) {
  .studio-main {
    min-height: 0;
    padding-top: 24px;
  }

  .studio-tabs button {
    padding-right: 16px;
  }
}

@keyframes panel-in {
  from { opacity: 0; transform: translateY(5px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes result-in {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}

.result-success {
  animation: result-in .26s ease-out;
}

@media (prefers-reduced-motion: reduce) {
  .studio-main > *,
  .result-success {
    animation: none;
  }
}
</style>
