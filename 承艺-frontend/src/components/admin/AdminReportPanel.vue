<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import axios from 'axios'
import { fetchAdminReports, handleContentReport, type ContentReport } from '@/api/report'

const props = defineProps<{ reloadKey: number }>()
const records = ref<ContentReport[]>([])
const status = ref('PENDING')
const targetType = ref('')
const targetId = ref('')
const page = ref(1)
const size = 20
const total = ref(0)
const loading = ref(true)
const error = ref('')
const selected = ref<ContentReport | null>(null)
const resultStatus = ref<'RESOLVED' | 'REJECTED'>('RESOLVED')
const remark = ref('')
const acting = ref(false)
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const statusText: Record<string, string> = { PENDING: '待处理', RESOLVED: '已处理', REJECTED: '未成立' }
const targetText: Record<string, string> = { WORK: '作品', ARCHIVE: '档案', COURSE: '课程', POST: '动态' }
function errorText(cause: unknown) { return axios.isAxiosError(cause) ? cause.response?.data?.message || '举报数据请求失败' : '举报数据请求失败' }
function formatDate(value: string | null) { return value ? new Date(value).toLocaleString('zh-CN') : '—' }
async function load() {
  loading.value = true
  error.value = ''
  try {
    const id = Number(targetId.value)
    const result = await fetchAdminReports({ status: status.value || undefined, targetType: targetType.value || undefined, targetId: targetId.value && Number.isInteger(id) && id > 0 ? id : undefined, page: page.value, size })
    records.value = result.records
    total.value = result.total
    if (selected.value) selected.value = records.value.find((item) => item.id === selected.value?.id) ?? null
  } catch (cause) { error.value = errorText(cause) } finally { loading.value = false }
}
function query() { page.value = 1; selected.value = null; void load() }
function open(item: ContentReport) { selected.value = item; resultStatus.value = 'RESOLVED'; remark.value = item.handleRemark ?? ''; error.value = '' }
async function submit() {
  if (!selected.value || acting.value || !remark.value.trim()) { if (!remark.value.trim()) error.value = '处理意见不能为空'; return }
  acting.value = true
  error.value = ''
  try {
    const updated = await handleContentReport(selected.value.id, { status: resultStatus.value, remark: remark.value.trim() })
    selected.value = updated
    await load()
  } catch (cause) { error.value = errorText(cause) } finally { acting.value = false }
}
async function changePage(next: number) { page.value = next; selected.value = null; await load() }
watch(() => props.reloadKey, () => { void load() }, { immediate: true })
</script>

