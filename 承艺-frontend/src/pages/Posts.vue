<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { createPost, deletePost, fetchPosts, fetchTopics, type Post, type Topic } from '@/api/community'
import { fetchInteractionStatus, toggleLike } from '@/api/interaction'
import CommentThread from '@/components/CommentThread.vue'
import { uploadFile } from '@/api/work'
import { fileThumb } from '@/utils/image'
import { scrollToList } from '@/utils/scroll'
import PageHero from '@/components/PageHero.vue'
import { confirmDialog } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import ReportDialog from '@/components/ReportDialog.vue'

const router = useRouter()
const auth = useAuthStore()
const { toast } = useToast()
const PAGE_SIZE = 10
const loading = ref(true)
const errorMsg = ref('')
const posts = ref<Post[]>([])
const listRef = ref<HTMLElement | null>(null)
const page = ref(1)
const total = ref(0)
const activeTopic = ref('')
const topics = ref<Topic[]>([])
const topicsLoading = ref(false)
const topicsError = ref('')
const publishNotice = ref('')

const showComposer = ref(false)
const newContent = ref('')
const newTopic = ref('')
const imageUrls = ref<string[]>([])
const uploadingImages = ref(false)
const submitting = ref(false)
const commentOpen = ref<Record<number, boolean>>({})
const likePending = ref<Record<number, boolean>>({})
const brokenImages = ref<Set<string>>(new Set())
const avatarBroken = ref<Set<number>>(new Set())
const reportTarget = ref<Post | null>(null)

const isLogin = computed(() => auth.isLoggedIn)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))

async function loadTopics() {
  topicsLoading.value = true
  topicsError.value = ''
  try {
    topics.value = await fetchTopics()
  } catch {
    topicsError.value = '话题列表加载失败。'
  } finally {
    topicsLoading.value = false
  }
}

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    const result = await fetchPosts({ page: page.value, size: PAGE_SIZE, topic: activeTopic.value || undefined })
    posts.value = result.records
    total.value = result.total
    if (auth.isLoggedIn && result.records.length > 0) {
      try {
        const statuses = await fetchInteractionStatus('POST', result.records.map((post) => post.id))
        result.records.forEach((post) => { post.liked = Boolean(statuses[post.id]?.liked) })
      } catch {
        result.records.forEach((post) => { post.liked = false })
      }
    } else {
      result.records.forEach((post) => { post.liked = false })
    }
  } catch (cause) {
    posts.value = []
    errorMsg.value = axios.isAxiosError(cause) ? cause.response?.data?.message ?? '动态加载失败，请稍后重试' : '动态加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function filterTopic(topic = '') {
  activeTopic.value = activeTopic.value === topic && topic ? '' : topic
  page.value = 1
  void load()
}

function changePage(next: number) {
  if (next < 1 || next > totalPages.value || next === page.value) return
  page.value = next
  void load()
  scrollToList(listRef.value)
}

function ensureLogin() {
  if (isLogin.value) return true
  void router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
  return false
}

function openReport(post: Post) {
  if (ensureLogin()) reportTarget.value = post
}

function toggleComposer() {
  if (!ensureLogin()) return
  showComposer.value = !showComposer.value
  publishNotice.value = ''
  if (showComposer.value) {
    newContent.value = ''
    newTopic.value = activeTopic.value
    imageUrls.value = []
  }
}

async function handleImages(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  if (files.length + imageUrls.value.length > 9) {
    toast('每条动态最多上传 9 张图片', 'info')
    return
  }
  uploadingImages.value = true
  try {
    for (const file of files) {
      const uploaded = await uploadFile(file)
      imageUrls.value.push(uploaded.url)
    }
  } catch (cause) {
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '图片上传失败' : '图片上传失败', 'error')
  } finally {
    uploadingImages.value = false
  }
}

async function submitPost() {
  if (!ensureLogin()) return
  const content = newContent.value.trim()
  const topic = newTopic.value.trim()
  if (!content || !topic) {
    toast(!content ? '内容不能为空' : '请选择或填写话题', 'error')
    return
  }
  submitting.value = true
  publishNotice.value = ''
  try {
    const created = await createPost({ content, topic, imageUrls: imageUrls.value })
    publishNotice.value = created.status === 'PENDING'
      ? '动态已提交，当前状态为待审核；审核通过后才会公开展示。'
      : '动态已发布。'
    toast(created.status === 'PENDING' ? '动态已提交审核' : '动态发布成功', 'success')
    showComposer.value = false
    newContent.value = ''
    newTopic.value = ''
    imageUrls.value = []
    await Promise.all([load(), loadTopics()])
  } catch (cause) {
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '发布失败' : '发布失败', 'error')
  } finally {
    submitting.value = false
  }
}

