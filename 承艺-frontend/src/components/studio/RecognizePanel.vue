<script setup lang="ts">
import { onUnmounted, ref } from 'vue'
import { startRecognize, type RecognizeResult } from '@/api/ai'
import type { Archive } from '@/api/archive'
import ArchiveSelect from './ArchiveSelect.vue'
import TaskStatus from './TaskStatus.vue'
import { aiErrorMessage, useAiTask } from './useAiTask'

defineProps<{ archives: Archive[] }>()
const file = ref<File | null>(null)
const preview = ref('')
const archiveId = ref<number | null>(null)
const submitting = ref(false)
const { task, error, busy, start, retry, reset } = useAiTask<RecognizeResult>()

function pick(event: Event) {
  const chosen = (event.target as HTMLInputElement).files?.[0]
  if (!chosen) return
  if (!/^image\/(jpeg|png|webp)$/.test(chosen.type) || chosen.size > 10 * 1024 * 1024) {
    error.value = '请选择 10MB 内的 JPG / PNG / WebP 图片'
    return
  }
  if (preview.value) URL.revokeObjectURL(preview.value)
  file.value = chosen
  preview.value = URL.createObjectURL(chosen)
  error.value = ''
}

async function submit() {
  if (!file.value) {
    error.value = '请先选择待识别图片'
    return
  }
  submitting.value = true
  reset()
  try {
    start(await startRecognize(file.value, archiveId.value))
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  } finally {
    submitting.value = false
  }
}

onUnmounted(() => { if (preview.value) URL.revokeObjectURL(preview.value) })
</script>

<template>
  <div class="studio-grid">
    <section>
      <label class="field">参考档案（可选）<ArchiveSelect :archives="archives" v-model="archiveId" :disabled="busy || submitting" /></label>
      <label class="upload">
        <input type="file" hidden accept="image/jpeg,image/png,image/webp" :disabled="busy || submitting" @change="pick" />
        <img v-if="preview" :src="preview" alt="识艺图片预览" />
        <span v-else>＋ 上传实物或作品图片<br /><small>JPG / PNG / WebP，不超过 10MB</small></span>
      </label>
      <button class="cy-btn-solid action" type="button" :disabled="busy || submitting" @click="submit">
        {{ submitting ? '上传中…' : busy ? '识别中…' : '开始 AI 识艺' }}
      </button>
    </section>
    <section class="result-panel">
      <h3>识别结果</h3>
      <TaskStatus :show="busy" :status="task?.status" :error="error" :retryable="task?.retryable" @retry="retry" />
      <div v-if="task?.status === 'SUCCESS' && task.result" class="result-success">
        <div class="craft">{{ task.result.craftType }}</div>
        <div class="confidence"><span>置信度</span><strong>{{ Math.round(task.result.confidence * 100) }}%</strong></div>
        <div class="materials"><span v-for="item in task.result.materials" :key="item">{{ item }}</span></div>
        <p class="brief">{{ task.result.brief || '模型未提供补充描述' }}</p>
        <p class="meta">耗时 {{ task.durationMs ?? 0 }}ms · Token {{ task.tokens ?? '—' }}</p>
      </div>
      <p v-if="!task && !busy && !error" class="empty">上传图片后，这里会显示工艺类别、材质和模型置信度。</p>
    </section>
  </div>
</template>

<style scoped>
.studio-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 28px; }
.field { display: block; margin-bottom: 16px; color: var(--dai-soft); font-size: 13px; }
.field > * { margin-top: 8px; }
.upload { min-height: 230px; display: grid; place-items: center; border: 1px dashed var(--line); background: #faf7f0; cursor: pointer; text-align: center; color: var(--dai); overflow: hidden; }
.upload img { width: 100%; max-height: 300px; object-fit: contain; }
.upload small { color: var(--dai-soft); line-height: 2; }
.action { width: 100%; margin-top: 16px; min-height: 42px; border: 0; }
.result-panel { border-left: 1px solid var(--line); padding-left: 28px; }
.result-panel h3 { margin-top: 0; }
.result-success { animation: result-in .26s ease-out; }
.craft { font-family: var(--serif); font-size: 36px; color: var(--cinnabar); margin: 24px 0; }
.confidence { display: flex; justify-content: space-between; border-bottom: 1px solid var(--line); padding-bottom: 12px; }
.materials { display: flex; flex-wrap: wrap; gap: 8px; margin: 18px 0; }
.materials span { border: 1px solid var(--line); padding: 4px 10px; font-size: 12px; }
.brief { line-height: 1.9; color: var(--ink-2); }
.meta, .empty { color: var(--dai-soft); font-size: 12px; line-height: 1.8; }
@keyframes result-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
@media (prefers-reduced-motion: reduce) { .result-success { animation: none; } }
@media (max-width: 800px) { .studio-grid { grid-template-columns: 1fr; } .result-panel { border-left: 0; border-top: 1px solid var(--line); padding: 20px 0 0; } }
</style>
