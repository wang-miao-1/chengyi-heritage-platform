<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import axios from 'axios'
import { fetchGallery, fetchWorkTagCounts, type Work, type WorkTag } from '@/api/work'
import { useAuthStore } from '@/stores/auth'
import { fetchInteractionStatus, toggleFavorite, toggleLike } from '@/api/interaction'
import { useToast } from '@/composables/useToast'
import { fileThumb } from '@/utils/image'
import { scrollToList } from '@/utils/scroll'
import PageHero from '@/components/PageHero.vue'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()
const PAGE_SIZE = 12
const tagOptions: Array<{ value: WorkTag | ''; label: string }> = [
  { value: '', label: '全部作品' },
  { value: 'MASTER_ORIGINAL', label: '大师原作' },
  { value: 'AI_INNOVATION', label: 'AI 创新' },
  { value: 'LEARNER_PRACTICE', label: '学员练习' },
]
const tagLabels: Record<WorkTag, string> = {
  MASTER_ORIGINAL: '大师原作',
  AI_INNOVATION: 'AI 创新',
  LEARNER_PRACTICE: '学员练习',
}

const loading = ref(true)
const error = ref('')
const works = ref<Work[]>([])
const listRef = ref<HTMLElement | null>(null)
const total = ref(0)
const page = ref(1)
const activeTag = ref<WorkTag | ''>('')
const keyword = ref('')
const appliedKeyword = ref('')
const brokenImages = ref<Set<number>>(new Set())
const likedMap = ref<Record<number, boolean>>({})
const favedMap = ref<Record<number, boolean>>({})
const pending = ref<Record<string, boolean>>({})
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const tagCounts = ref<Record<string, number> | null>(null)
// 只保留真实有作品的标签，避免点进去一片空白
const visibleTagOptions = computed(() => (tagCounts.value
  ? tagOptions.filter((item) => !item.value || item.value === activeTag.value || (tagCounts.value?.[item.value] ?? 0) > 0)
  : tagOptions))

function workTagLabel(work: Work) {
  return work.tag ? tagLabels[work.tag] : '未分类'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await fetchGallery({
      page: page.value,
      size: PAGE_SIZE,
      tag: activeTag.value || undefined,
      keyword: appliedKeyword.value || undefined,
    })
    works.value = result.records
    total.value = result.total
    likedMap.value = {}
    favedMap.value = {}
    if (auth.isLoggedIn && result.records.length > 0) {
      try {
        const statusMap = await fetchInteractionStatus('WORK', result.records.map((work) => work.id))
        result.records.forEach((work) => {
          likedMap.value[work.id] = Boolean(statusMap[work.id]?.liked)
          favedMap.value[work.id] = Boolean(statusMap[work.id]?.favorited)
        })
      } catch {
        likedMap.value = {}
        favedMap.value = {}
      }
    }
  } catch (cause) {
    works.value = []
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? (cause.response ? '展厅加载失败，请稍后重试' : '无法连接服务器，请确认后端已启动')
      : '展厅加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function selectTag(tag: WorkTag | '') {
  if (activeTag.value === tag) return
  activeTag.value = tag
  page.value = 1
  void load()
}

function search() {
  appliedKeyword.value = keyword.value.trim()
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
  if (auth.isLoggedIn) return true
  void router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
  return false
}

async function handleLike(work: Work) {
  const key = `like-${work.id}`
  if (!ensureLogin() || pending.value[key]) return
  pending.value = { ...pending.value, [key]: true }
  const previousLiked = likedMap.value[work.id] ?? false
  const previousCount = work.likeCount
  likedMap.value = { ...likedMap.value, [work.id]: !previousLiked }
  work.likeCount = Math.max(0, previousCount + (previousLiked ? -1 : 1))
  try {
    const result = await toggleLike('WORK', work.id)
    likedMap.value = { ...likedMap.value, [work.id]: result.liked }
    work.likeCount = result.count
  } catch (cause) {
    likedMap.value = { ...likedMap.value, [work.id]: previousLiked }
    work.likeCount = previousCount
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '点赞失败' : '点赞失败', 'error')
  } finally {
    pending.value = { ...pending.value, [key]: false }
  }
}

async function handleFavorite(work: Work) {
  const key = `favorite-${work.id}`
  if (!ensureLogin() || pending.value[key]) return
  pending.value = { ...pending.value, [key]: true }
  const previous = favedMap.value[work.id] ?? false
  favedMap.value = { ...favedMap.value, [work.id]: !previous }
  try {
    const result = await toggleFavorite('WORK', work.id)
    favedMap.value = { ...favedMap.value, [work.id]: result.favorited }
  } catch (cause) {
    favedMap.value = { ...favedMap.value, [work.id]: previous }
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '收藏失败' : '收藏失败', 'error')
  } finally {
    pending.value = { ...pending.value, [key]: false }
  }
}

