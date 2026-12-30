<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import axios from 'axios'
import { fetchArchives, fetchUsedArchiveTags, type Archive, type ArchiveQuery } from '@/api/archive'
import { fetchCategoryTree, type Category } from '@/api/category'
import { useAuthStore } from '@/stores/auth'
import { fetchInteractionStatus, toggleFavorite } from '@/api/interaction'
import { fileThumb } from '@/utils/image'
import { scrollToList } from '@/utils/scroll'
import PageHero from '@/components/PageHero.vue'
import { useToast } from '@/composables/useToast'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()
const PAGE_SIZE = 12

const loading = ref(true)
const error = ref('')
const list = ref<Archive[]>([])
const listRef = ref<HTMLElement | null>(null)
const total = ref(0)
const page = ref(1)
const categoryTree = ref<Category[]>([])
const categoryId = ref<number | null>(null)
const activeTag = ref('')
const activeRegion = ref('')
const keyword = ref('')
const appliedKeyword = ref('')
const sort = ref<NonNullable<ArchiveQuery['sort']>>('latest')
const availableTags = ref<string[]>([])
const availableRegions = ref<string[]>([])
const optionsError = ref('')
const brokenCovers = ref<Set<number>>(new Set())
const favedMap = ref<Record<number, boolean>>({})
const favoritePending = ref<Record<number, boolean>>({})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const categoryOptions = computed(() => {
  const result: Array<{ id: number; label: string }> = []
  const walk = (nodes: Category[], depth: number) => {
    nodes.forEach((node) => {
      result.push({ id: node.id, label: `${'　'.repeat(depth)}${depth ? '└ ' : ''}${node.name}` })
      walk(node.children ?? [], depth + 1)
    })
  }
  walk(categoryTree.value, 0)
  return result
})
const tagOptions = computed(() => Array.from(new Set([
  ...availableTags.value,
  ...(activeTag.value ? [activeTag.value] : []),
])))
const regionOptions = computed(() => Array.from(new Set([
  ...availableRegions.value,
  ...(activeRegion.value ? [activeRegion.value] : []),
])))

async function loadOptions() {
  optionsError.value = ''
  try {
    const [tree, archives, usedTags] = await Promise.all([
      fetchCategoryTree(),
      fetchArchives({ page: 1, size: 50, sort: 'latest' }),
      fetchUsedArchiveTags().catch(() => [] as string[]),
    ])
    categoryTree.value = tree
    // 仅展示真实有档案的标签，避免选中后结果为空
    availableTags.value = Array.from(new Set([
      ...usedTags,
      ...archives.records.flatMap((item) => item.tags ?? []),
    ])).sort()
    availableRegions.value = Array.from(new Set(
      archives.records.map((item) => item.region).filter((item): item is string => Boolean(item)),
    )).sort()
  } catch {
    optionsError.value = '分类或筛选项加载失败，可重试；档案列表不受影响。'
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await fetchArchives({
      page: page.value,
      size: PAGE_SIZE,
      keyword: appliedKeyword.value || undefined,
      categoryId: categoryId.value ?? undefined,
      tag: activeTag.value || undefined,
      region: activeRegion.value || undefined,
      sort: sort.value,
    })
    list.value = result.records
    total.value = result.total
    favedMap.value = {}
    if (auth.isLoggedIn && result.records.length > 0) {
      try {
        const statusMap = await fetchInteractionStatus('ARCHIVE', result.records.map((item) => item.id))
        favedMap.value = Object.fromEntries(result.records.map((item) => [
          item.id,
          Boolean(statusMap[item.id]?.favorited),
        ]))
      } catch {
        favedMap.value = {}
      }
    }
  } catch (cause) {
    list.value = []
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? (cause.response ? '档案加载失败，请稍后重试' : '无法连接服务器，请确认后端已启动')
      : '档案加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function applyFilters() {
  page.value = 1
  void load()
}

function search() {
  appliedKeyword.value = keyword.value.trim()
  applyFilters()
}

function resetFilters() {
  categoryId.value = null
  activeTag.value = ''
  activeRegion.value = ''
  keyword.value = ''
  appliedKeyword.value = ''
  sort.value = 'latest'
  applyFilters()
}

function changePage(next: number) {
  if (next < 1 || next > totalPages.value || next === page.value) return
  page.value = next
  void load()
  scrollToList(listRef.value)
}

function markBroken(id: number) {
  brokenCovers.value = new Set(brokenCovers.value).add(id)
}

function isCutoutCover(url?: string | null) {
  return Boolean(url && !url.includes('/works/'))
}

function ensureLogin() {
  if (auth.isLoggedIn) return true
  void router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
  return false
}

async function handleFavorite(item: Archive) {
  if (!ensureLogin() || favoritePending.value[item.id]) return
  const previous = favedMap.value[item.id] ?? false
  favoritePending.value = { ...favoritePending.value, [item.id]: true }
  favedMap.value = { ...favedMap.value, [item.id]: !previous }
  try {
    const result = await toggleFavorite('ARCHIVE', item.id)
    favedMap.value = { ...favedMap.value, [item.id]: result.favorited }
  } catch (cause) {
    favedMap.value = { ...favedMap.value, [item.id]: previous }
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '收藏操作失败' : '收藏操作失败', 'error')
  } finally {
    favoritePending.value = { ...favoritePending.value, [item.id]: false }
  }
}

