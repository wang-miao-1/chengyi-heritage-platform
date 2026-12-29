<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import axios from 'axios'
import PageHero from '@/components/PageHero.vue'
import { fetchMyReports, type ContentReport } from '@/api/report'

const records = ref<ContentReport[]>([])
const page = ref(1)
const size = 20
const total = ref(0)
const loading = ref(true)
const error = ref('')
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const statusText: Record<string, string> = { PENDING: '待处理', RESOLVED: '已处理', REJECTED: '未成立' }
const targetText: Record<string, string> = { WORK: '作品', ARCHIVE: '档案', COURSE: '课程', POST: '动态' }
function formatDate(value: string | null) { return value ? new Date(value).toLocaleString('zh-CN') : '—' }
function targetPath(item: ContentReport) {
  if (item.targetType === 'WORK') return `/gallery/${item.targetId}`
  if (item.targetType === 'ARCHIVE') return `/archives/${item.targetId}`
  if (item.targetType === 'COURSE') return `/courses/${item.targetId}`
  return '/posts'
}
async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await fetchMyReports(page.value, size)
    records.value = result.records
    total.value = result.total
  } catch (cause) {
    error.value = axios.isAxiosError(cause) ? cause.response?.data?.message || '举报记录加载失败' : '举报记录加载失败'
  } finally { loading.value = false }
}
async function changePage(next: number) { page.value = next; await load() }
onMounted(() => { void load() })
</script>

<template>
  <div>
    <PageHero eyebrow="反馈 / REPORTS" title="我的举报" description="查看举报受理进度与管理员处理意见。举报不会自动隐藏被举报内容。" />
    <main class="cy-container reports-main">
      <div class="toolbar"><RouterLink to="/notifications" class="cy-btn">返回消息中心</RouterLink></div>
      <div v-if="loading" class="cy-card state">正在读取举报记录…</div>
      <div v-else-if="error" class="cy-card state error" role="alert"><p>{{ error }}</p><button class="cy-btn" @click="load">重试</button></div>
      <div v-else-if="!records.length" class="cy-card state"><strong>还没有举报记录</strong><p>如发现侵权、虚假或不适内容，可从作品详情页提交举报。</p></div>
      <div v-else class="report-list">
        <article v-for="item in records" :key="item.id" class="cy-card report-card">
          <div class="report-head"><div><span class="target">{{ targetText[item.targetType] }} #{{ item.targetId }}</span><h2>{{ item.reason }}</h2></div><span class="status" :class="item.status.toLowerCase()">{{ statusText[item.status] }}</span></div>
          <p v-if="item.description" class="description">{{ item.description }}</p>
          <dl><div><dt>提交时间</dt><dd>{{ formatDate(item.createdAt) }}</dd></div><div><dt>处理时间</dt><dd>{{ formatDate(item.handledAt) }}</dd></div></dl>
          <div v-if="item.handleRemark" class="remark"><strong>处理意见</strong><p>{{ item.handleRemark }}</p></div>
          <RouterLink class="target-link" :to="targetPath(item)">查看被举报内容 →</RouterLink>
        </article>
      </div>
      <nav v-if="total > size" class="pager"><button class="cy-btn" :disabled="page <= 1" @click="changePage(page - 1)">上一页</button><span>{{ page }} / {{ pages }}</span><button class="cy-btn" :disabled="page >= pages" @click="changePage(page + 1)">下一页</button></nav>
    </main>
  </div>
</template>

<style scoped>
.reports-main { padding-bottom: 72px; }.toolbar { display: flex; justify-content: flex-end; margin-bottom: 18px; }.report-list { display: grid; gap: 14px; }.report-card { padding: 22px; }.report-head { display: flex; justify-content: space-between; gap: 16px; }.target { color: var(--dai-soft); font-size: 12px; }h2 { margin: 7px 0 0; font-family: var(--serif); font-size: 20px; }.status { flex-shrink: 0; align-self: flex-start; padding: 4px 10px; border: 1px solid var(--line); font-size: 12px; }.status.pending { color: #967038; border-color: #b78945; }.status.resolved { color: var(--dai); border-color: var(--dai); }.status.rejected { color: var(--cinnabar); border-color: var(--cinnabar); }.description, .remark p { color: var(--ink-2); line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }dl { display: flex; flex-wrap: wrap; gap: 24px; margin: 16px 0; }dl div { display: flex; gap: 8px; font-size: 12px; }dt { color: var(--dai-soft); }dd { margin: 0; }.remark { margin: 14px 0; padding: 13px 15px; background: var(--paper-2); }.remark strong { font-size: 13px; }.remark p { margin: 6px 0 0; }.target-link { color: var(--dai); font-size: 13px; }.state { min-height: 220px; display: grid; place-content: center; justify-items: center; gap: 10px; padding: 28px; text-align: center; color: var(--dai-soft); }.state strong { color: var(--ink); font-family: var(--serif); font-size: 22px; }.state p { margin: 0; }.error { color: var(--cinnabar); }.pager { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 22px; }.pager button, .state button { cursor: pointer; }@media(max-width:560px){.report-head{flex-direction:column}.report-card{padding:17px}}
</style>