function markBroken(id: number) {
  brokenImages.value = new Set(brokenImages.value).add(id)
}

async function loadTagCounts() {
  try {
    tagCounts.value = await fetchWorkTagCounts()
  } catch {
    tagCounts.value = null
  }
}

onMounted(() => {
  void loadTagCounts()
  void load()
})
</script>

<template>
  <div class="gallery-page">
    <PageHero
      eyebrow="展厅 / GALLERY"
      title="数字展厅"
      description="大师原作、AI 共创与学员练习，在同一条时间线上被看见。"
    />

    <div class="cy-container page-body">
      <section class="filter-bar" aria-label="展厅筛选">
        <div class="tag-filters" aria-label="作品标签筛选">
          <button
            v-for="item in visibleTagOptions"
            :key="item.value"
            type="button"
            :class="{ on: activeTag === item.value }"
            :aria-pressed="activeTag === item.value"
            @click="selectTag(item.value)"
          >{{ item.label }}</button>
        </div>
        <form class="search" @submit.prevent="search">
          <input v-model="keyword" type="search" aria-label="搜索作品标题或说明" placeholder="搜索作品标题或说明" />
          <button type="submit" class="search-submit">搜索</button>
        </form>
      </section>
      <p v-if="!loading && !error" class="count" aria-live="polite">共 {{ total }} 件作品</p>

      <div v-if="loading" class="grid"><div v-for="n in 8" :key="n" class="cy-card skeleton" /></div>
      <div v-else-if="error" class="cy-card empty" role="alert">
        <h2>加载失败</h2><p>{{ error }}</p><button class="cy-btn" type="button" @click="load">重新加载</button>
      </div>
      <div v-else-if="works.length === 0" class="cy-card empty">
        <h2>暂无匹配作品</h2><p>当前标签或关键词下还没有审核通过的作品。</p>
        <RouterLink to="/studio" class="cy-btn">去 AI 工坊创作</RouterLink>
      </div>
      <template v-else>
        <div ref="listRef" class="grid">
          <article
            v-for="(work, index) in works"
            :key="work.id"
            v-reveal="Math.min(index, 8) * 40"
            class="cy-card cy-card--hover card"
          >
            <RouterLink :to="`/gallery/${work.id}`" class="work-link">
              <div class="cover">
                <img v-if="(work.imageUrl || work.coverUrl) && !brokenImages.has(work.id)" :src="fileThumb(work.imageUrl || work.coverUrl, 480)" :alt="work.title" loading="lazy" decoding="async" @error="markBroken(work.id)" />
                <div v-else class="image-fallback">作品图片暂不可见</div>
                <span v-if="work.aiScore != null" class="score">{{ work.aiScore }}</span>
              </div>
              <div class="body">
                <p class="meta">
                  <span class="meta-tag">{{ workTagLabel(work) }}</span>
                  <span class="meta-author">· {{ work.author?.nickname || '承艺作者' }}</span>
                </p>
                <h2>{{ work.title }}</h2>
                <p v-if="work.description" class="intro">{{ work.description }}</p>
                <p v-else-if="work.archiveName" class="intro">关联档案：{{ work.archiveName }}</p>
              </div>
            </RouterLink>
            <div class="actions">
              <button type="button" :class="{ on: likedMap[work.id] }" :disabled="pending[`like-${work.id}`]" :title="likedMap[work.id] ? '取消点赞' : '点赞'" @click="handleLike(work)">{{ likedMap[work.id] ? '♥' : '♡' }} {{ work.likeCount }}</button>
              <button type="button" class="fav-btn" :class="{ on: favedMap[work.id] }" :disabled="pending[`favorite-${work.id}`]" :title="favedMap[work.id] ? '取消收藏' : '收藏'" @click="handleFavorite(work)">{{ favedMap[work.id] ? '★' : '☆' }}</button>
            </div>
          </article>
        </div>
        <nav v-if="totalPages > 1" class="pagination" aria-label="作品分页">
          <button type="button" :disabled="page === 1" @click="changePage(page - 1)">上一页</button>
          <span>第 {{ page }} / {{ totalPages }} 页</span>
          <button type="button" :disabled="page === totalPages" @click="changePage(page + 1)">下一页</button>
        </nav>
      </template>
    </div>
  </div>
</template>

<style scoped>
.page-body {
  padding-block: clamp(64px, 6vw, 88px) clamp(64px, 8vw, 96px);
}

/* 扁平筛选条：文字标签 + 下划线搜索 */
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px 32px;
  padding-block: var(--sp-5);
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.tag-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 28px;
}

.tag-filters button {
  position: relative;
  padding: 4px 0 10px;
  border: 0;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 13px;
  letter-spacing: 0.1em;
  transition: color 220ms ease;
}

