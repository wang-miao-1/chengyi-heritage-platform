<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import {
  clearSearchHistory,
  deleteSearchHistory,
  fetchHotKeywords,
  fetchSearchHistory,
  searchAll,
  type HotKeyword,
  type SearchHistoryItem,
  type SearchResult,
} from '@/api/search'
import { useAuthStore } from '@/stores/auth'
import { confirmDialog } from '@/composables/useConfirm'
import { fileThumb } from '@/utils/image'
import PageHero from '@/components/PageHero.vue'

const route = useRoute()
const auth = useAuthStore()
const keyword = ref(String(route.query.keyword ?? ''))
const searching = ref(false)
const errorMsg = ref('')
const result = ref<SearchResult | null>(null)
const hasSearched = ref(false)
const avatarBroken = ref<Set<number>>(new Set())
const history = ref<SearchHistoryItem[]>([])
const historyLoading = ref(false)
const historyError = ref('')
const deletingHistoryId = ref<number | null>(null)
const clearingHistory = ref(false)
const hotKeywords = ref<HotKeyword[]>([])
const hotLoading = ref(false)
const hotError = ref('')
const historyBusy = computed(() => deletingHistoryId.value !== null || clearingHistory.value)
const hasNoResults = computed(() => {
  if (!result.value) return false
  return Object.values(result.value).every((items) => items.length === 0)
})

function errorText(cause: unknown, fallback: string) {
  if (axios.isAxiosError(cause)) {
    const data = cause.response?.data as { message?: string } | undefined
    return data?.message || fallback
  }
  return fallback
}

async function loadHistory() {
  if (!auth.isLoggedIn) {
    history.value = []
    return
  }
  historyLoading.value = true
  historyError.value = ''
  try {
    history.value = await fetchSearchHistory()
  } catch (cause) {
    historyError.value = errorText(cause, '搜索历史加载失败，请稍后重试')
  } finally {
    historyLoading.value = false
  }
}

async function loadHotKeywords() {
  hotLoading.value = true
  hotError.value = ''
  try {
    hotKeywords.value = await fetchHotKeywords(10)
  } catch (cause) {
    hotError.value = errorText(cause, '热门搜索加载失败，请稍后重试')
  } finally {
    hotLoading.value = false
  }
}

async function doSearch() {
  const value = keyword.value.trim()
  if (!value) {
    errorMsg.value = '请输入搜索关键词。'
    return
  }
  if (searching.value) return
  keyword.value = value
  searching.value = true
  errorMsg.value = ''
  hasSearched.value = true
  try {
    result.value = await searchAll(value)
    if (auth.isLoggedIn) void loadHistory()
    void loadHotKeywords()
  } catch (cause) {
    result.value = null
    errorMsg.value = errorText(cause, '搜索失败，请稍后重试')
  } finally {
    searching.value = false
  }
}

function searchKeyword(value: string) {
  if (searching.value) return
  keyword.value = value
  void doSearch()
}

async function removeHistory(item: SearchHistoryItem) {
  if (historyBusy.value) return
  deletingHistoryId.value = item.id
  historyError.value = ''
  try {
    await deleteSearchHistory(item.id)
    history.value = history.value.filter((entry) => entry.id !== item.id)
  } catch (cause) {
    historyError.value = errorText(cause, '删除搜索历史失败，请稍后重试')
  } finally {
    deletingHistoryId.value = null
  }
}

async function removeAllHistory() {
  if (historyBusy.value || !history.value.length) return
  const confirmed = await confirmDialog({
    title: '清空搜索历史',
    message: '确认清空全部搜索历史吗？此操作无法撤销。',
    confirmText: '清空',
    danger: true,
  })
  if (!confirmed) return
  clearingHistory.value = true
  historyError.value = ''
  try {
    await clearSearchHistory()
    history.value = []
  } catch (cause) {
    historyError.value = errorText(cause, '清空搜索历史失败，请稍后重试')
  } finally {
    clearingHistory.value = false
  }
}