async function handleLike(post: Post) {
  if (!ensureLogin() || likePending.value[post.id]) return
  likePending.value = { ...likePending.value, [post.id]: true }
  const previousLiked = Boolean(post.liked)
  const previousCount = post.likeCount
  post.liked = !previousLiked
  post.likeCount = Math.max(0, previousCount + (previousLiked ? -1 : 1))
  try {
    const result = await toggleLike('POST', post.id)
    post.liked = result.liked
    post.likeCount = result.count
  } catch (cause) {
    post.liked = previousLiked
    post.likeCount = previousCount
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '点赞失败' : '点赞失败', 'error')
  } finally {
    likePending.value = { ...likePending.value, [post.id]: false }
  }
}

async function handleDelete(post: Post) {
  if (!(await confirmDialog({ title: '删除动态', message: '确定删除这条动态？', confirmText: '删除' }))) return
  try {
    await deletePost(post.id)
    toast('动态已删除', 'success')
    if (posts.value.length === 1 && page.value > 1) page.value -= 1
    await Promise.all([load(), loadTopics()])
  } catch (cause) {
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '删除失败' : '删除失败', 'error')
  }
}

function toggleComments(postId: number) {
  commentOpen.value[postId] = !commentOpen.value[postId]
}

function formatDate(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

function markImageBroken(key: string) {
  brokenImages.value = new Set(brokenImages.value).add(key)
}

onMounted(() => {
  void load()
  void loadTopics()
})
</script>

<template>
  <div class="posts-page">
    <PageHero
      eyebrow="社区 / COMMUNITY"
      title="社区动态"
      description="把练习、疑问与心得放回真实的人之间。"
    />

    <div class="cy-container page-body">
      <section class="topic-panel" aria-label="真实话题筛选">
        <div class="topic-list">
          <button type="button" :class="{ on: !activeTopic }" @click="filterTopic('')">全部</button>
          <button v-for="item in topics" :key="item.topic" type="button" :class="{ on: activeTopic === item.topic }" @click="filterTopic(item.topic)">#{{ item.topic }} <span>{{ item.postCount }}</span></button>
          <span v-if="topicsLoading" class="topic-state">话题加载中…</span>
          <span v-else-if="!topicsLoading && topics.length === 0 && !topicsError" class="topic-state">暂无公开话题</span>
        </div>
        <button class="cy-btn-solid composer-toggle" type="button" @click="toggleComposer">{{ showComposer ? '收起' : '+ 发动态' }}</button>
      </section>
      <p v-if="topicsError" class="topic-error">{{ topicsError }} <button type="button" @click="loadTopics">重试</button></p>
      <p v-if="activeTopic" class="active-filter">正在筛选 #{{ activeTopic }} <button type="button" @click="filterTopic('')">取消筛选</button></p>

      <section v-if="showComposer" class="cy-card composer">
        <textarea v-model="newContent" rows="4" maxlength="2000" placeholder="分享你的手艺心得…" />
        <input v-model="newTopic" class="topic-input" list="topic-suggestions" placeholder="话题标签（必填）" maxlength="50" required />
        <datalist id="topic-suggestions"><option v-for="item in topics" :key="item.topic" :value="item.topic" /></datalist>
        <label class="upload-images"><input type="file" accept="image/jpeg,image/png,image/webp" multiple :disabled="uploadingImages" @change="handleImages" />{{ uploadingImages ? '图片上传中…' : '添加图片（最多 9 张）' }}</label>
        <div v-if="imageUrls.length" class="image-preview">
          <div v-for="(url, index) in imageUrls" :key="`${url}-${index}`"><img :src="url" alt="待发布动态图片" /><button type="button" aria-label="移除图片" @click="imageUrls.splice(index, 1)">移除</button></div>
        </div>
        <div class="composer-actions"><span class="count">{{ newContent.length }} / 2000</span><button class="cy-btn-solid publish-btn" type="button" :disabled="submitting || uploadingImages || !newContent.trim() || !newTopic.trim()" @click="submitPost">{{ submitting ? '提交审核中…' : '发布' }}</button></div>
      </section>

      <p v-if="publishNotice" class="publish-notice" role="status">{{ publishNotice }}</p>
      <CySkeleton v-if="loading" variant="list" :count="4" />
      <div v-else-if="errorMsg" class="cy-card empty" role="alert"><p>{{ errorMsg }}</p><button type="button" class="cy-btn" @click="load">重新加载</button></div>
      <div v-else-if="posts.length === 0" class="cy-card empty"><p>{{ activeTopic ? `话题 #${activeTopic} 下暂无公开动态。` : '还没有公开动态。' }}</p></div>
      <template v-else>
        <div ref="listRef" class="post-list">
          <article v-for="post in posts" :key="post.id" class="cy-card post">
            <header class="post-head">
              <img v-if="post.author?.avatarUrl && !avatarBroken.has(post.id)" class="avatar avatar-img" :src="fileThumb(post.author.avatarUrl, 96)" :alt="post.author.nickname" @error="avatarBroken = new Set(avatarBroken).add(post.id)" />
              <div v-else class="avatar">{{ (post.author?.nickname ?? '承').slice(0, 1) }}</div>
              <div class="post-meta"><h3>{{ post.author?.nickname ?? '承艺用户' }}</h3><span>{{ formatDate(post.createdAt) }}</span></div>
              <button v-if="isLogin && (auth.isAdmin || auth.user?.id === post.userId)" class="del-btn" type="button" @click="handleDelete(post)">删除</button>
            </header>

            <p class="content">{{ post.content }}</p>
            <div v-if="post.imageUrls.length" class="post-images" :class="{ single: post.imageUrls.length === 1 }">
              <template v-for="(url, index) in post.imageUrls" :key="`${url}-${index}`">
                <div class="post-image-cell">
                  <img v-if="!brokenImages.has(`${post.id}-${index}`)" :src="url" alt="动态配图" loading="lazy" @error="markImageBroken(`${post.id}-${index}`)" />
                  <div v-else class="broken-image">图片暂不可见</div>
                </div>
              </template>
            </div>
            <button class="topic" type="button" @click="filterTopic(post.topic)">#{{ post.topic }}</button>

            <footer class="post-foot">
              <button class="foot-btn" type="button" :disabled="likePending[post.id]" @click="handleLike(post)"><span :class="{ active: post.liked }">{{ post.liked ? '♥' : '♡' }}</span> {{ post.likeCount }}</button>
              <button class="foot-btn" type="button" @click="toggleComments(post.id)">评论 {{ post.commentCount }}</button>
              <button class="foot-btn" type="button" @click="openReport(post)">举报</button>
              <span class="views">{{ post.viewCount }} 次浏览</span>
            </footer>
            <CommentThread v-if="commentOpen[post.id]" target-type="POST" :target-id="post.id" @changed="post.commentCount = $event" />
          </article>
        </div>
        <nav v-if="totalPages > 1" class="pagination" aria-label="动态分页"><button type="button" :disabled="page === 1" @click="changePage(page - 1)">上一页</button><span>第 {{ page }} / {{ totalPages }} 页</span><button type="button" :disabled="page === totalPages" @click="changePage(page + 1)">下一页</button></nav>
      </template>
    </div>
    <ReportDialog v-if="reportTarget" :open="true" target-type="POST" :target-id="reportTarget.id" :target-title="reportTarget.content.slice(0, 30)" @close="reportTarget = null" />
  </div>
</template>

<style scoped>
.page-body {
  padding-block: clamp(64px, 7vw, 88px) clamp(64px, 8vw, 96px);
}

.topic-panel {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--hair);
}