onMounted(() => {
  void load()
  void loadOptions()
})
</script>

<template>
  <div class="archive-page">
    <PageHero
      eyebrow="档案 / ARCHIVE"
      title="非遗档案"
      description="按门类、地区与工序，翻阅仍在生长的技艺。"
    />

    <div class="cy-container page-body">
      <section class="filter-bar" aria-label="档案筛选">
        <div class="filter-grid">
          <label class="field field--wide">
            关键词
            <input v-model="keyword" type="search" placeholder="搜索名称、简介或标签" @keyup.enter="search" />
          </label>
          <label class="field">
            分类（含子分类）
            <select v-model="categoryId" @change="applyFilters">
              <option :value="null">全部分类</option>
              <option v-for="item in categoryOptions" :key="item.id" :value="item.id">{{ item.label }}</option>
            </select>
          </label>
          <label class="field">
            标签
            <select v-model="activeTag" @change="applyFilters">
              <option value="">全部标签</option>
              <option v-for="item in tagOptions" :key="item" :value="item">{{ item }}</option>
            </select>
          </label>
          <label class="field">
            地区
            <select v-model="activeRegion" @change="applyFilters">
              <option value="">全部地区</option>
              <option v-for="item in regionOptions" :key="item" :value="item">{{ item }}</option>
            </select>
          </label>
          <label class="field">
            排序
            <select v-model="sort" @change="applyFilters">
              <option value="latest">最新发布</option>
              <option value="hot">最多浏览</option>
              <option value="name">名称排序</option>
            </select>
          </label>
        </div>
        <div class="filter-foot">
          <p v-if="optionsError" class="options-error">
            {{ optionsError }}
            <button type="button" class="text-btn" @click="loadOptions">重试</button>
          </p>
          <div class="filter-actions">
            <button type="button" class="cy-btn-solid" @click="search">查询</button>
            <button type="button" class="text-btn" @click="resetFilters">重置</button>
          </div>
        </div>
      </section>

      <div class="result-head">
        <span v-if="!loading && !error">共 {{ total }} 条</span>
        <span v-if="categoryId">已包含所选分类的全部后代分类</span>
      </div>

      <div v-if="loading" class="grid" aria-label="档案加载中">
        <div v-for="n in 6" :key="n" class="cy-card skeleton" />
      </div>
      <div v-else-if="error" class="cy-card empty" role="alert">
        <h2>加载失败</h2>
        <p>{{ error }}</p>
        <button type="button" class="cy-btn" @click="load">重新加载</button>
      </div>
      <div v-else-if="list.length === 0" class="cy-card empty">
        <h2>暂无匹配档案</h2>
        <p>当前筛选条件下还没有公开内容，请调整筛选后重试。</p>
        <button type="button" class="cy-btn" @click="resetFilters">清除筛选</button>
      </div>
      <template v-else>
        <div ref="listRef" class="grid">
          <div
            v-for="(item, index) in list"
            :key="item.id"
            v-reveal="Math.min(index, 8) * 40"
            class="cy-card card-wrap"
          >
            <RouterLink :to="`/archives/${item.id}`" class="card">
              <div class="cover">
                <img
                  v-if="item.coverUrl && !brokenCovers.has(item.id)"
                  :class="{ 'is-cutout': isCutoutCover(item.coverUrl) }"
                  :src="fileThumb(item.coverUrl, 640)"
                  :alt="item.name"
                  loading="lazy"
                  decoding="async"
                  @error="markBroken(item.id)"
                />
                <div v-else class="cover-fallback">{{ item.categoryName || item.craftType }}</div>
              </div>
              <div class="body">
                <p class="meta">
                  <span class="meta-cat">{{ item.categoryName || item.craftType }}</span>
                  <span v-if="item.region" class="meta-region">· {{ item.region }}</span>
                </p>
                <h2>{{ item.name }}</h2>
                <p class="intro">{{ item.intro || '暂无简介' }}</p>
                <div class="card-foot">
                  <span v-if="item.heritageLevel">{{ item.heritageLevel }}</span>
                  <span>{{ item.viewCount }} 次浏览</span>
                </div>
              </div>
            </RouterLink>
            <button type="button" class="fav-btn" :class="{ on: favedMap[item.id] }" :disabled="favoritePending[item.id]" :title="favedMap[item.id] ? '取消收藏' : '收藏'" @click="handleFavorite(item)">
              {{ favedMap[item.id] ? '★' : '☆' }}
            </button>
          </div>
        </div>
        <nav v-if="totalPages > 1" class="pagination" aria-label="档案分页">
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

