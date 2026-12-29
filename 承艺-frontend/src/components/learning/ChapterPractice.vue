﻿<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchPractices, submitPractice, uploadImage, type PracticeSubmission } from '@/api/course'
import { createWork } from '@/api/work'
import { startReview, type ReviewResult } from '@/api/ai'
import { aiErrorMessage, useAiTask } from '@/components/studio/useAiTask'

const props = defineProps<{
  courseId: number
  chapterId: number
  courseTitle?: string
  chapterTitle?: string
}>()

const records = ref<PracticeSubmission[]>([])
const selectedFile = ref<File | null>(null)
const previewUrl = ref('')
const remark = ref('')
const submitting = ref(false)
const message = ref('')
const lastWorkId = ref<number | null>(null)
const review = useAiTask<ReviewResult>()
const task = review.task
const result = computed(() => task.value?.status === 'SUCCESS' ? task.value.result ?? null : null)
const busy = computed(() => submitting.value || review.busy.value)
const dimensions = [
  { key: 'composition', label: '构图', max: 25 },
  { key: 'linework', label: '线条 / 针法', max: 25 },
  { key: 'craft', label: '工艺特征', max: 30 },
  { key: 'completeness', label: '完成度', max: 20 },
] as const

function chooseFile(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0] ?? null
  if (file && !file.type.startsWith('image/')) {
    message.value = '请选择图片文件'
    return
  }
  selectedFile.value = file
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = file ? URL.createObjectURL(file) : ''
  message.value = ''
}

function resetFile() {
  selectedFile.value = null
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}

async function submit(withReview: boolean) {
  if (!selectedFile.value || busy.value) return
  submitting.value = true
  message.value = ''
  review.reset()
  lastWorkId.value = null
  try {
    const image = await uploadImage(selectedFile.value)
    const title = `${props.chapterTitle || '章节练习'} · ${new Date().toLocaleDateString('zh-CN')}`
    const work = await createWork({
      title,
      fileId: image.id,
      courseId: props.courseId,
      chapterId: props.chapterId,
      tag: 'LEARNER_PRACTICE',
      description: remark.value.trim() || undefined,
    })
    const saved = await submitPractice({
      courseId: props.courseId,
      chapterId: props.chapterId,
      imageUrl: image.url,
      remark: remark.value.trim() || undefined,
      workId: work.id,
    })
    records.value.unshift(saved)
    lastWorkId.value = work.id
    remark.value = ''
    resetFile()
    if (withReview) {
      message.value = '练习已提交，AI 正在按四维标准点评…'
      review.start(await startReview(work.id))
    } else {
      message.value = '练习已记录，可在「我的作品」查看展厅审核状态。'
    }
  } catch (cause) {
    message.value = aiErrorMessage(cause)
  } finally {
    submitting.value = false
  }
}

function statusLabel(status?: string | null) {
  if (status === 'APPROVED') return '已展出'
  if (status === 'REJECTED') return '未通过'
  if (status === 'PENDING') return '审核中'
  return ''
}

async function load() {
  message.value = ''
  try {
    records.value = await fetchPractices(props.courseId, props.chapterId)
  } catch {
    message.value = '练习记录加载失败'
  }
}

watch(() => props.chapterId, () => {
  resetFile()
  remark.value = ''
  review.reset()
  lastWorkId.value = null
  load()
})
watch(() => task.value?.status, (status) => {
  if (status === 'SUCCESS') void load()
})
onMounted(load)
onBeforeUnmount(() => {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
})
</script>

<template>
  <section class="learning-panel">
    <div class="panel-head">
      <div>
        <h3>本章练习</h3>
        <p class="hint">上传练习照片会创建一件练习作品，可立即 AI 自评，也会进入作品审核。</p>
      </div>
      <span v-if="lastWorkId" class="work-link"><RouterLink :to="`/gallery/${lastWorkId}`">查看本次作品 →</RouterLink></span>
    </div>

    <div class="upload-row">
      <label class="picker" :class="{ disabled: busy }">
        <input type="file" accept="image/*" :disabled="busy" @change="chooseFile" />
        <span>＋ 选择练习照片</span>
      </label>
      <textarea v-model="remark" rows="2" maxlength="500" placeholder="练习说明（选填）：想重点改进的地方" :disabled="busy" />
    </div>
    <img v-if="previewUrl" class="preview" :src="previewUrl" alt="待提交练习预览" />

    <div class="actions">
      <button class="primary" type="button" :disabled="!selectedFile || busy" @click="submit(true)">
        {{ submitting ? '上传中…' : review.busy.value ? 'AI 点评中…' : '提交并 AI 点评' }}
      </button>
      <button class="secondary" type="button" :disabled="!selectedFile || busy" @click="submit(false)">仅记录练习</button>
    </div>
    <p v-if="message" class="message" role="status">{{ message }}</p>

    <div v-if="review.error.value" class="task-error" role="alert">
      {{ review.error.value }}
      <button type="button" class="text-btn" @click="review.retry">重试点评</button>
    </div>

    <div v-if="result" class="review-card">
      <div class="score-head">
        <span class="score">{{ result.score }}<small>/ 100</small></span>
        <div class="score-meta">
          <span>{{ result.craftType }} · 置信度 {{ Math.round(result.confidence * 100) }}%</span>
          <span v-if="result.isCraftWork === false" class="invalid">门类不匹配，本次分数已压至 40 分以下</span>
        </div>
      </div>
      <ul class="bars">
        <li v-for="item in dimensions" :key="item.key">
          <div><span>{{ item.label }}</span><span>{{ result.dimensions[item.key] }} / {{ item.max }}</span></div>
          <div class="bar"><i :style="{ width: `${(result.dimensions[item.key] / item.max) * 100}%` }" /></div>
        </li>
      </ul>
      <div v-if="result.suggestions.length" class="suggestions">
        <strong>下一步建议</strong>
        <ol><li v-for="(text, index) in result.suggestions" :key="index">{{ text }}</li></ol>
      </div>
    </div>

    <div class="submission-list">
      <h4>练习记录</h4>
      <article v-for="record in records" :key="record.id">
        <img :src="record.imageUrl" alt="已提交的章节练习" loading="lazy" />
        <div class="record-main">
          <p>{{ record.remark || '已完成本章练习' }}</p>
          <div class="record-meta">
            <time>{{ new Date(record.createdAt).toLocaleString() }}</time>
            <span v-if="record.aiScore != null" class="score-chip">AI {{ record.aiScore }}</span>
            <span v-if="record.workStatus" class="status-chip" :class="record.workStatus">{{ statusLabel(record.workStatus) }}</span>
            <RouterLink v-if="record.workId" :to="`/gallery/${record.workId}`">查看作品 →</RouterLink>
          </div>
        </div>
      </article>
      <p v-if="!records.length" class="hint">暂无提交记录。</p>
    </div>
  </section>
