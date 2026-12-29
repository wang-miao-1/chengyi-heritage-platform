<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import axios from 'axios'
import {
  fetchAdminAppeals,
  handleContentAppeal,
  safeEvidenceUrl,
  type AppealStatus,
  type AppealTargetType,
  type ContentAppeal,
} from '@/api/appeal'
import { confirmDialog } from '@/composables/useConfirm'

const props = defineProps<{ reloadKey: number }>()
const records = ref<ContentAppeal[]>([])
const status = ref<AppealStatus | ''>('PENDING')
const targetType = ref<AppealTargetType | ''>('')
const page = ref(1)
const size = 20
const total = ref(0)
const loading = ref(true)
const error = ref('')
const selected = ref<ContentAppeal | null>(null)
const remark = ref('')
const acting = ref(false)
const handleError = ref('')
const success = ref('')
let loadVersion = 0

const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const statusText: Record<AppealStatus, string> = {
  PENDING: '待处理',
  ACCEPTED: '申诉通过',
  REJECTED: '申诉未通过',
}
const targetText: Record<AppealTargetType, string> = {
  WORK: '作品',
  ARCHIVE: '档案',
  COURSE: '课程',
}
const targetStatusText: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待审核',
  APPROVED: '审核通过',
  PUBLISHED: '已公开',
  REJECTED: '已驳回',
}

function errorText(cause: unknown, fallback: string) {
  if (axios.isAxiosError(cause)) {
    const message = cause.response?.data?.message as string | undefined
    if (message) return message
    if (cause.response?.status === 401) return '登录状态已失效，请重新登录。'
    if (cause.response?.status === 403) return '当前账号没有申诉复审权限。'
  }
  return fallback
}

