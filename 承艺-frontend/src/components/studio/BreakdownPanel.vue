<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
import {
  analyzeVideo, fetchProtectedObjectUrl, startTts,
  type BreakdownResult, type TtsResult,
} from '@/api/ai'
import type { Archive } from '@/api/archive'
import ArchiveSelect from './ArchiveSelect.vue'
import TaskStatus from './TaskStatus.vue'
import { aiErrorMessage, useAiTask } from './useAiTask'

defineProps<{ archives: Archive[] }>()
const file = ref<File | null>(null)
const archiveId = ref<number | null>(null)
const submitting = ref(false)
const ttsSubmitting = ref(false)
const narration = ref('')
const frameUrls = ref<Record<number, string>>({})
const audioUrl = ref('')
const { task, error, busy, start, retry, reset } = useAiTask<BreakdownResult>()
const tts = useAiTask<TtsResult>()

function pick(event: Event) {
  const chosen = (event.target as HTMLInputElement).files?.[0]
  if (!chosen) return
  if (chosen.size > 200 * 1024 * 1024 || !/\.(mp4|mov|webm)$/i.test(chosen.name)) {
    error.value = '请选择 200MB 内的 MP4 / MOV / WebM 视频'
    return
  }
  file.value = chosen
  error.value = ''
}

async function submit() {
  if (!file.value) {
    error.value = '请先上传动作视频'
    return
  }
  submitting.value = true
  reset()
  clearFrames()
  tts.reset()
  clearAudio()
  try {
    start(await analyzeVideo(file.value, archiveId.value))
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  } finally {
    submitting.value = false
  }
}

watch(() => task.value?.result, async (result) => {
  if (!result || task.value?.status !== 'SUCCESS') return
  narration.value = result.narrationText
  const entries = await Promise.all(result.frames.map(async (frame) => {
    try {
      return [frame.index, await fetchProtectedObjectUrl(frame.imageUrl)] as const
    } catch {
      return [frame.index, ''] as const
    }
  }))
  clearFrames()
  frameUrls.value = Object.fromEntries(entries)
})

watch(() => tts.task.value?.result, async (result) => {
  if (!result || tts.task.value?.status !== 'SUCCESS') return
  clearAudio()
  try {
    audioUrl.value = await fetchProtectedObjectUrl(result.audioUrl)
  } catch (cause) {
    tts.error.value = aiErrorMessage(cause)
  }
})

async function synthesize() {
  if (!narration.value.trim()) {
    tts.error.value = '讲解文案不能为空'
    return
  }
  if (ttsSubmitting.value || tts.busy.value) return
  ttsSubmitting.value = true
  try {
    tts.start(await startTts({ text: narration.value.trim() }))
  } catch (cause) {
    tts.error.value = aiErrorMessage(cause)
  } finally {
    ttsSubmitting.value = false
  }
}

function clearFrames() {
  Object.values(frameUrls.value).forEach((url) => { if (url) URL.revokeObjectURL(url) })
  frameUrls.value = {}
}
function clearAudio() {
  if (audioUrl.value) URL.revokeObjectURL(audioUrl.value)
  audioUrl.value = ''
}
onUnmounted(() => { clearFrames(); clearAudio() })
</script>

