<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import axios from 'axios'
import PageHero from '@/components/PageHero.vue'
import { fetchMyAppeals, safeEvidenceUrl, type ContentAppeal } from '@/api/appeal'

const records = ref<ContentAppeal[]>([])
const page = ref(1)
const size = 10
const total = ref(0)
const loading = ref(true)
const error = ref('')
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const statusText: Record<ContentAppeal['status'], string> = {
  PENDING: '待处理',
  ACCEPTED: '申诉通过',
  REJECTED: '申诉未通过',
}
const targetText: Record<ContentAppeal['targetType'], string> = {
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

function formatDate(value: string | null) {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

function appealResultText(item: ContentAppeal) {
  if (item.status === 'ACCEPTED') return '已恢复待审核，需重新走原审核'
  if (item.status === 'REJECTED') return '维持驳回'
  return '等待管理员复审'
}

function currentTargetStatus(item: ContentAppeal) {
  if (!item.currentTargetStatus) return '目标不存在或状态未知'
  return targetStatusText[item.currentTargetStatus] || item.currentTargetStatus
}

function publicTargetPath(item: ContentAppeal) {
  if (item.targetType === 'WORK' && item.currentTargetStatus === 'APPROVED') {
    return `/gallery/${item.targetId}`
  }
  if (item.targetType === 'ARCHIVE' && item.currentTargetStatus === 'PUBLISHED') {
    return `/archives/${item.targetId}`
  }
  if (item.targetType === 'COURSE' && item.currentTargetStatus === 'PUBLISHED') {
    return `/courses/${item.targetId}`
  }
  return ''
}

async function load() {
  if (loading.value && records.value.length) return
  loading.value = true
  error.value = ''
  try {
    const result = await fetchMyAppeals(page.value, size)
    records.value = result.records
    total.value = result.total
    const lastPage = Math.max(1, Math.ceil(result.total / size))
    if (!result.records.length && result.total > 0 && page.value > lastPage) {
      page.value = lastPage
      await load()
    }
  } catch (cause) {
    records.value = []
    total.value = 0
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message || '申诉记录加载失败，请稍后重试。'
      : '申诉记录加载失败，请检查网络后重试。'
  } finally {
    loading.value = false
  }
}

async function changePage(next: number) {
  if (loading.value || next < 1 || next > pages.value || next === page.value) return
  page.value = next
  await load()
}

onMounted(() => { void load() })
</script>

<template>
  <div>
    <PageHero
      eyebrow="申诉 / APPEALS"
      title="我的申诉"
      description="查看作品、课程或档案的申诉进度与复审意见。申诉通过后仅恢复待审核，仍需重新走原审核流程。"
    />
    <main class="cy-container appeals-main">
      <div class="toolbar"><RouterLink to="/notifications" class="cy-btn">返回消息中心</RouterLink></div>

      <div v-if="loading" class="cy-card state" role="status">正在读取申诉记录…</div>
      <div v-else-if="error" class="cy-card state error" role="alert">
        <p>{{ error }}</p>
        <button type="button" class="cy-btn" @click="load">重试</button>
      </div>
      <div v-else-if="!records.length" class="cy-card state">
        <strong>还没有申诉记录</strong>
        <p>只有被驳回且属于自己的内容可以提交申诉，请从对应内容管理入口发起。</p>
      </div>

      <div v-else class="appeal-list">
        <article v-for="item in records" :key="item.id" class="cy-card appeal-card">
          <header class="appeal-head">
            <div>
              <span class="target">申诉 #{{ item.id }} · {{ targetText[item.targetType] }} #{{ item.targetId }}</span>
              <h2>{{ item.targetTitle || `${targetText[item.targetType]} #${item.targetId}` }}</h2>
            </div>
            <span class="status" :class="item.status.toLowerCase()">{{ statusText[item.status] }}</span>
          </header>

          <section class="reason-section">
            <h3>申诉理由</h3>
            <p>{{ item.reason }}</p>
          </section>

          <section class="evidence-section">
            <h3>证据链接</h3>
            <p v-if="!item.evidenceUrls.length" class="muted">未提交证据链接</p>
            <ol v-else>
              <li v-for="(url, index) in item.evidenceUrls" :key="`${item.id}-${index}`">
                <a
                  v-if="safeEvidenceUrl(url)"
                  :href="safeEvidenceUrl(url) || undefined"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="evidence-link"
                >
                  <span>证据 {{ index + 1 }}</span>
                  <small>{{ url }}</small>
                </a>
                <span v-else class="invalid-link">证据 {{ index + 1 }}：链接无效或不安全，已禁止打开</span>
              </li>
            </ol>
          </section>

          <section class="result" :class="item.status.toLowerCase()">
            <strong>{{ appealResultText(item) }}</strong>
            <p><span>处理意见：</span>{{ item.handleRemark || '管理员尚未提交处理意见。' }}</p>
            <small v-if="item.handledAt">
              {{ item.handlerNickname || `管理员 #${item.handledBy}` }} · {{ formatDate(item.handledAt) }}
            </small>
          </section>

          <dl>
            <div><dt>目标当前状态</dt><dd>{{ currentTargetStatus(item) }}</dd></div>
            <div><dt>提交时间</dt><dd>{{ formatDate(item.createdAt) }}</dd></div>
            <div><dt>处理时间</dt><dd>{{ formatDate(item.handledAt) }}</dd></div>
          </dl>

          <RouterLink v-if="publicTargetPath(item)" class="target-link" :to="publicTargetPath(item)">
            查看公开内容 →
          </RouterLink>
          <span v-else class="private-note">目标当前不可公开访问，不提供详情链接。</span>
        </article>
      </div>

      <nav v-if="total > size" class="pager" aria-label="申诉记录分页">
        <button type="button" class="cy-btn" :disabled="loading || page <= 1" @click="changePage(page - 1)">上一页</button>
        <span>{{ page }} / {{ pages }} · 共 {{ total }} 条</span>
        <button type="button" class="cy-btn" :disabled="loading || page >= pages" @click="changePage(page + 1)">下一页</button>
      </nav>
    </main>
  </div>
</template>

<style scoped>
.appeals-main { padding-bottom: 72px; }
.toolbar { display: flex; justify-content: flex-end; margin-bottom: 18px; }
.appeal-list { display: grid; gap: 16px; }
.appeal-card { padding: 22px; }
.appeal-head { display: flex; justify-content: space-between; gap: 16px; }
.target { color: var(--dai-soft); font-size: 12px; }
h2 { margin: 7px 0 0; font-family: var(--serif); font-size: 21px; overflow-wrap: anywhere; }
h3 { margin: 0 0 7px; color: var(--ink-2); font-size: 13px; font-weight: 600; }
.status { flex-shrink: 0; align-self: flex-start; padding: 4px 10px; border: 1px solid var(--line); font-size: 12px; white-space: nowrap; }
.status.pending { color: #967038; border-color: #b78945; }
.status.accepted { color: var(--dai); border-color: var(--dai); }
.status.rejected { color: var(--cinnabar); border-color: var(--cinnabar); }
.reason-section,.evidence-section { margin-top: 18px; }
.reason-section p { margin: 0; color: var(--ink-2); line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
.muted,.private-note { color: var(--dai-soft); font-size: 12px; }
.evidence-section ol { display: grid; gap: 7px; margin: 0; padding-left: 22px; }
.evidence-section li { padding-left: 3px; overflow-wrap: anywhere; }
.evidence-link { display: inline-flex; flex-wrap: wrap; gap: 7px; color: var(--dai); font-size: 13px; }
.evidence-link small { color: var(--dai-soft); overflow-wrap: anywhere; }
.invalid-link { color: var(--cinnabar); font-size: 12px; }
.result { margin: 18px 0 0; padding: 14px 15px; border-left: 3px solid #b78945; background: var(--paper-2); }
.result.accepted { border-left-color: var(--dai); }
.result.rejected { border-left-color: var(--cinnabar); }
.result strong { font-size: 14px; }
.result p { margin: 7px 0 0; color: var(--ink-2); line-height: 1.75; white-space: pre-wrap; overflow-wrap: anywhere; }
.result p span { color: var(--dai-soft); }
.result small { display: block; margin-top: 7px; color: var(--dai-soft); }
dl { display: flex; flex-wrap: wrap; gap: 12px 24px; margin: 16px 0; }
dl div { display: flex; gap: 8px; font-size: 12px; }
dt { color: var(--dai-soft); }
dd { margin: 0; }
.target-link { color: var(--dai); font-size: 13px; }
.state { min-height: 220px; display: grid; place-content: center; justify-items: center; gap: 10px; padding: 28px; text-align: center; color: var(--dai-soft); }
.state strong { color: var(--ink); font-family: var(--serif); font-size: 22px; }
.state p { max-width: 520px; margin: 0; line-height: 1.7; }
.error { color: var(--cinnabar); }
.pager { display: flex; align-items: center; justify-content: center; flex-wrap: wrap; gap: 14px; margin-top: 22px; color: var(--dai-soft); font-size: 12px; }
.pager button,.state button { cursor: pointer; }
.pager button:disabled { cursor: not-allowed; opacity: .5; }
@media(max-width:560px){.appeal-head{flex-direction:column}.appeal-card{padding:17px}.status{align-self:flex-start}dl{display:grid;gap:9px}.evidence-link{display:flex;flex-direction:column;gap:2px}.pager{gap:10px}}
</style>