function formatDate(value: string | null) {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

function currentTargetStatus(item: ContentAppeal) {
  if (!item.currentTargetStatus) return '目标不存在或状态未知'
  return targetStatusText[item.currentTargetStatus] || item.currentTargetStatus
}

async function load() {
  const version = ++loadVersion
  loading.value = true
  error.value = ''
  try {
    const result = await fetchAdminAppeals({
      status: status.value || undefined,
      targetType: targetType.value || undefined,
      page: page.value,
      size,
    })
    if (version !== loadVersion) return
    records.value = result.records
    total.value = result.total

    if (selected.value) {
      const refreshed = result.records.find((item) => item.id === selected.value?.id)
      if (refreshed) selected.value = refreshed
    }

    const lastPage = Math.max(1, Math.ceil(result.total / size))
    if (!result.records.length && result.total > 0 && page.value > lastPage) {
      page.value = lastPage
      await load()
    }
  } catch (cause) {
    if (version !== loadVersion) return
    records.value = []
    total.value = 0
    error.value = errorText(cause, '申诉数据加载失败，请稍后重试。')
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function query() {
  if (acting.value) return
  page.value = 1
  selected.value = null
  handleError.value = ''
  success.value = ''
  void load()
}

function open(item: ContentAppeal) {
  if (acting.value) return
  selected.value = item
  remark.value = item.handleRemark ?? ''
  handleError.value = ''
  success.value = ''
}

function closeSelected() {
  if (acting.value) return
  selected.value = null
  handleError.value = ''
}

async function submit(decision: 'ACCEPTED' | 'REJECTED') {
  const current = selected.value
  if (!current || current.status !== 'PENDING' || acting.value) return

  const trimmedRemark = remark.value.trim()
  if (!trimmedRemark) {
    handleError.value = '处理备注不能为空，请填写核查依据与复审结论。'
    return
  }
  if (trimmedRemark.length > 1000) {
    handleError.value = '处理备注最多 1000 个字符。'
    return
  }

  acting.value = true
  handleError.value = ''
  success.value = ''
  try {
    const accepted = decision === 'ACCEPTED'
    const confirmed = await confirmDialog({
      title: accepted ? '确认通过申诉？' : '确认驳回申诉？',
      message: accepted
        ? `通过后，${targetText[current.targetType]}「${current.targetTitle || `#${current.targetId}`}」只会恢复为 PENDING（待审核），不会直接变为 APPROVED 或公开，仍需重新走原审核流程。`
        : `驳回后，该申诉将标记为未通过，${targetText[current.targetType]}「${current.targetTitle || `#${current.targetId}`}」维持驳回状态。处理结果不可重复提交。`,
      confirmText: accepted ? '确认通过并恢复待审核' : '确认驳回',
      cancelText: '取消',
      danger: !accepted,
    })
    if (!confirmed) return
    if (selected.value?.id !== current.id || selected.value.status !== 'PENDING') {
      handleError.value = '当前申诉详情已变化，请重新打开后再处理。'
      return
    }

    const updated = await handleContentAppeal(current.id, { status: decision, remark: trimmedRemark })
    selected.value = updated
    success.value = accepted
      ? '申诉已通过，目标内容已恢复为待审核（PENDING），需重新走原审核流程。'
      : '申诉已驳回，目标内容维持驳回状态。'
    await load()
  } catch (cause) {
    handleError.value = errorText(cause, '复审结果提交失败，请稍后重试。')
  } finally {
    acting.value = false
  }
}

async function changePage(next: number) {
  if (loading.value || acting.value || next < 1 || next > pages.value || next === page.value) return
  page.value = next
  selected.value = null
  handleError.value = ''
  success.value = ''
  await load()
}

watch(() => props.reloadKey, () => {
  if (!acting.value) void load()
}, { immediate: true })
</script>

<template>
  <div class="appeal-admin">
    <form class="filters" @submit.prevent="query">
      <label>
        <span>申诉状态</span>
        <select v-model="status" :disabled="acting" aria-label="申诉状态" @change="query">
          <option value="">全部状态</option>
          <option value="PENDING">待处理</option>
          <option value="ACCEPTED">申诉通过</option>
          <option value="REJECTED">申诉未通过</option>
        </select>
      </label>
      <label>
        <span>目标类型</span>
        <select v-model="targetType" :disabled="acting" aria-label="申诉目标类型" @change="query">
          <option value="">全部目标</option>
          <option value="WORK">作品</option>
          <option value="ARCHIVE">档案</option>
          <option value="COURSE">课程</option>
        </select>
      </label>
      <button type="submit" class="cy-btn" :disabled="acting">查询</button>
    </form>

    <p class="rule-note">
      通过申诉只会将目标内容恢复为 PENDING（待审核），不会直接设为 APPROVED 或公开，仍须重新走原审核流程；驳回申诉则维持目标驳回状态。
    </p>
    <p v-if="success" class="success" role="status">{{ success }}</p>

    <div v-if="loading" class="cy-card state" role="status">正在读取申诉…</div>
    <div v-else-if="error" class="cy-card state error" role="alert">
      <p>{{ error }}</p>
      <button type="button" class="cy-btn" @click="load">重试</button>
    </div>
    <div v-else-if="!records.length" class="cy-card state">当前筛选下没有申诉记录。</div>

    <div v-else class="appeal-list">
      <article v-for="item in records" :key="item.id" class="cy-card appeal-row">
        <header>
          <div>
            <span class="appeal-id">申诉 #{{ item.id }}</span>
            <h3>{{ item.targetTitle || `${targetText[item.targetType]} #${item.targetId}` }}</h3>
          </div>
          <span class="badge" :class="item.status.toLowerCase()">{{ statusText[item.status] }}</span>
        </header>
        <div class="summary-grid">
          <p><span>申诉人</span>{{ item.appellantNickname || '未知用户' }}（#{{ item.appellantId }}）</p>
          <p><span>目标</span>{{ targetText[item.targetType] }} #{{ item.targetId }}</p>
          <p><span>目标当前状态</span>{{ currentTargetStatus(item) }}</p>
          <p><span>提交时间</span>{{ formatDate(item.createdAt) }}</p>
        </div>
        <p class="reason-preview">{{ item.reason }}</p>
        <button type="button" class="cy-btn open-button" :disabled="acting" @click="open(item)">
          {{ item.status === 'PENDING' ? '复审处理' : '查看详情' }}
        </button>
      </article>
    </div>

    <section v-if="selected" class="cy-card handle-panel" aria-labelledby="appeal-handle-title">
      <div class="handle-head">
        <h3 id="appeal-handle-title">申诉 #{{ selected.id }} 复审详情</h3>
        <button type="button" class="close" :disabled="acting" @click="closeSelected">关闭</button>
      </div>

      <dl class="detail-grid">
        <div><dt>申诉人</dt><dd>{{ selected.appellantNickname || '未知用户' }}（#{{ selected.appellantId }}）</dd></div>
        <div><dt>申诉目标</dt><dd>{{ targetText[selected.targetType] }} #{{ selected.targetId }}</dd></div>
        <div><dt>目标标题</dt><dd>{{ selected.targetTitle || '目标不存在或标题未知' }}</dd></div>
        <div><dt>目标当前状态</dt><dd>{{ currentTargetStatus(selected) }}</dd></div>
        <div><dt>提交时间</dt><dd>{{ formatDate(selected.createdAt) }}</dd></div>
        <div><dt>证据数量</dt><dd>{{ selected.evidenceUrls.length }} 条</dd></div>
      </dl>

      <section class="detail-section">
        <h4>申诉理由</h4>
        <p>{{ selected.reason }}</p>
      </section>
      <section class="detail-section">
        <h4>证据链接</h4>
        <p v-if="!selected.evidenceUrls.length" class="muted">申诉人未提交证据链接。</p>
        <ol v-else class="evidence-list">
          <li v-for="(url, index) in selected.evidenceUrls" :key="`${selected.id}-${index}`">
            <a
              v-if="safeEvidenceUrl(url)"
              :href="safeEvidenceUrl(url) || undefined"
              target="_blank"
              rel="noopener noreferrer"
            >证据 {{ index + 1 }}<small>{{ url }}</small></a>
            <span v-else class="invalid-link">证据 {{ index + 1 }}：链接无效或不安全，已禁止打开</span>
          </li>
        </ol>
      </section>

      <template v-if="selected.status === 'PENDING'">
        <label class="remark-label" for="appeal-handle-remark">处理备注 <span>必填</span></label>
        <textarea
          id="appeal-handle-remark"
          v-model="remark"
          rows="5"
          maxlength="1000"
          :disabled="acting"
          placeholder="填写核查依据、复审结论及需要申诉人知悉的事项"
        />
        <div class="count">{{ remark.length }} / 1000</div>
        <p v-if="handleError" class="error handle-error" role="alert">{{ handleError }}</p>
        <div class="handle-actions">
          <button type="button" class="cy-btn-solid" :disabled="acting" @click="submit('ACCEPTED')">
            {{ acting ? '确认或提交中…' : '通过并恢复待审核' }}
          </button>
          <button type="button" class="cy-btn reject-button" :disabled="acting" @click="submit('REJECTED')">
            {{ acting ? '确认或提交中…' : '驳回并维持原状' }}
          </button>
        </div>
      </template>

      <div v-else class="handled" :class="selected.status.toLowerCase()">
        <strong>{{ statusText[selected.status] }}</strong>
        <p v-if="selected.status === 'ACCEPTED'">已恢复待审核，需重新走原审核。</p>
        <p v-else>维持驳回。</p>
        <p><span>处理备注：</span>{{ selected.handleRemark || '—' }}</p>
        <small>
          {{ selected.handlerNickname || `管理员 #${selected.handledBy}` }} · {{ formatDate(selected.handledAt) }}
        </small>
      </div>
    </section>

    <nav v-if="total > size" class="pager" aria-label="管理端申诉分页">
      <button type="button" class="cy-btn" :disabled="loading || acting || page <= 1" @click="changePage(page - 1)">上一页</button>
      <span>{{ page }} / {{ pages }} · 共 {{ total }} 条</span>
      <button type="button" class="cy-btn" :disabled="loading || acting || page >= pages" @click="changePage(page + 1)">下一页</button>
    </nav>
  </div>
</template>

<style scoped>
.filters { display: flex; align-items: end; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
.filters label { display: grid; gap: 5px; color: var(--dai-soft); font-size: 12px; }
select,textarea { box-sizing: border-box; padding: 9px 11px; border: 1px solid var(--line); border-radius: 0; background: var(--paper); color: var(--ink); font: inherit; }
select:focus,textarea:focus { border-color: var(--dai); outline: 1px solid var(--dai); }
.filters button,.open-button,.handle-actions button { cursor: pointer; }
button:disabled { opacity: .5; cursor: not-allowed; }
.rule-note { color: var(--dai-soft); font-size: 12px; line-height: 1.75; }
.success { padding: 11px 13px; border-left: 3px solid var(--dai); background: var(--paper-2); color: var(--dai); font-size: 13px; line-height: 1.7; }
.state { min-height: 160px; display: grid; place-content: center; justify-items: center; gap: 12px; padding: 24px; color: var(--dai-soft); text-align: center; }
.state p { margin: 0; }
.error { color: var(--cinnabar); }
.appeal-list { display: grid; gap: 12px; }
.appeal-row { padding: 18px; }
.appeal-row header { display: flex; justify-content: space-between; gap: 14px; }
.appeal-id { color: var(--dai-soft); font-size: 12px; }
.appeal-row h3 { margin: 5px 0 0; font-family: var(--serif); font-size: 19px; overflow-wrap: anywhere; }
.badge { flex-shrink: 0; align-self: flex-start; padding: 3px 8px; border: 1px solid var(--line); font-size: 12px; white-space: nowrap; }
.badge.pending { color: #967038; border-color: #b78945; }
.badge.accepted { color: var(--dai); border-color: var(--dai); }
.badge.rejected { color: var(--cinnabar); border-color: var(--cinnabar); }
.summary-grid { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 8px 20px; margin-top: 15px; }
.summary-grid p { margin: 0; color: var(--ink-2); font-size: 12px; overflow-wrap: anywhere; }
.summary-grid span { margin-right: 8px; color: var(--dai-soft); }
.reason-preview { margin: 14px 0; color: var(--ink-2); font-size: 13px; line-height: 1.75; white-space: pre-wrap; overflow-wrap: anywhere; }
.handle-panel { display: grid; gap: 15px; margin-top: 16px; padding: 20px; scroll-margin-top: 90px; }
.handle-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.handle-head h3 { margin: 0; font-family: var(--serif); }
.close { border: 0; background: none; color: var(--dai); cursor: pointer; }
.detail-grid { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 12px 20px; margin: 0; }
.detail-grid div { min-width: 0; }
dt { margin-bottom: 4px; color: var(--dai-soft); font-size: 11px; }
dd { margin: 0; color: var(--ink-2); font-size: 13px; overflow-wrap: anywhere; }
.detail-section { padding-top: 13px; border-top: 1px solid var(--line); }
.detail-section h4 { margin: 0 0 7px; font-size: 13px; }
.detail-section p { margin: 0; color: var(--ink-2); font-size: 13px; line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
.detail-section .muted { color: var(--dai-soft); }
.evidence-list { display: grid; gap: 8px; margin: 0; padding-left: 21px; }
.evidence-list li { padding-left: 3px; overflow-wrap: anywhere; }
.evidence-list a { display: inline-flex; flex-wrap: wrap; gap: 8px; color: var(--dai); font-size: 13px; }
.evidence-list small { color: var(--dai-soft); overflow-wrap: anywhere; }
.invalid-link { color: var(--cinnabar); font-size: 12px; }
.remark-label { margin-top: 2px; color: var(--ink-2); font-size: 13px; }
.remark-label span { color: var(--cinnabar); font-size: 12px; }
.handle-panel textarea { width: 100%; margin-top: -8px; line-height: 1.65; resize: vertical; }
.count { margin-top: -12px; color: var(--dai-soft); font-size: 11px; text-align: right; }
.handle-error { margin: 0; font-size: 13px; line-height: 1.7; }
.handle-actions { display: flex; flex-wrap: wrap; gap: 10px; }
.reject-button { border-color: var(--cinnabar); color: var(--cinnabar); }
.handled { padding: 14px; border-left: 3px solid var(--dai); background: var(--paper-2); }
.handled.rejected { border-left-color: var(--cinnabar); }
.handled strong { font-size: 14px; }
.handled p { margin: 7px 0 0; color: var(--ink-2); font-size: 13px; line-height: 1.75; white-space: pre-wrap; overflow-wrap: anywhere; }
.handled p span { color: var(--dai-soft); }
.handled small { display: block; margin-top: 8px; color: var(--dai-soft); }
.pager { display: flex; justify-content: center; align-items: center; flex-wrap: wrap; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }
.pager button { cursor: pointer; }
@media(max-width:700px){.filters{align-items:stretch}.filters label{flex:1;min-width:130px}.filters select{width:100%}.filters button{flex:1}.summary-grid,.detail-grid{grid-template-columns:1fr}.appeal-row,.handle-panel{padding:16px}.evidence-list a{display:flex;flex-direction:column;gap:2px}.handle-actions{display:grid}.handle-actions button{width:100%}}
@media(max-width:420px){.appeal-row header{flex-direction:column}.badge{align-self:flex-start}.handle-head{align-items:flex-start}.pager{gap:9px}}
</style>