/* 扁平筛选条：上下发丝线，控件仅留底边 */
.filter-bar {
  display: grid;
  gap: var(--sp-5);
  padding-block: var(--sp-5);
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.filter-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) repeat(4, minmax(0, 1fr));
  gap: 20px clamp(20px, 2.6vw, 32px);
}

.field {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 8px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.field input,
.field select {
  width: 100%;
  height: 34px;
  padding: 0 18px 0 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
  letter-spacing: 0;
  transition: border-color 220ms var(--ease-out);
}

.field select {
  padding-right: 6px;
  cursor: pointer;
}

.field input::placeholder {
  color: rgba(38, 34, 28, 0.32);
}

.field input:focus-visible,
.field select:focus-visible {
  border-bottom-color: var(--gold);
  outline-offset: 4px;
}

.filter-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: 20px;
  margin-left: auto;
}

.filter-actions .cy-btn-solid {
  height: 36px;
  padding: 0 24px;
  border-color: var(--ink);
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.16em;
}

.filter-actions .cy-btn-solid:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  opacity: 1;
}

.text-btn {
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: none;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.12em;
  cursor: pointer;
  transition: color 220ms ease, border-color 220ms ease;
}

.text-btn:hover {
  border-color: var(--gold);
  color: var(--gold-deep);
}

.options-error {
  margin: 0;
  color: var(--cinnabar);
  font-size: 12px;
}

.result-head {
  display: flex;
  justify-content: space-between;
  gap: var(--sp-4);
  margin: 26px 0 30px;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(32px, 4vw, 56px) clamp(20px, 2.4vw, 32px);
}

/* 覆盖 cy-card 的纸白底与描边，回归无框编辑卡片 */
.card-wrap {
  position: relative;
  padding: 0;
  overflow: visible;
  border: 0;
  border-radius: 0;
  background: transparent;
}

.card {
  display: block;
  color: inherit;
  text-decoration: none;
}

.cover {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border: 1px solid var(--line-soft);
  border-radius: 2px;
  background: #f3eee4;
}

.cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 220ms var(--ease-out);
}

.cover img.is-cutout {
  mix-blend-mode: multiply;
}

.card:hover .cover img {
  transform: scale(1.03);
}

.cover-fallback {
  display: flex;
  width: 100%;
  height: 100%;
  align-items: center;
  justify-content: center;
  color: var(--ink-3);
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  font-family: var(--serif);
  font-size: 24px;
}

.body {
  padding-top: 18px;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
  margin: 0 0 9px;
  font-size: 11px;
  line-height: 1.4;
  letter-spacing: 0.16em;
}

.meta-cat {
  color: var(--gold-deep);
}

.meta-region {
  color: var(--ink-3);
  letter-spacing: 0.08em;
}

.body h2 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: clamp(21px, 1.8vw, 24px);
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
  margin: 0;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-foot {
  display: flex;
  justify-content: space-between;
  gap: var(--sp-3);
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.fav-btn {
  position: absolute;
  top: 10px;
  right: 10px;
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  padding: 0;
  border: 0;
  border-radius: 2px;
  background: rgba(18, 17, 13, 0.55);
  color: var(--cream);
  cursor: pointer;
  font-size: 15px;
  line-height: 1;
  transition: background-color 220ms ease, color 220ms ease;
}

.fav-btn:hover {
  background: rgba(18, 17, 13, 0.78);
}

.fav-btn.on {
  color: var(--gold);
}

.fav-btn:disabled {
  cursor: wait;
  opacity: 0.65;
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
  aspect-ratio: 4 / 3;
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
  gap: 10px;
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
  margin: 0 0 8px;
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

@media (max-width: 1100px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .field--wide {
    grid-column: span 2;
  }
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .filter-grid,
  .grid {
    grid-template-columns: 1fr;
  }

  .field--wide {
    grid-column: auto;
  }

  .filter-actions {
    gap: 16px;
  }

  .result-head {
    flex-direction: column;
    gap: 6px;
    margin: 22px 0 26px;
  }
}
</style>