<template>
  <div class="report-admin">
    <div class="filters">
      <select v-model="status" aria-label="举报状态" @change="query"><option value="">全部状态</option><option value="PENDING">待处理</option><option value="RESOLVED">已处理</option><option value="REJECTED">未成立</option></select>
      <select v-model="targetType" aria-label="举报对象类型" @change="query"><option value="">全部对象</option><option value="WORK">作品</option><option value="ARCHIVE">档案</option><option value="COURSE">课程</option><option value="POST">动态</option></select>
      <input v-model="targetId" type="number" min="1" step="1" placeholder="对象 ID（全部）" @keyup.enter="query" />
      <button type="button" class="cy-btn" @click="query">查询</button>
    </div>
    <p class="rule-note">处理结果仅记录治理结论并向举报人发送通知，不会自动隐藏内容；需要隐藏时请前往对应内容审核模块。</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <div v-if="loading" class="cy-card state">正在读取举报…</div>
    <div v-else-if="!records.length" class="cy-card state">当前筛选下没有举报记录。</div>
    <div v-else class="cy-card table-wrap"><table><thead><tr><th>编号 / 举报人</th><th>对象</th><th>原因与描述</th><th>状态</th><th>提交时间</th><th>操作</th></tr></thead><tbody><tr v-for="item in records" :key="item.id"><td><strong>#{{ item.id }}</strong><small>用户 #{{ item.reporterId }}</small></td><td>{{ targetText[item.targetType] }} #{{ item.targetId }}</td><td><strong>{{ item.reason }}</strong><small>{{ item.description || '未补充描述' }}</small></td><td><span class="badge" :class="item.status.toLowerCase()">{{ statusText[item.status] }}</span></td><td>{{ formatDate(item.createdAt) }}</td><td><button type="button" class="cy-btn" @click="open(item)">{{ item.status === 'PENDING' ? '处理' : '查看' }}</button></td></tr></tbody></table></div>
    <section v-if="selected" class="cy-card handle-panel">
      <div class="handle-head"><h3>举报 #{{ selected.id }} 处理详情</h3><button type="button" class="close" @click="selected = null">关闭</button></div>
      <p><strong>举报原因：</strong>{{ selected.reason }}</p><p><strong>具体描述：</strong>{{ selected.description || '未补充' }}</p>
      <template v-if="selected.status === 'PENDING'">
        <label>处理结果<select v-model="resultStatus"><option value="RESOLVED">举报成立，记录处理</option><option value="REJECTED">举报不成立</option></select></label>
        <label>处理意见<textarea v-model="remark" rows="4" maxlength="1000" placeholder="填写核查依据与处理结论，将发送给举报人" /></label>
        <button type="button" class="cy-btn-solid" :disabled="acting" @click="submit">{{ acting ? '提交中…' : '提交处理结果' }}</button>
      </template>
      <div v-else class="handled"><strong>{{ statusText[selected.status] }}</strong><p>{{ selected.handleRemark }}</p><small>{{ formatDate(selected.handledAt) }} · 管理员 #{{ selected.handledBy }}</small></div>
    </section>
    <nav v-if="total > size" class="pager"><button class="cy-btn" :disabled="page <= 1" @click="changePage(page - 1)">上一页</button><span>{{ page }} / {{ pages }} · 共 {{ total }} 条</span><button class="cy-btn" :disabled="page >= pages" @click="changePage(page + 1)">下一页</button></nav>
  </div>
</template>

<style scoped>
.filters { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }select,input,textarea { box-sizing: border-box; padding: 8px 10px; border: 1px solid var(--line); border-radius: 0; background: #fff; color: var(--ink); font: inherit; }input { width: 160px; }.rule-note { color: var(--dai-soft); font-size: 12px; line-height: 1.7; }.error { color: var(--cinnabar); }.state { min-height: 160px; display: grid; place-items: center; color: var(--dai-soft); }.table-wrap { overflow-x: auto; padding: 0; }table { width: 100%; border-collapse: collapse; font-size: 13px; }th { padding: 13px 14px; background: #f1eee7; color: var(--dai-soft); text-align: left; font-weight: 500; white-space: nowrap; }td { max-width: 320px; padding: 13px 14px; border-top: 1px solid var(--line); vertical-align: middle; }td strong,td small { display: block; }td small { margin-top: 4px; color: var(--dai-soft); overflow-wrap: anywhere; }.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); white-space: nowrap; }.badge.pending { color: #967038; border-color: #b78945; }.badge.resolved { color: var(--dai); }.badge.rejected { color: var(--cinnabar); }.handle-panel { display: grid; gap: 12px; margin-top: 16px; padding: 20px; }.handle-head { display: flex; justify-content: space-between; align-items: center; }.handle-head h3 { margin: 0; font-family: var(--serif); }.close { border: 0; background: none; color: var(--dai); cursor: pointer; }.handle-panel p { margin: 0; line-height: 1.7; }.handle-panel label { display: grid; gap: 6px; font-size: 13px; }.handle-panel button { justify-self: start; cursor: pointer; }.handled { padding: 14px; background: var(--paper-2); }.handled p { margin: 7px 0; }.handled small { color: var(--dai-soft); }.pager { display: flex; justify-content: center; align-items: center; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }@media(max-width:700px){.filters>*{flex:1;min-width:130px}.filters input{width:auto}}
</style>