function markAvatarBroken(id: number) {
  avatarBroken.value = new Set(avatarBroken.value).add(id)
}

onMounted(() => {
  void loadHotKeywords()
  if (auth.isLoggedIn) void loadHistory()
  if (keyword.value.trim()) void doSearch()
})

watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) void loadHistory()
    else {
      history.value = []
      historyError.value = ''
    }
  },
)

// 顶部搜索或站内跳转只改 query 时，复用当前页面而不是依赖重新挂载。
watch(
  () => route.query.keyword,
  (value) => {
    const next = String(value ?? '')
    if (next === keyword.value) return
    keyword.value = next
    if (next.trim()) void doSearch()
  },
)
</script>

<template>
  <div class="search-page">
    <PageHero
      eyebrow="检索 / SEARCH"
      title="搜索"
      description="档案、作品、课程与传承人，一次找到。"
    />

    <div class="cy-container page-body">
      <form class="cy-card search-bar" @submit.prevent="doSearch">
        <input v-model="keyword" class="search-input" type="search" placeholder="输入关键词后回车" autofocus aria-label="搜索关键词" />
        <button class="cy-btn-solid search-submit" type="submit" :disabled="searching">{{ searching ? '搜索中…' : '搜索' }}</button>
      </form>

      <div class="discovery" :class="{ guest: !auth.isLoggedIn }">
        <section v-if="auth.isLoggedIn" class="discovery-group" aria-labelledby="history-title">
          <header class="discovery-heading">
            <h2 id="history-title">最近搜索</h2>
            <button v-if="history.length" type="button" :disabled="historyBusy" @click="removeAllHistory">
              {{ clearingHistory ? '清空中…' : '清空' }}
            </button>
          </header>
          <p v-if="historyLoading" class="discovery-state" aria-busy="true">搜索历史加载中…</p>
          <div v-else-if="historyError" class="discovery-state error" role="alert">
            <span>{{ historyError }}</span><button type="button" @click="loadHistory">重试</button>
          </div>
          <p v-else-if="!history.length" class="discovery-state">暂无搜索历史，搜索后会自动保存。</p>
          <ul v-else class="keyword-list history-list">
            <li v-for="item in history" :key="item.id">
              <button class="keyword-button" type="button" :disabled="searching" @click="searchKeyword(item.keyword)">{{ item.keyword }}</button>
              <button
                class="history-delete"
                type="button"
                :disabled="historyBusy"
                :aria-label="`删除搜索历史 ${item.keyword}`"
                @click="removeHistory(item)"
              >{{ deletingHistoryId === item.id ? '…' : '×' }}</button>
            </li>
          </ul>
        </section>

        <section class="discovery-group" aria-labelledby="hot-title">
          <header class="discovery-heading"><h2 id="hot-title">热门搜索</h2><span>全站热词</span></header>
          <p v-if="hotLoading" class="discovery-state" aria-busy="true">热门搜索加载中…</p>
          <div v-else-if="hotError" class="discovery-state error" role="alert">
            <span>{{ hotError }}</span><button type="button" @click="loadHotKeywords">重试</button>
          </div>
          <p v-else-if="!hotKeywords.length" class="discovery-state">暂无热门搜索，来发起第一次检索吧。</p>
          <ul v-else class="keyword-list hot-list">
            <li v-for="(item, index) in hotKeywords" :key="item.keyword">
              <button class="keyword-button hot-keyword" type="button" :disabled="searching" @click="searchKeyword(item.keyword)">
                <span class="hot-rank">{{ String(index + 1).padStart(2, '0') }}</span>
                <span>{{ item.keyword }}</span>
                <small>{{ item.searchCount }} 次</small>
              </button>
            </li>
          </ul>
        </section>
      </div>

      <div v-if="errorMsg" class="notice" role="alert">{{ errorMsg }} <button v-if="keyword.trim()" type="button" @click="doSearch">重试</button></div>
      <div v-if="searching" class="cy-card empty" aria-busy="true">搜索中…</div>
      <template v-else-if="hasSearched && result">
        <section v-if="result.masters.length" class="cy-card group">
          <h2>传承人（{{ result.masters.length }}）</h2>
          <ul class="list master-list">
            <li v-for="item in result.masters" :key="'m-' + item.userId">
              <RouterLink :to="`/masters/${item.userId}`">
                <img v-if="item.avatarUrl && !avatarBroken.has(item.userId)" :src="fileThumb(item.avatarUrl, 96)" :alt="item.nickname" @error="markAvatarBroken(item.userId)" />
                <span v-else class="master-avatar">{{ item.nickname.slice(0, 1) }}</span>
                <span class="title"><strong>{{ item.nickname }}</strong><small v-if="item.bio">{{ item.bio }}</small></span>
                <span class="tag">{{ item.craftType || item.realName || '传承人' }}</span>
              </RouterLink>
            </li>
          </ul>
        </section>

        <section v-if="result.archives.length" class="cy-card group">
          <h2>非遗档案（{{ result.archives.length }}）</h2>
          <ul class="list"><li v-for="item in result.archives" :key="'a-' + item.id"><RouterLink :to="`/archives/${item.id}`"><span class="title">{{ item.name }}</span><span class="tag">{{ item.craftType }}</span></RouterLink></li></ul>
        </section>
        <section v-if="result.courses.length" class="cy-card group">
          <h2>课程（{{ result.courses.length }}）</h2>
          <ul class="list"><li v-for="item in result.courses" :key="'c-' + item.id"><RouterLink :to="`/courses/${item.id}`"><span class="title">{{ item.title }}</span><span class="tag">{{ item.craftType }}</span></RouterLink></li></ul>
        </section>
        <section v-if="result.posts.length" class="cy-card group">
          <h2>动态（{{ result.posts.length }}）</h2>
          <ul class="list"><li v-for="item in result.posts" :key="'p-' + item.id"><RouterLink to="/posts"><span class="title">{{ item.content }}</span><span v-if="item.topic" class="tag">#{{ item.topic }}</span></RouterLink></li></ul>
        </section>
        <section v-if="result.works.length" class="cy-card group">
          <h2>作品（{{ result.works.length }}）</h2>
          <ul class="list"><li v-for="item in result.works" :key="'w-' + item.id"><RouterLink :to="`/gallery/${item.id}`"><span class="title">{{ item.title }}</span></RouterLink></li></ul>
        </section>
        <div v-if="hasNoResults" class="cy-card empty"><p>没有找到相关公开结果，请更换关键词。</p></div>
      </template>
      <div v-else-if="!errorMsg" class="cy-card empty"><p>在上方搜索框输入关键词开始检索。</p></div>
    </div>
  </div>