.tag-filters button::after {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--gold);
  content: '';
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 220ms var(--ease-out);
}

.tag-filters button:hover {
  color: var(--ink);
}

.tag-filters button.on {
  color: var(--ink);
}

.tag-filters button.on::after {
  transform: scaleX(1);
}

.search {
  display: flex;
  flex: 0 1 320px;
  min-width: 220px;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--hair);
  transition: border-color 220ms var(--ease-out);
}

.search:focus-within {
  border-bottom-color: var(--gold);
}

.search input {
  flex: 1;
  min-width: 0;
  height: 36px;
  padding: 0 2px;
  border: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
}

.search input::placeholder {
  color: rgba(38, 34, 28, 0.32);
}

.search-submit {
  padding: 0 4px 0 12px;
  border: 0;
  background: none;
  color: var(--gold-deep);
  cursor: pointer;
  font-size: 12px;
  letter-spacing: 0.14em;
  transition: color 220ms ease;
}

.search-submit:hover {
  color: var(--cinnabar);
}

.count {
  margin: 22px 0 0;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: clamp(28px, 3.4vw, 48px) clamp(18px, 2.2vw, 28px);
  margin-top: 24px;
}

/* 覆盖 cy-card 的纸白底、描边与浮起阴影 */
.card {
  position: relative;
  padding: 0;
  overflow: visible;
  border: 0;
  border-radius: 0;
  background: transparent;
}

.card:hover {
  transform: none;
  border-color: transparent;
  box-shadow: none;
}

.work-link {
  display: block;
  color: inherit;
  text-decoration: none;
}

.cover {
  position: relative;
  aspect-ratio: 1;
  overflow: hidden;
  border-radius: 2px;
  background: var(--bg-deep);
}

.cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 220ms var(--ease-out);
}

.card:hover .cover img {
  transform: scale(1.03);
}

.image-fallback {
  display: grid;
  width: 100%;
  height: 100%;
  place-items: center;
  color: var(--ink-3);
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  font-size: 13px;
}

.score {
  position: absolute;
  right: 10px;
  bottom: 10px;
  padding: 3px 8px;
  background: rgba(18, 17, 13, 0.72);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.body {
  padding-top: 16px;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
  margin: 0 0 8px;
  font-size: 11px;
  line-height: 1.4;
  letter-spacing: 0.16em;
}

.meta-tag {
  color: var(--gold-deep);
}

.meta-author {
  color: var(--ink-3);
  letter-spacing: 0.08em;
}

.body h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(21px, 1.7vw, 24px);
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 0.01em;
  transition: color 220ms ease;
}

.card:hover .body h2 {
  color: var(--cinnabar);
}

.intro {
  display: -webkit-box;
  margin: 10px 0 0;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--hair);
}

.actions button {
  padding: 2px 0;
  border: 0;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 12px;
  letter-spacing: 0.06em;
  transition: color 220ms ease;
}

.actions button:hover {
  color: var(--ink);
}

.actions button.on {
  color: var(--cinnabar);
}

.actions button:disabled {
  cursor: wait;
  opacity: 0.5;
}

.actions button:last-child {
  margin-left: auto;
}

.pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  margin-top: clamp(40px, 5vw, 56px);
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.pagination button {
  padding: 4px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--ink-2);
  cursor: pointer;
  transition: color 220ms ease, border-color 220ms ease;
}

.pagination button:not(:disabled):hover {
  border-color: var(--gold);
  color: var(--gold-deep);
}

.pagination button:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.skeleton {
  aspect-ratio: 1;
  border: 0;
  border-radius: 2px;
  background: linear-gradient(90deg, #f1ebdf 25%, #e8e0d0 37%, #f1ebdf 63%);
  background-size: 400% 100%;
  animation: shine 1.4s ease infinite;
}

@keyframes shine {
  0% { background-position: 100% 50%; }
  100% { background-position: 0 50%; }
}

.empty {
  display: flex;
  min-height: 300px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 48px 24px;
  border: 0;
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  text-align: center;
}

.empty h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 600;
}

.empty p {
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
}

.empty .cy-btn {
  height: 36px;
  padding: 0 22px;
  border-color: var(--ink);
  background: transparent;
  color: var(--ink);
  cursor: pointer;
}

.empty .cy-btn:hover {
  border-color: var(--cinnabar);
  color: var(--cinnabar);
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .filter-bar {
    align-items: stretch;
    flex-direction: column;
    gap: 20px;
  }

  .search {
    flex: 1 1 auto;
    width: 100%;
  }
}

@media (max-width: 640px) {
  .grid {
    grid-template-columns: 1fr;
  }

  .tag-filters {
    gap: 2px 20px;
  }
}
</style>
