<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'

const props = defineProps<{
  show: boolean
  error?: string
  retryable?: boolean
  loading?: boolean
  text?: string
  status?: string
}>()
const emit = defineEmits<{ retry: [] }>()
const elapsed = ref(0)
let timer: number | undefined
let startedAt = 0

const statusText = computed(() => {
  if (props.status === 'PENDING') return '任务已排队'
  if (props.status === 'RUNNING') return 'AI 正在处理'
  return '正在提交任务'
})

watch(() => props.show, (show) => {
  if (timer) window.clearInterval(timer)
  timer = undefined
  elapsed.value = 0
  if (!show) return
  startedAt = Date.now()
  timer = window.setInterval(() => {
    elapsed.value = Math.floor((Date.now() - startedAt) / 1000)
  }, 1000)
}, { immediate: true })

onUnmounted(() => { if (timer) window.clearInterval(timer) })
</script>

<template>
  <div v-if="show" class="task-skeleton" role="status" aria-live="polite" aria-busy="true">
    <div class="task-meta"><strong>{{ statusText }}</strong><span>已等待 {{ elapsed }} 秒</span></div>
    <div class="task-progress"><i /></div>
    <i class="skeleton wide" /><i class="skeleton" /><i class="skeleton short" />
    <p>{{ text || 'AI 正在处理，模型调用在服务端异步执行…' }}</p>
    <small>可切换其他 AI 页签，当前任务会继续；结果返回后自动更新。</small>
    <p v-if="error" class="refresh-warning">{{ error }}</p>
  </div>
  <div v-else-if="error" class="task-error" role="alert">
    <strong>任务未完成</strong>
    <p>{{ error }}</p>
    <button v-if="retryable" type="button" class="cy-btn" :disabled="loading" @click="emit('retry')">
      {{ loading ? '正在重试…' : '重试任务' }}
    </button>
  </div>
</template>

<style scoped>
.task-skeleton { padding: 24px 0; }
.task-meta { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 10px; color: var(--dai); font-size: 13px; }
.task-meta span { color: var(--dai-soft); font-variant-numeric: tabular-nums; }
.task-progress { height: 3px; margin-bottom: 20px; overflow: hidden; background: #eee8dc; }
.task-progress i { display: block; width: 36%; height: 100%; background: var(--cinnabar); animation: progress-slide 1.5s ease-in-out infinite; }
.task-skeleton small { display: block; color: var(--dai-soft); line-height: 1.7; }
.refresh-warning { color: var(--cinnabar); font-size: 12px; }
.skeleton { display: block; width: 82%; height: 15px; margin: 12px 0; border-radius: 3px; background: linear-gradient(90deg, #eee8dc 25%, #faf7f0 50%, #eee8dc 75%); background-size: 200% 100%; animation: shimmer 1.3s infinite; }
.skeleton.wide { width: 100%; height: 90px; }
.skeleton.short { width: 58%; }
.task-skeleton p { color: var(--dai-soft); font-size: 13px; }
.task-error { margin: 16px 0; padding: 15px; border-left: 3px solid var(--cinnabar); background: #fbf1ee; color: var(--cinnabar); }
.task-error p { line-height: 1.7; overflow-wrap: anywhere; }
@keyframes shimmer { to { background-position: -200% 0; } }
@keyframes progress-slide { from { transform: translateX(-110%); } to { transform: translateX(310%); } }
@media (prefers-reduced-motion: reduce) { .skeleton, .task-progress i { animation: none; } }
</style>
