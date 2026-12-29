<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchPublicCurations, type PublicCurationSummary } from '@/api/curation'
import PageHero from '@/components/PageHero.vue'
import { fileThumb } from '@/utils/image'
import { scrollToList } from '@/utils/scroll'

const PAGE_SIZE = 12
const loading = ref(true)
const error = ref('')
const curations = ref<PublicCurationSummary[]>([])
const total = ref(0)
const page = ref(1)
const listRef = ref<HTMLElement | null>(null)
const brokenCovers = ref<Set<number>>(new Set())
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))

function resolveError(cause: unknown) {
  if (!axios.isAxiosError(cause)) return '专题加载失败，请稍后重试'
  if (!cause.response) return '无法连接服务器，请确认后端已启动'
  return cause.response.data?.message ?? '专题加载失败，请稍后重试'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await fetchPublicCurations({ page: page.value, size: PAGE_SIZE })
    curations.value = result.records
    total.value = result.total
    brokenCovers.value = new Set()
  } catch (cause) {
    curations.value = []
    error.value = resolveError(cause)
  } finally {
    loading.value = false
  }
}

function changePage(next: number) {
  if (next < 1 || next > totalPages.value || next === page.value || loading.value) return
  page.value = next
  void load()
  scrollToList(listRef.value)
}

function markCoverBroken(id: number) {
  brokenCovers.value = new Set(brokenCovers.value).add(id)
}

function formatDate(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : date.toLocaleDateString('zh-CN')
}

onMounted(() => { void load() })
</script>

<template>
  <div class="curations-page">
    <PageHero
      eyebrow="专题策展 / CURATIONS"
      title="以作品，讲述一个主题"
      description="策展人将公开作品重新编排，用顺序与注解呈现工艺、记忆和灵感之间的联系。"
    />

    <main ref="listRef" class="cy-container page-body">
      <header class="list-heading">
        <div>
          <p class="eyebrow">正在展出 / ON VIEW</p>
          <h2>公开专题</h2>
        </div>
        <p v-if="!loading && !error" class="count" aria-live="polite">共 {{ total }} 个专题</p>
      </header>

      <div v-if="loading" class="curation-grid" aria-label="公开专题加载中" aria-busy="true">
        <div v-for="n in 6" :key="n" class="skeleton-card">
          <div class="skeleton-cover" />
          <div class="skeleton-line wide" />
          <div class="skeleton-line" />
        </div>
      </div>

      <section v-else-if="error" class="state" role="alert">
        <p class="state-mark">!</p>
        <h2>暂时无法读取专题</h2>
        <p>{{ error }}</p>
        <button type="button" class="cy-btn" @click="load">重新加载</button>
      </section>

      <section v-else-if="curations.length === 0" class="state">
        <p class="state-mark">展</p>
        <h2>还没有公开专题</h2>
        <p>先从数字展厅欣赏作品，或登录后创建自己的公开策展。</p>
        <div class="state-actions">
          <RouterLink to="/gallery" class="cy-btn">前往数字展厅</RouterLink>
          <RouterLink to="/curations/mine" class="text-link">管理我的策展 →</RouterLink>
        </div>
      </section>

      <template v-else>
        <div class="curation-grid">
          <article v-for="(curation, index) in curations" :key="curation.id" class="curation-card">
            <RouterLink :to="`/curations/${curation.id}`" class="card-link">
              <div class="cover">
                <img
                  v-if="curation.coverUrl && !brokenCovers.has(curation.id)"
                  :src="fileThumb(curation.coverUrl, 720)"
                  :alt="`${curation.title}封面`"
                  loading="lazy"
                  decoding="async"
                  @error="markCoverBroken(curation.id)"
                />
                <div v-else class="cover-fallback" aria-label="暂无封面">
                  <span>{{ String(index + 1 + (page - 1) * PAGE_SIZE).padStart(2, '0') }}</span>
                  <strong>专题策展</strong>
                </div>
                <span class="item-count">{{ curation.itemCount }} 件公开作品</span>
              </div>
              <div class="card-body">
                <p class="curator">策展人 · {{ curation.ownerNickname || '承艺用户' }}</p>
                <h3>{{ curation.title }}</h3>
                <p v-if="curation.description" class="description">{{ curation.description }}</p>
                <div class="card-foot">
                  <time v-if="formatDate(curation.publishedAt)" :datetime="curation.publishedAt">
                    {{ formatDate(curation.publishedAt) }} 发布
                  </time>
                  <span>阅读专题 →</span>
                </div>
              </div>
            </RouterLink>
          </article>
        </div>

        <nav v-if="totalPages > 1" class="pagination" aria-label="公开专题分页">
          <button type="button" :disabled="page === 1" @click="changePage(page - 1)">上一页</button>
          <span>第 {{ page }} / {{ totalPages }} 页</span>
          <button type="button" :disabled="page === totalPages" @click="changePage(page + 1)">下一页</button>
        </nav>
      </template>
    </main>
  </div>
