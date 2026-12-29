<script setup lang="ts">
import { computed } from 'vue'
import type { ContentPost } from '@/api/admin-content'
import { formatDate, totalPages } from './shared'

const props = defineProps<{
  posts: ContentPost[]
  page: number
  total: number
  filter: string
}>()

const emit = defineEmits<{
  (e: 'update:filter', value: string): void
  (e: 'filter-change'): void
  (e: 'page', next: number): void
  (e: 'open-audit', kind: 'post', id: number, title: string, approved: boolean): void
  (e: 'toggle', post: ContentPost): void
}>()

const statusText: Record<string, string> = {
  DRAFT: '草稿', PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回',
  PUBLISHED: '已公开', HIDDEN: '已隐藏', ACTIVE: '正常', INACTIVE: '已停用',
  RUNNING: '执行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消',
}

const filterModel = computed({
  get: () => props.filter,
  set: (value: string) => emit('update:filter', value),
})
</script>

<template>
  <div class="filters"><select v-model="filterModel" @change="emit('filter-change')"><option value="PENDING">待审核</option><option value="PUBLISHED">已公开</option><option value="HIDDEN">已隐藏</option><option value="REJECTED">已驳回</option><option value="">全部</option></select></div>
  <div v-if="!posts.length" class="cy-card state">当前筛选下没有动态。</div>
  <div v-else class="record-list"><article v-for="post in posts" :key="post.id" class="cy-card record">
    <img v-if="post.imageUrls?.length" class="thumb" :src="post.imageUrls[0]" alt="动态图片" /><div v-else class="thumb fallback">动态</div>
    <div class="record-main"><h3>{{ post.author?.nickname || `用户 #${post.userId}` }} <span v-if="post.topic"># {{ post.topic }}</span></h3><p class="clamp">{{ post.content }}</p><p>{{ formatDate(post.createdAt) }} · 赞 {{ post.likeCount }} / 评 {{ post.commentCount }}</p><p v-if="post.reviewRemark" class="remark">审核意见：{{ post.reviewRemark }}</p></div>
    <span class="badge" :class="post.status.toLowerCase()">{{ statusText[post.status] }}</span>
    <div class="actions"><template v-if="post.status === 'PENDING'"><button class="cy-btn-solid" @click="emit('open-audit', 'post', post.id, `动态 #${post.id}`, true)">通过</button><button class="cy-btn danger" @click="emit('open-audit', 'post', post.id, `动态 #${post.id}`, false)">驳回</button></template><button v-if="post.status === 'PUBLISHED' || post.status === 'HIDDEN'" class="cy-btn" :class="{ danger: post.status === 'PUBLISHED' }" @click="emit('toggle', post)">{{ post.status === 'PUBLISHED' ? '隐藏' : '公开' }}</button></div>
  </article></div>
  <nav class="pager"><button class="cy-btn" :disabled="page <= 1" @click="emit('page', page - 1)">上一页</button><span>{{ page }} / {{ totalPages(total) }} · 共 {{ total }} 条</span><button class="cy-btn" :disabled="page >= totalPages(total)" @click="emit('page', page + 1)">下一页</button></nav>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.filters, .toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 13px; }
.filters { justify-content: flex-start; }
.record-list { display: flex; flex-direction: column; gap: 10px; }
.record { display: flex; align-items: center; gap: 14px; padding: 13px 15px; }
.record-main { flex: 1; min-width: 160px; }
.record-main h3 { margin: 0 0 5px; font-size: 15px; }
.record-main h3 span { margin-left: 8px; color: var(--dai-soft); font-size: 12px; font-weight: 400; }
.record-main p { margin: 2px 0; color: var(--dai-soft); font-size: 12px; line-height: 1.6; overflow-wrap: anywhere; }
.record-main .remark { color: var(--cinnabar); }
.thumb { width: 68px; height: 68px; flex: 0 0 auto; object-fit: cover; border: 1px solid var(--line); }
.fallback { display: grid; place-items: center; background: #eee8dc; color: var(--dai-soft); font-size: 12px; }
.clamp { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 12px; white-space: nowrap; }
.badge.active, .badge.approved, .badge.published, .badge.success { border-color: var(--dai); color: var(--dai); }
.badge.pending, .badge.running { border-color: #b78945; color: #967038; }
.badge.inactive, .badge.rejected, .badge.failed, .badge.hidden { border-color: var(--cinnabar); color: var(--cinnabar); }
.actions { display: flex; gap: 7px; align-items: center; flex-wrap: wrap; }
.actions .cy-btn, .actions .cy-btn-solid { min-height: 32px; padding: 5px 11px; font-size: 12px; cursor: pointer; }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.pager { display: flex; align-items: center; justify-content: center; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }
.pager .cy-btn { cursor: pointer; }
.pager button:disabled { opacity: .4; cursor: not-allowed; }
@media (max-width: 1100px) {
  .record { align-items: flex-start; flex-wrap: wrap; }
  .record-main { min-width: 240px; }
}
</style>
