<script setup lang="ts">
import { computed } from 'vue'
import type { AdminAiTask, AiQuota } from '@/api/admin'
import { formatDate, totalPages } from './shared'

const props = defineProps<{
  tasks: AdminAiTask[]
  page: number
  total: number
  quota: AiQuota | null
  quotaInput: number
  userId: string
  taskType: string
  status: string
  acting: string
}>()

const emit = defineEmits<{
  (e: 'update:quotaInput', value: number): void
  (e: 'update:userId', value: string): void
  (e: 'update:taskType', value: string): void
  (e: 'update:status', value: string): void
  (e: 'query'): void
  (e: 'save-quota'): void
  (e: 'page', next: number): void
}>()

const aiTaskStatusText: Record<string, string> = {
  PENDING: '排队中', RUNNING: '执行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消',
}
const aiTaskTypeText: Record<string, string> = {
  REVIEW: '作品点评', RECOGNIZE: '识艺', BREAKDOWN: '视频拆招', GENERATE: '生纹', TTS: '语音合成',
}
const quotaStateText: Record<string, string> = { RESERVED: '已预占', CONSUMED: '已结算', RELEASED: '已释放' }

const quotaInputModel = computed({
  get: () => props.quotaInput,
  set: (value: number) => emit('update:quotaInput', value),
})
const userIdModel = computed({
  get: () => props.userId,
  set: (value: string) => emit('update:userId', value),
})
const taskTypeModel = computed({
  get: () => props.taskType,
  set: (value: string) => emit('update:taskType', value),
})
const statusModel = computed({
  get: () => props.status,
  set: (value: string) => emit('update:status', value),
})
</script>

<template>
  <section v-if="quota" class="cy-card quota-panel">
    <div><span>当前每用户每日成功任务配额</span><strong>{{ quota.dailyQuota }} 次</strong><small>环境默认值：{{ quota.defaultDailyQuota }} 次</small></div>
    <label>新配额<input v-model.number="quotaInputModel" type="number" min="1" max="100000" step="1" /></label>
    <button class="cy-btn-solid" type="button" :disabled="acting === 'ai-quota'" @click="emit('save-quota')">{{ acting === 'ai-quota' ? '保存中…' : '保存配额' }}</button>
  </section>
  <div class="filters ai-filters">
    <input v-model="userIdModel" type="number" min="1" step="1" placeholder="用户 ID（全部）" @keyup.enter="emit('query')" />
    <select v-model="taskTypeModel" @change="emit('query')"><option value="">全部任务类型</option><option v-for="(label, key) in aiTaskTypeText" :key="key" :value="key">{{ label }}</option></select>
    <select v-model="statusModel" @change="emit('query')"><option value="">全部状态</option><option v-for="(label, key) in aiTaskStatusText" :key="key" :value="key">{{ label }}</option></select>
    <button class="cy-btn" type="button" @click="emit('query')">查询</button>
  </div>
  <div v-if="!tasks.length" class="cy-card state">当前筛选下没有 AI 调用记录。</div>
  <div v-else class="cy-card table-wrap"><table><thead><tr><th>任务 / 用户</th><th>类型</th><th>作品</th><th>模型</th><th>状态</th><th>Tokens</th><th>耗时 / 重试</th><th>配额</th><th>创建时间</th></tr></thead><tbody><tr v-for="task in tasks" :key="task.id"><td><strong>#{{ task.id }}</strong><small>用户 #{{ task.userId }}</small></td><td>{{ aiTaskTypeText[task.taskType] || task.taskType }}</td><td>{{ task.workId ? `#${task.workId}` : '—' }}</td><td>{{ task.provider || '—' }} / {{ task.model || '—' }}<small v-if="task.errorMsg" class="error-text">{{ task.errorMsg }}</small></td><td><span class="badge" :class="task.status.toLowerCase()">{{ aiTaskStatusText[task.status] || task.status }}</span></td><td>{{ task.tokens ?? '—' }}</td><td>{{ task.durationMs == null ? '—' : `${task.durationMs}ms` }} / {{ task.retryCount || 0 }}</td><td>{{ task.quotaState ? quotaStateText[task.quotaState] || task.quotaState : '—' }}</td><td>{{ formatDate(task.createdAt) }}</td></tr></tbody></table></div>
  <nav class="pager"><button class="cy-btn" :disabled="page <= 1" @click="emit('page', page - 1)">上一页</button><span>{{ page }} / {{ totalPages(total) }} · 共 {{ total }} 条</span><button class="cy-btn" :disabled="page >= totalPages(total)" @click="emit('page', page + 1)">下一页</button></nav>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.table-wrap { overflow-x: auto; padding: 0; }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th { padding: 13px 14px; background: #f1eee7; color: var(--dai-soft); text-align: left; font-weight: 500; white-space: nowrap; }
td { padding: 13px 14px; border-top: 1px solid var(--line); vertical-align: middle; }
td strong { display: block; }
td small { display: block; margin-top: 4px; color: var(--dai-soft); }
select, input, textarea { box-sizing: border-box; border: 1px solid var(--line); background: #fff; color: var(--ink); border-radius: 0; font: inherit; }
select, input { min-height: 34px; padding: 5px 9px; }
textarea { width: 100%; padding: 9px; resize: vertical; }
select:focus, input:focus, textarea:focus { outline: 1px solid var(--dai); border-color: var(--dai); }
.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 12px; white-space: nowrap; }
.badge.active, .badge.approved, .badge.published, .badge.success { border-color: var(--dai); color: var(--dai); }
.badge.pending, .badge.running { border-color: #b78945; color: #967038; }
.badge.inactive, .badge.rejected, .badge.failed, .badge.hidden { border-color: var(--cinnabar); color: var(--cinnabar); }
.error-text { color: var(--cinnabar) !important; max-width: 260px; overflow-wrap: anywhere; }
.filters, .toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 13px; }
.filters { justify-content: flex-start; }
.quota-panel { display: flex; align-items: end; gap: 16px; padding: 16px 18px; margin-bottom: 14px; }
.quota-panel > div { display: flex; flex: 1; flex-direction: column; gap: 5px; }
.quota-panel span, .quota-panel small, .quota-panel label { color: var(--dai-soft); font-size: 12px; }
.quota-panel strong { font-family: var(--serif); font-size: 25px; font-weight: 500; }
.quota-panel label { display: flex; flex-direction: column; gap: 6px; }
.quota-panel input { width: 130px; }
.quota-panel button { cursor: pointer; }
.ai-filters { flex-wrap: wrap; }
.ai-filters input { width: 160px; }
.pager { display: flex; align-items: center; justify-content: center; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }
.pager .cy-btn { cursor: pointer; }
.pager button:disabled { opacity: .4; cursor: not-allowed; }
@media (max-width: 800px) {
  .quota-panel { align-items: stretch; flex-direction: column; }
  .quota-panel input { width: 100%; }
}
</style>
