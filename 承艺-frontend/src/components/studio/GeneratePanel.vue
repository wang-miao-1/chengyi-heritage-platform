<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'
import { fetchProtectedObjectUrl, generatePattern, type GenerateResult } from '@/api/ai'
import { uploadFile } from '@/api/work'
import type { Archive } from '@/api/archive'
import ArchiveSelect from './ArchiveSelect.vue'
import TaskStatus from './TaskStatus.vue'
import { aiErrorMessage, useAiTask } from './useAiTask'

defineProps<{ archives: Archive[] }>()
const prompt = ref('')
const archiveId = ref<number | null>(null)
const reference = ref<File | null>(null)
const referencePreview = ref('')
const imageUrl = ref('')
const submitting = ref(false)
const { task, error, busy, start, retry, reset } = useAiTask<GenerateResult>()

function pick(event: Event) {
  const chosen = (event.target as HTMLInputElement).files?.[0]
  if (!chosen) return
  if (!/^image\/(jpeg|png|webp)$/.test(chosen.type) || chosen.size > 10 * 1024 * 1024) {
    error.value = '参考图须为 10MB 内的 JPG / PNG / WebP'
    return
  }
  clearReference()
  reference.value = chosen
  referencePreview.value = URL.createObjectURL(chosen)
}

async function submit() {
  if (!prompt.value.trim()) {
    error.value = '请描述希望生成的纹样、题材、色彩和风格'
    return
  }
  submitting.value = true
  reset()
  clearImage()
  try {
    const referenceFileId = reference.value ? (await uploadFile(reference.value)).id : undefined
    start(await generatePattern({
      prompt: prompt.value.trim(),
      referenceFileId,
      archiveId: archiveId.value ?? undefined,
    }))
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  } finally {
    submitting.value = false
  }
}

watch(() => task.value?.result, async (result) => {
  if (!result || task.value?.status !== 'SUCCESS') return
  clearImage()
  try {
    imageUrl.value = await fetchProtectedObjectUrl(result.imageUrl)
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  }
})

function clearReference() {
  if (referencePreview.value) URL.revokeObjectURL(referencePreview.value)
  referencePreview.value = ''
}
function clearImage() {
  if (imageUrl.value) URL.revokeObjectURL(imageUrl.value)
  imageUrl.value = ''
}
onUnmounted(() => { clearReference(); clearImage() })
</script>

<template>
  <div class="generate-grid">
    <section>
      <label class="field">纹样描述
        <textarea v-model="prompt" rows="7" maxlength="2000" placeholder="例如：以贵州蝴蝶妈妈为题材，采用剪纸对称构图，保留传统锯齿纹与月牙纹，朱红单色，适合作为团花练习参考。" />
      </label>
      <label class="field">参考档案（可选）<ArchiveSelect :archives="archives" v-model="archiveId" :disabled="busy || submitting" /></label>
      <label class="reference">
        <input type="file" hidden accept="image/jpeg,image/png,image/webp" :disabled="busy || submitting" @change="pick" />
        <img v-if="referencePreview" :src="referencePreview" alt="生纹参考图" />
        <span v-else>＋ 添加参考图（可选）<small>将由智谱免费视觉模型自动提取构图与纹样特征，融合后交由 CogView-3-Flash 生成</small></span>
      </label>
      <div v-if="reference && !busy && !submitting" class="ref-actions">
        <span>{{ reference.name }}</span>
        <button type="button" @click="reference = null; clearReference()">移除参考图</button>
      </div>
      <button class="cy-btn-solid action" type="button" :disabled="busy || submitting" @click="submit">
        {{ submitting ? '上传参考图中…' : busy ? '真实生成中…' : '开始 AI 生纹' }}
      </button>
      <p class="hint">默认使用智谱永久免费模型 CogView-3-Flash（复用 .env 中的 ZHIPU_API_KEY），生成图会持久化到服务端文件资源。</p>
    </section>
    <section class="output">
      <TaskStatus :show="busy" :status="task?.status" :error="error" :retryable="task?.retryable" @retry="retry" />
      <div v-if="task?.status === 'SUCCESS' && task.result" class="result-success">
        <div class="generated"><img v-if="imageUrl" :src="imageUrl" alt="AI 生成纹样" /><i v-else /></div>
        <p v-if="task.result.revisedPrompt" class="revised">Provider 修订提示：{{ task.result.revisedPrompt }}</p>
        <a v-if="imageUrl" class="cy-btn-solid download" :href="imageUrl" download="AI生成纹样.png">下载生成图</a>
        <p class="meta">文件 ID {{ task.result.fileId }} · 耗时 {{ task.durationMs ?? 0 }}ms</p>
      </div>
      <p v-if="!task && !busy && !error" class="hint">生成结果与下载入口会显示在这里，不使用静态示例图代替。</p>
    </section>
  </div>
</template>

<style scoped>
.generate-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 28px; }
.field { display: block; margin-bottom: 16px; color: var(--dai-soft); font-size: 13px; }
.field > * { display: block; width: 100%; margin-top: 8px; box-sizing: border-box; }
textarea { padding: 12px; border: 1px solid var(--line); resize: vertical; line-height: 1.8; }
.reference { min-height: 90px; display: grid; place-items: center; border: 1px dashed var(--line); cursor: pointer; color: var(--dai); text-align: center; overflow: hidden; }
.reference img { max-width: 100%; max-height: 180px; }
.reference small { display: block; padding: 5px; color: var(--dai-soft); }
.ref-actions { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-top: 6px; font-size: 12px; color: var(--ink-3); }
.ref-actions button { border: none; background: transparent; color: var(--cinnabar); cursor: pointer; }
.action, .download { width: 100%; min-height: 42px; margin-top: 16px; border: 0; display: grid; place-items: center; box-sizing: border-box; }
.hint, .meta { color: var(--dai-soft); font-size: 12px; line-height: 1.8; }
.result-success { animation: result-in .26s ease-out; }
.generated { min-height: 320px; background: #f5f0e7; display: grid; place-items: center; }
.generated img { display: block; max-width: 100%; max-height: 560px; object-fit: contain; }
.generated i { width: 80%; height: 260px; background: linear-gradient(90deg, #eee8dc, #faf7f0, #eee8dc); background-size: 200%; animation: shimmer 1.2s infinite; }
.revised { color: var(--ink-2); font-size: 12px; line-height: 1.7; }
@keyframes shimmer { to { background-position: -200% 0; } }
@keyframes result-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
@media (prefers-reduced-motion: reduce) { .result-success { animation: none; } }
@media (max-width: 800px) { .generate-grid { grid-template-columns: 1fr; } }
</style>
