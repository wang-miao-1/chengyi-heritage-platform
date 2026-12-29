<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { fetchMyTasks, retryTask, type AiTask, type TaskType } from '@/api/ai'
import { aiErrorMessage } from './useAiTask'

const tasks = ref<AiTask<Record<string, unknown>>[]>([])
const loading = ref(true)
const error = ref('')
const retryingId = ref<number | null>(null)
const type = ref<TaskType | ''>('')
let timer: number | undefined
const labels: Record<TaskType, string> = {
  REVIEW: 'AI 点评', RECOGNIZE: 'AI 识艺', BREAKDOWN: 'AI 拆招', GENERATE: 'AI 生纹', TTS: 'TTS 讲解',
}

async function load() {
  if (timer) window.clearTimeout(timer)
  error.value = ''
  try {
    const page = await fetchMyTasks<Record<string, unknown>>({ page: 1, size: 50, taskType: type.value || undefined })
    tasks.value = page.records
    if (tasks.value.some((item) => item.status === 'PENDING' || item.status === 'RUNNING')) {
      timer = window.setTimeout(() => void load(), 2500)
    }
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  } finally {
    loading.value = false
  }
}

async function retry(item: AiTask<Record<string, unknown>>) {
  retryingId.value = item.id
  error.value = ''
  try {
    await retryTask(item.id)
    item.status = 'PENDING'
    item.errorMsg = null
    await load()
  } catch (cause) {
    error.value = aiErrorMessage(cause)
  } finally {
    retryingId.value = null
  }
}

function summary(item: AiTask<Record<string, unknown>>) {
  const result = item.result
  if (!result) return '—'
  if (item.taskType === 'REVIEW') return `得分 ${String(result.score)} · ${String(result.craftType)}`
  if (item.taskType === 'RECOGNIZE') return `${String(result.craftType)} · 置信度 ${Math.round(Number(result.confidence) * 100)}%`
  if (item.taskType === 'BREAKDOWN') return `${Array.isArray(result.steps) ? result.steps.length : 0} 个步骤 · ${Array.isArray(result.frames) ? result.frames.length : 0} 帧`
  if (item.taskType === 'GENERATE') return `图片文件 #${String(result.fileId)}，已持久化，可下载`
  return `音频文件 #${String(result.fileId)} · ${String(result.mime)}`
}

onMounted(load)
onUnmounted(() => { if (timer) window.clearTimeout(timer) })
</script>

<template>
  <section>
    <div class="toolbar">
      <select v-model="type" class="filter" @change="load">
        <option value="">全部任务</option><option value="REVIEW">AI 点评</option><option value="RECOGNIZE">AI 识艺</option>
        <option value="BREAKDOWN">AI 拆招</option><option value="GENERATE">AI 生纹</option><option value="TTS">TTS 讲解</option>
      </select>
      <button class="cy-btn" type="button" @click="load">刷新</button>
    </div>
    <p v-if="error" class="history-error">{{ error }}</p>
    <div v-if="loading" class="history-skeleton"><i v-for="i in 4" :key="i" /></div>
    <div v-else-if="tasks.length" class="table-wrap">
      <table>
        <thead><tr><th>任务</th><th>状态</th><th>输入 / 输出</th><th>耗时 / Token</th><th>调用时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="item in tasks" :key="item.id">
            <td><strong>#{{ item.id }} · {{ labels[item.taskType] }}</strong><small>{{ item.provider }} / {{ item.model }}</small></td>
            <td><span class="status" :class="item.status">{{ item.status }}</span><small v-if="item.errorMsg" class="error-text">{{ item.errorMsg }}</small></td>
            <td>{{ summary(item) }}<small v-if="item.inputUrl">{{ item.inputUrl }}</small></td>
            <td>{{ item.durationMs ?? '—' }}ms<small>{{ item.tokens ?? '—' }} tokens · 重试 {{ item.retryCount }}</small></td>
            <td>{{ new Date(item.createdAt).toLocaleString() }}</td>
            <td><button v-if="item.retryable && (item.status === 'FAILED' || item.status === 'CANCELED')" class="cy-btn" :disabled="retryingId === item.id" @click="retry(item)">{{ retryingId === item.id ? '重试中…' : '重试' }}</button><span v-else>—</span></td>
          </tr>
        </tbody>
      </table>
    </div>
    <p v-else class="empty">还没有 AI 任务，先在识艺、拆招、点评或生纹中发起一次真实任务。</p>
  </section>
</template>

<style scoped>
.toolbar { display: flex; justify-content: space-between; margin-bottom: 18px; }
.filter { min-height: 38px; border: 1px solid var(--line); background: #fff; padding: 0 10px; }
.table-wrap { overflow-x: auto; }
table { width: 100%; min-width: 900px; border-collapse: collapse; font-size: 12px; }
th { color: var(--dai-soft); font-weight: 500; text-align: left; background: #faf7f0; }
th, td { padding: 12px; border-bottom: 1px solid var(--line); vertical-align: top; }
td small { display: block; margin-top: 5px; color: var(--dai-soft); max-width: 230px; overflow-wrap: anywhere; }
.status { padding: 3px 7px; background: #eee8dc; }
.status.SUCCESS { color: #287457; background: #eaf5ee; }
.status.FAILED, .status.CANCELED { color: var(--cinnabar); background: #fbf1ee; }
.status.RUNNING, .status.PENDING { color: var(--dai); }
td .error-text { color: var(--cinnabar); }
.history-error { padding: 10px; color: var(--cinnabar); background: #fbf1ee; }
.history-skeleton i { display: block; height: 58px; margin: 10px 0; background: linear-gradient(90deg, #eee8dc, #faf7f0, #eee8dc); background-size: 200%; animation: shimmer 1.2s infinite; }
.empty { padding: 60px 0; color: var(--dai-soft); text-align: center; }
@keyframes shimmer { to { background-position: -200% 0; } }
</style>