</template>

<style scoped>
h3 { margin: 0 0 8px; font-size: 17px; }
h4 { margin: 0 0 10px; font-size: 14px; letter-spacing: .04em; }
.hint { margin: 0; color: var(--dai-soft); font-size: 13px; line-height: 1.7; }
.panel-head { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 10px; }
.work-link a { color: var(--cinnabar); font-size: 13px; }
.upload-row { display: grid; grid-template-columns: 1fr 2fr; gap: 12px; margin: 14px 0; }
.picker { display: grid; place-items: center; min-height: 64px; border: 1px dashed var(--line); background: rgba(255,255,255,.5); color: var(--dai-soft); font-size: 13px; cursor: pointer; transition: border-color .2s ease, color .2s ease; }
.picker:hover { border-color: var(--cinnabar); color: var(--cinnabar); }
.picker.disabled { opacity: .55; pointer-events: none; }
.picker input { display: none; }
textarea { resize: vertical; padding: 8px; border: 1px solid var(--line); font: inherit; }
.preview { width: 180px; max-height: 140px; object-fit: cover; display: block; margin-bottom: 10px; border: 1px solid var(--line); }
.actions { display: flex; flex-wrap: wrap; gap: 10px; }
.primary, .secondary { padding: 8px 18px; border: 1px solid var(--cinnabar); cursor: pointer; font: inherit; transition: opacity .2s ease; }
.primary { background: var(--cinnabar); color: #fff; }
.secondary { background: transparent; color: var(--cinnabar); }
.primary:disabled, .secondary:disabled { opacity: .45; cursor: not-allowed; }
.message { margin: 10px 0 0; color: var(--cinnabar); font-size: 13px; }
.task-error { margin-top: 10px; padding: 10px 12px; border-left: 2px solid var(--cinnabar); background: rgba(190,60,50,.06); color: var(--cinnabar); font-size: 13px; }
.review-card { margin-top: 18px; padding: 18px; border: 1px solid var(--line); background: rgba(255,255,255,.55); }
.score-head { display: flex; flex-wrap: wrap; align-items: baseline; gap: 16px; }
.score { font-family: var(--serif); font-size: 40px; line-height: 1; color: var(--ink); }
.score small { margin-left: 4px; font-size: 12px; color: var(--dai-soft); }
.score-meta { display: flex; flex-direction: column; gap: 4px; color: var(--dai-soft); font-size: 12px; }
.score-meta .invalid { color: var(--cinnabar); }
.bars { list-style: none; margin: 16px 0 0; padding: 0; display: grid; gap: 10px; }
.bars li > div:first-child { display: flex; justify-content: space-between; font-size: 12px; color: var(--dai-soft); margin-bottom: 4px; }
.bar { height: 3px; background: var(--line); }
.bar i { display: block; height: 100%; background: var(--cinnabar); transition: width .5s ease; }
.suggestions { margin-top: 16px; font-size: 13px; color: var(--dai); }
.suggestions ol { margin: 6px 0 0; padding-left: 18px; line-height: 1.8; }
.submission-list { margin-top: 22px; }
.submission-list article { display: flex; gap: 14px; padding: 12px 0; border-top: 1px solid var(--line); }
.submission-list article img { width: 110px; height: 82px; object-fit: cover; border: 1px solid var(--line); }
.record-main { min-width: 0; }
.record-main p { margin: 2px 0 8px; }
.record-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; color: var(--dai-soft); font-size: 12px; }
.record-meta a { color: var(--cinnabar); }
.score-chip { padding: 1px 8px; border: 1px solid var(--gold); color: var(--gold-deep); }
.status-chip { padding: 1px 8px; border: 1px solid var(--line); }
.status-chip.APPROVED { border-color: var(--gold); color: var(--gold-deep); }
.status-chip.REJECTED { border-color: var(--cinnabar); color: var(--cinnabar); }
@media (max-width: 700px) { .upload-row { grid-template-columns: 1fr; } }
</style>