<template>
  <section>
    <div class="breakdown-form">
      <label class="field">对应技艺档案<ArchiveSelect :archives="archives" v-model="archiveId" :disabled="busy || submitting" /></label>
      <label class="video-picker">
        <input type="file" hidden accept="video/mp4,video/quicktime,video/webm,.mp4,.mov,.webm" :disabled="busy || submitting" @change="pick" />
        <strong>{{ file?.name || '选择动作视频' }}</strong>
        <span>MP4 / MOV / WebM，≤200MB；服务端抽帧前 60 秒，最多 6 帧</span>
      </label>
      <button class="cy-btn-solid action" type="button" :disabled="busy || submitting" @click="submit">
        {{ submitting ? '视频上传中…' : busy ? '抽帧并拆解中…' : '开始 AI 拆招' }}
      </button>
    </div>
    <TaskStatus :show="busy" :status="task?.status" :error="error" :retryable="task?.retryable" @retry="retry" />

    <div v-if="task?.status === 'SUCCESS' && task.result" class="breakdown-result">
      <h3>关键帧时间轴</h3>
      <div class="timeline">
        <article v-for="frame in task.result.frames" :key="frame.index">
          <div class="frame-image">
            <img v-if="frameUrls[frame.index]" :src="frameUrls[frame.index]" :alt="`第 ${frame.index} 帧`" />
            <i v-else class="frame-loading" />
          </div>
          <strong>{{ frame.time }}</strong>
          <p>{{ frame.description || '模型未描述该帧' }}</p>
        </article>
      </div>
      <h3>步骤文案</h3>
      <ol class="steps">
        <li v-for="step in task.result.steps" :key="step.seq"><strong>{{ step.title }}</strong><p>{{ step.content }}</p></li>
      </ol>
      <label class="field">TTS 讲解文案（可编辑）
        <textarea v-model="narration" rows="5" maxlength="5000" />
      </label>
      <button class="cy-btn-solid action" type="button" :disabled="ttsSubmitting || tts.busy.value" @click="synthesize">
        {{ ttsSubmitting ? '正在创建语音任务…' : tts.busy.value ? '正在合成真实音频…' : '生成 TTS 讲解' }}
      </button>
      <TaskStatus :show="ttsSubmitting || tts.busy.value" :status="tts.task.value?.status" :error="tts.error.value" :retryable="tts.task.value?.retryable" @retry="tts.retry" />
      <div v-if="audioUrl" class="audio-result">
        <audio :src="audioUrl" controls preload="metadata" />
        <a :href="audioUrl" download="AI拆招讲解.mp3" class="cy-btn">下载音频</a>
      </div>
    </div>
  </section>
</template>

<style scoped>
.breakdown-form { display: grid; grid-template-columns: 1fr 1.4fr auto; gap: 16px; align-items: end; }
.breakdown-result { animation: result-in .26s ease-out; }
.field { color: var(--dai-soft); font-size: 13px; }
.field > * { display: block; width: 100%; margin-top: 8px; box-sizing: border-box; }
.video-picker { min-height: 64px; padding: 10px 14px; border: 1px dashed var(--line); cursor: pointer; }
.video-picker strong, .video-picker span { display: block; overflow-wrap: anywhere; }
.video-picker span { margin-top: 5px; color: var(--dai-soft); font-size: 11px; }
.action { min-height: 42px; border: 0; padding: 0 18px; }
.timeline { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(170px, 1fr); gap: 12px; overflow-x: auto; padding-bottom: 10px; }
.timeline article { position: relative; border-top: 2px solid var(--cinnabar); padding-top: 8px; }
.frame-image { height: 110px; background: #eee8dc; }
.frame-image img { width: 100%; height: 100%; object-fit: cover; }
.frame-loading { display: block; height: 100%; background: linear-gradient(90deg, #eee8dc, #faf7f0, #eee8dc); background-size: 200%; animation: shimmer 1.2s infinite; }
.timeline strong { display: block; margin-top: 8px; color: var(--cinnabar); }
.timeline p, .steps p { color: var(--ink-2); font-size: 12px; line-height: 1.7; }
.steps { padding-left: 22px; }
.steps li { margin-bottom: 12px; padding-left: 5px; }
textarea { padding: 10px; border: 1px solid var(--line); resize: vertical; line-height: 1.7; }
.audio-result { display: flex; align-items: center; gap: 16px; margin-top: 16px; }
audio { max-width: 100%; }
@keyframes shimmer { to { background-position: -200% 0; } }
@keyframes result-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
@media (prefers-reduced-motion: reduce) { .breakdown-result { animation: none; } }
@media (max-width: 850px) { .breakdown-form { grid-template-columns: 1fr; } .timeline { grid-auto-columns: 180px; } }
</style>