.topic-list {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  gap: 6px 24px;
}

.topic-list button {
  padding: 6px 0;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
  letter-spacing: 0.02em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.topic-list button:hover {
  color: var(--ink);
}

.topic-list button.on {
  border-bottom-color: var(--gold);
  background: transparent;
  color: var(--ink);
}

.topic-list button span {
  margin-left: 4px;
  color: var(--ink-3);
  font-size: 11px;
  opacity: 1;
}

.topic-state {
  align-self: center;
  color: var(--ink-3);
  font-size: 12px;
}

.composer-toggle {
  flex-shrink: 0;
  height: 38px;
  padding: 0 18px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.1em;
}

.composer-toggle:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  opacity: 1;
}

.topic-error,
.active-filter {
  margin: 14px 0 0;
  color: var(--cinnabar);
  font-size: 12px;
}

.topic-error button,
.active-filter button {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: none;
  color: inherit;
  font-size: 12px;
  cursor: pointer;
}

.cy-card.composer {
  display: grid;
  gap: 4px;
  padding: 24px 0 28px;
  margin: 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
}

.composer textarea {
  width: 100%;
  padding: 10px 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font: inherit;
  font-size: 15px;
  line-height: 1.9;
  resize: vertical;
}

.composer textarea:focus {
  border-bottom-color: var(--ink);
}