</template>

<style scoped>
.page-body {
  padding-block: clamp(48px, 6vw, 80px) clamp(64px, 8vw, 104px);
}

.list-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--hair);
}

.eyebrow {
  margin: 0 0 10px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.list-heading h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(26px, 3vw, 36px);
  font-weight: 600;
}

.count {
  margin: 0 0 5px;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.curation-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(30px, 4vw, 52px) clamp(20px, 2.6vw, 34px);
  margin-top: 34px;
}

.card-link {
  display: block;
  height: 100%;
  color: inherit;
  text-decoration: none;
}

.cover {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--ink-deep);
}

.cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 350ms var(--ease-out);
}

.card-link:hover .cover img {
  transform: scale(1.035);
}

.cover-fallback {
  display: flex;
  width: 100%;
  height: 100%;
  flex-direction: column;
  justify-content: space-between;
  box-sizing: border-box;
  padding: 24px;
  background:
    radial-gradient(circle at 85% 15%, rgba(176, 141, 87, 0.26), transparent 45%),
    linear-gradient(145deg, #24231e, #373128);
  color: var(--cream);
}

.cover-fallback span {
  color: var(--gold);
  font-family: var(--serif);
  font-size: 34px;
}

.cover-fallback strong {
  align-self: flex-end;
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 500;
  letter-spacing: 0.16em;
}

.item-count {
  position: absolute;
  right: 12px;
  bottom: 12px;
  padding: 5px 9px;
  background: rgba(18, 17, 13, 0.76);
  color: var(--cream);
  font-size: 11px;
  letter-spacing: 0.04em;
}

.card-body {
  padding-top: 18px;
}

.curator {
  margin: 0 0 9px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.1em;
}

.card-body h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(22px, 2vw, 27px);
  font-weight: 600;
  line-height: 1.35;
  transition: color var(--dur) ease;
}

.card-link:hover h3 {
  color: var(--cinnabar);
}

.description {
  display: -webkit-box;
  margin: 11px 0 0;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.85;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 18px;
  padding-top: 13px;
  border-top: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 11px;
}

.card-foot span {
  color: var(--gold-deep);
  white-space: nowrap;
}

.state {
  display: flex;
  min-height: 340px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 48px 22px;
  border-bottom: 1px solid var(--hair);
  text-align: center;
}

.state-mark {
  display: grid;
  width: 48px;
  height: 48px;
  margin: 0 0 4px;
  place-items: center;
  border: 1px solid var(--gold);
  border-radius: 50%;
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 20px;
}

.state h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 25px;
  font-weight: 600;
}

.state > p:not(.state-mark) {
  max-width: 480px;
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
}

.state .cy-btn {
  margin-top: 8px;
  cursor: pointer;
}

.state-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 18px;
  margin-top: 8px;
}

.text-link {
  color: var(--gold-deep);
  font-size: 13px;
  text-decoration: none;
}

.pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  margin-top: 52px;
  color: var(--ink-3);
  font-size: 12px;
}

.pagination button {
  padding: 6px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--ink-2);
  cursor: pointer;
}

.pagination button:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.skeleton-cover {
  aspect-ratio: 4 / 3;
  background: linear-gradient(90deg, #eee6d8 25%, #e3d9c7 37%, #eee6d8 63%);
  background-size: 400% 100%;
  animation: shine 1.4s ease infinite;
}

.skeleton-line {
  width: 62%;
  height: 12px;
  margin-top: 14px;
  background: #e9e0d1;
}

.skeleton-line.wide {
  width: 86%;
  height: 24px;
  margin-top: 20px;
}

@keyframes shine {
  0% { background-position: 100% 50%; }
  100% { background-position: 0 50%; }
}

@media (max-width: 960px) {
  .curation-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 600px) {
  .curation-grid { grid-template-columns: 1fr; }
  .list-heading { align-items: flex-start; }
  .card-body h3 { font-size: 24px; }
}

@media (prefers-reduced-motion: reduce) {
  .cover img, .skeleton-cover { transition: none; animation: none; }
}
</style>