</template>

<style scoped>
.page-body {
  padding-block: clamp(64px, 7vw, 88px) clamp(64px, 8vw, 96px);
}

.cy-card.search-bar {
  display: flex;
  align-items: flex-end;
  gap: clamp(16px, 3vw, 32px);
  padding: 0 0 18px;
  margin: 0 0 clamp(8px, 1.5vw, 16px);
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
}

.search-input {
  flex: 1;
  min-width: 0;
  height: 56px;
  padding: 0;
  border: 0;
  border-bottom: 1px solid var(--ink);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(19px, 2.2vw, 25px);
  letter-spacing: 0.02em;
  outline: none;
}

.search-input::placeholder {
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 14px;
  letter-spacing: 0.04em;
}

.search-submit {
  flex-shrink: 0;
  height: 44px;
  padding: 0 26px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.search-submit:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  opacity: 1;
}

.discovery {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: clamp(28px, 5vw, 64px);
  padding: 24px 0 32px;
  border-bottom: 1px solid var(--hair);
}

.discovery.guest {
  grid-template-columns: 1fr;
}

.discovery-group {
  min-width: 0;
}

.discovery-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.discovery-heading h2 {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.discovery-heading > span {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.discovery-heading button,
.discovery-state button {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 12px;
}

.discovery-heading button:hover:not(:disabled),
.discovery-state button:hover {
  color: var(--cinnabar);
}

.discovery-heading button:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.discovery-state {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  min-height: 44px;
  margin: 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.discovery-state.error {
  color: var(--cinnabar);
}

.discovery-state.error button {
  color: inherit;
}

.keyword-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.keyword-list li {
  display: flex;
  min-width: 0;
  align-items: center;
  border: 1px solid var(--hair);
  background: var(--paper-2);
}

.keyword-button {
  min-width: 0;
  padding: 9px 12px;
  overflow: hidden;
  border: 0;
  background: none;
  color: var(--ink-2);
  cursor: pointer;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--dur) ease, background-color var(--dur) ease;
}

.keyword-button:hover:not(:disabled) {
  background: var(--bg-deep);
  color: var(--cinnabar);
}

.keyword-button:disabled {
  cursor: wait;
  opacity: 0.55;
}

.history-delete {
  align-self: stretch;
  padding: 0 10px;
  border: 0;
  border-left: 1px solid var(--hair);
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 17px;
}

.history-delete:hover:not(:disabled) {
  color: var(--cinnabar);
}

.history-delete:disabled {
  cursor: not-allowed;
  opacity: 0.45;
}

.hot-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 20px;
}

.hot-list li {
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
}

.hot-keyword {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 10px;
  padding-inline: 0;
  text-align: left;
}

.hot-keyword > span:nth-child(2) {
  overflow: hidden;
  text-overflow: ellipsis;
}

.hot-keyword small {
  margin-left: auto;
  color: var(--ink-3);
  font-size: 10px;
  white-space: nowrap;
}

.hot-rank {
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 14px;
}

.notice {
  margin: 18px 0 0;
  padding: 10px 0 10px 14px;
  border-left: 2px solid var(--cinnabar);
  background: transparent;
  color: var(--cinnabar);
  font-size: 13px;
}

.notice button {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: none;
  color: inherit;
  font-size: 12px;
  cursor: pointer;
}

.cy-card.group {
  padding: clamp(32px, 4vw, 44px) 0 0;
  margin: 0;
  border: 0;
  border-top: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
}

.group:first-of-type {
  border-top: 0;
}

.group + .group {
  border-top: 1px solid var(--hair);
}

.group h2 {
  margin: 0 0 8px;
  padding: 0;
  border: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(20px, 2.2vw, 24px);
  font-weight: 600;
  letter-spacing: 0.02em;
}

.list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.list li {
  border-bottom: 0;
}

.list li + li {
  border-top: 1px solid var(--hair);
}

.list a {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 0;
  color: inherit;
  text-decoration: none;
  transition: color var(--dur) ease;
}

.list a:hover {
  background: transparent;
}

.list .title {
  display: -webkit-box;
  flex: 1;
  overflow: hidden;
  color: var(--ink);
  font-size: 15px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  transition: color var(--dur) ease;
}

.list a:hover .title {
  color: var(--cinnabar);
}

.list .tag {
  padding: 0;
  border: 0;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.14em;
  white-space: nowrap;
}

.master-list img,
.master-avatar {
  display: grid;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 50%;
  background: var(--bg-deep);
  color: var(--gold-deep);
  font-family: var(--serif);
  object-fit: cover;
}

.master-list .title {
  display: flex;
  flex-direction: column;
  gap: 2px;
  overflow: visible;
}

.master-list .title strong {
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.master-list small {
  overflow: hidden;
  color: var(--ink-3);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cy-card.empty {
  display: flex;
  min-height: 240px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
  letter-spacing: 0.04em;
}

@media (max-width: 640px) {
  .page-body {
    padding-block: 40px 64px;
  }

  .cy-card.search-bar {
    flex-direction: column;
    align-items: stretch;
    gap: 16px;
  }

  .search-input {
    height: 48px;
  }

  .search-submit {
    width: 100%;
  }

  .discovery,
  .hot-list {
    grid-template-columns: 1fr;
  }

  .discovery {
    gap: 28px;
  }

  .history-list {
    gap: 8px;
  }
}
</style>
