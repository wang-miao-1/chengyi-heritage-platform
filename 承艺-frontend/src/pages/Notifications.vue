<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import axios from 'axios'
import PageHero from '@/components/PageHero.vue'
import {
  fetchNotifications, markAllNotificationsRead, markNotificationRead,
  type NotificationItem,
} from '@/api/notification'

const router = useRouter()
const records = ref<NotificationItem[]>([])
const page = ref(1)
const size = 20
const total = ref(0)
const loading = ref(true)
const error = ref('')
const acting = ref<number | 'all' | null>(null)
const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const typeText: Record<string, string> = {
  SYSTEM: '系统', AUDIT: '审核', BOOKING: '预约', COMMENT: '评论', MASTER_REVIEW: '传承人复核', REPORT: '举报反馈',
}

function errorText(cause: unknown) {
  return axios.isAxiosError(cause) ? cause.response?.data?.message || '通知加载失败，请稍后重试' : '通知加载失败，请稍后重试'
}
function formatDate(value: string) { return new Date(value).toLocaleString('zh-CN') }
function targetPath(item: NotificationItem) {
  if (!item.targetType || !item.targetId) return null
  if (item.targetType === 'WORK') return `/gallery/${item.targetId}`
  if (item.targetType === 'ARCHIVE') return `/archives/${item.targetId}`
  if (item.targetType === 'COURSE') return `/courses/${item.targetId}`
  if (item.targetType === 'POST') return '/posts'
  if (item.targetType === 'BOOKING') return '/bookings'
  if (item.targetType === 'REPORT') return '/reports/mine'
  return null
}
function changed() { window.dispatchEvent(new Event('cy:notification-change')) }

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await fetchNotifications(page.value, size)
    records.value = result.records
    total.value = result.total
  } catch (cause) { error.value = errorText(cause) } finally { loading.value = false }
}
async function read(item: NotificationItem, navigate = false) {
  if (acting.value !== null) return
  acting.value = item.id
  error.value = ''
  try {
    if (!item.readAt) item.readAt = (await markNotificationRead(item.id)).readAt
    changed()
    const path = targetPath(item)
    if (navigate && path) await router.push(path)
  } catch (cause) { error.value = errorText(cause) } finally { acting.value = null }
}
async function readAll() {
  if (acting.value !== null) return
  acting.value = 'all'
  try {
    await markAllNotificationsRead()
    records.value.forEach((item) => { if (!item.readAt) item.readAt = new Date().toISOString() })
    changed()
  } catch (cause) { error.value = errorText(cause) } finally { acting.value = null }
}
async function changePage(next: number) { page.value = next; await load() }
onMounted(() => { void load() })
</script>

<template>
  <div class="notifications-page">
    <PageHero eyebrow="消息 / NOTIFICATIONS" title="站内消息" description="作品审核、预约进度、评论回复、传承人复核与举报处理结果，都会在这里留下记录。" />
    <main class="cy-container notification-main">
      <div class="toolbar">
        <RouterLink to="/reports/mine" class="cy-btn">我的举报</RouterLink>
        <button type="button" class="cy-btn" :disabled="acting !== null || !records.some((item) => !item.readAt)" @click="readAll">
          {{ acting === 'all' ? '处理中…' : '全部标为已读' }}
        </button>
      </div>
      <p v-if="error" class="error" role="alert">{{ error }} <button type="button" @click="load">重试</button></p>
      <div v-if="loading" class="cy-card state" aria-busy="true">正在读取消息…</div>
      <div v-else-if="!records.length" class="cy-card state">
        <strong>暂无站内消息</strong><p>参与课程、发布作品或预约传承人后，业务进展会在这里通知你。</p>
      </div>
      <div v-else class="notification-list">
        <article v-for="item in records" :key="item.id" class="cy-card notification" :class="{ unread: !item.readAt }">
          <div class="meta"><span>{{ typeText[item.type] || item.type }}</span><time>{{ formatDate(item.createdAt) }}</time></div>
          <h2>{{ item.title }}</h2>
          <p>{{ item.content }}</p>
          <div class="item-actions">
            <button v-if="targetPath(item)" type="button" class="cy-btn-solid" :disabled="acting !== null" @click="read(item, true)">查看相关业务</button>
            <button v-if="!item.readAt" type="button" class="cy-btn" :disabled="acting !== null" @click="read(item)">标为已读</button>
            <span v-else>已读</span>
          </div>
        </article>
      </div>
      <nav v-if="total > size" class="pager" aria-label="消息分页">
        <button type="button" class="cy-btn" :disabled="page <= 1 || loading" @click="changePage(page - 1)">上一页</button>
        <span>{{ page }} / {{ pages }} · 共 {{ total }} 条</span>
        <button type="button" class="cy-btn" :disabled="page >= pages || loading" @click="changePage(page + 1)">下一页</button>
      </nav>
    </main>
  </div>
</template>

<style scoped>
.notification-main { padding-bottom: 72px; }
.toolbar { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 10px; margin-bottom: 18px; }
.toolbar button, .item-actions button { cursor: pointer; }
.notification-list { display: grid; gap: 12px; }
.notification { position: relative; padding: 20px 22px; }
.notification.unread { border-color: var(--cinnabar-soft); background: rgba(166, 75, 60, .035); }
.notification.unread::before { position: absolute; top: 22px; left: 0; width: 3px; height: 28px; background: var(--cinnabar); content: ''; }
.meta { display: flex; justify-content: space-between; gap: 12px; color: var(--dai-soft); font-size: 12px; }
.meta span { color: var(--cinnabar); letter-spacing: .08em; }
h2 { margin: 10px 0 8px; font-family: var(--serif); font-size: 19px; }
.notification p { margin: 0; color: var(--ink-2); line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
.item-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 9px; margin-top: 15px; }
.item-actions span { color: var(--dai-soft); font-size: 12px; }
.state { min-height: 220px; display: grid; place-content: center; gap: 8px; padding: 28px; color: var(--dai-soft); text-align: center; }
.state strong { color: var(--ink); font-family: var(--serif); font-size: 22px; }
.state p { max-width: 480px; margin: 0; line-height: 1.8; }
.error { padding: 12px 16px; border-left: 3px solid var(--cinnabar); color: var(--cinnabar); }
.error button { border: 0; background: none; color: inherit; text-decoration: underline; cursor: pointer; }
.pager { display: flex; justify-content: center; align-items: center; gap: 14px; margin-top: 22px; color: var(--dai-soft); font-size: 13px; }
button:disabled { opacity: .45; cursor: not-allowed; }
@media (max-width: 560px) { .notification { padding: 17px; } .meta { flex-direction: column; gap: 4px; } .toolbar { justify-content: stretch; } .toolbar > * { flex: 1; text-align: center; } }
</style>