.topic-input {
  width: 100%;
  height: 38px;
  margin-top: 8px;
  padding: 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
}

.topic-input:focus {
  border-bottom-color: var(--ink);
}

.upload-images {
  display: inline-block;
  justify-self: start;
  margin-top: 14px;
  padding: 0 0 5px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.upload-images:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.upload-images input {
  display: none;
}

.image-preview,
.post-images {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-top: 16px;
}

.post-images {
  margin-bottom: 16px;
}

.image-preview > div {
  position: relative;
  overflow: hidden;
  background: var(--bg-deep);
}

.image-preview img,
.post-images img,
.broken-image {
  width: 100%;
  aspect-ratio: 1;
  border: 0;
  object-fit: cover;
  background: var(--bg-deep);
}

.image-preview img {
  display: block;
}

.post-image-cell {
  overflow: hidden;
  background: var(--bg-deep);
}

.broken-image {
  display: grid;
  place-items: center;
  color: var(--ink-3);
  font-size: 12px;
}

.image-preview button {
  position: absolute;
  top: 4px;
  right: 4px;
  padding: 3px 6px;
  border: 0;
  background: rgba(18, 17, 13, 0.78);
  color: var(--cream);
  font-size: 11px;
  cursor: pointer;
}

.post-images.single {
  grid-template-columns: minmax(0, 520px);
}

.post-images.single img,
.post-images.single .broken-image {
  aspect-ratio: 4 / 3;
}

.composer-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 18px;
}

.count {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.06em;
}

.publish-btn {
  height: 38px;
  padding: 0 22px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.1em;
}

.publish-btn:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  opacity: 1;
}

.publish-notice {
  margin: 0 0 4px;
  padding: 12px 0 12px 14px;
  border-left: 2px solid var(--gold);
  background: transparent;
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.8;
}

.cy-card.post {
  padding: clamp(28px, 4vw, 40px) 0;
  margin: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
}

.post + .post {
  border-top: 1px solid var(--hair);
}

.post-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.avatar {
  display: flex;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 50%;
  background: var(--bg-deep);
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 19px;
}

.avatar-img {
  object-fit: cover;
}

.post-meta {
  flex: 1;
  min-width: 0;
}

.post-meta h3 {
  margin: 0 0 3px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.post-meta span {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.del-btn {
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--ink-3);
  font-size: 12px;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.del-btn:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.content {
  margin: 0 0 14px;
  color: var(--ink-2);
  font-size: 15px;
  line-height: 1.95;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.post-images img {
  display: block;
  transition: transform 700ms var(--ease-out);
}

.post-images img:hover {
  transform: scale(1.03);
}

.topic {
  margin: 4px 0 18px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.12em;
  cursor: pointer;
  transition: color var(--dur) ease;
}

.topic:hover {
  color: var(--cinnabar);
}

.post-foot {
  display: flex;
  align-items: center;
  gap: 20px;
  padding-top: 14px;
  border-top: 1px solid var(--hair);
}

.foot-btn {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition: color var(--dur) ease;
}

.foot-btn:hover {
  color: var(--cinnabar);
}

.foot-btn .active {
  color: var(--cinnabar);
}

.views {
  margin-left: auto;
  color: var(--ink-3);
  font-size: 12px;
}

.pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 22px;
  margin-top: clamp(40px, 5vw, 64px);
  padding-top: 22px;
  border-top: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
}

.pagination button {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink-2);
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
  transition: color var(--dur) ease;
}

.pagination button:hover:not(:disabled) {
  color: var(--cinnabar);
}

.pagination button:disabled {
  opacity: 0.4;
}

.cy-card.empty {
  display: flex;
  min-height: 240px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
  letter-spacing: 0.04em;
}

.empty .cy-btn {
  height: auto;
  padding: 0 0 4px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--cinnabar);
  font-size: 12px;
}

.empty .cy-btn:hover {
  border-bottom-color: var(--cinnabar);
  background: transparent;
  color: var(--cinnabar);
}

@media (max-width: 900px) {
  .topic-panel {
    flex-direction: column;
    gap: 16px;
  }

  .composer-toggle {
    align-self: flex-end;
  }
}

@media (max-width: 640px) {
  .page-body {
    padding-block: 40px 64px;
  }

  .image-preview,
  .post-images {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .post-images.single {
    grid-template-columns: minmax(0, 1fr);
  }

  .topic-list {
    gap: 4px 18px;
  }
}
</style>
