<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { fetchGallery, fetchMyWorks, type Work } from '@/api/work'
import { fileThumb } from '@/utils/image'

const props = withDefaults(defineProps<{
  selectedIds: number[]
  disabled?: boolean
}>(), {
  disabled: false,
})

const emit = defineEmits<{
  add: [work: Work]
}>()

type Source = 'mine' | 'gallery'
const PAGE_SIZE = 12
const source = ref<Source>('mine')
const works = ref<Work[]>([])
const loading = ref(true)
const error = ref('')
const page = ref(1)
const total = ref(0)
const keyword = ref('')
const appliedKeyword = ref('')
const brokenImages = ref<Set<number>>(new Set())
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const selectableWorks = computed(() => works.value.filter((work) => work.status === 'APPROVED'))

function resolveError(cause: unknown) {
  if (!axios.isAxiosError(cause)) return '作品加载失败，请稍后重试'
  const status = cause.response?.status
  if (status === 401) return '登录已失效，请重新登录后选择作品'
  if (status === 403) return '当前账号无权读取这些作品'
  if (!cause.response) return '无法连接服务器，请稍后重试'
  return cause.response.data?.message ?? '作品加载失败，请稍后重试'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = source.value === 'mine'
      ? await fetchMyWorks({ page: page.value, size: PAGE_SIZE })
      : await fetchGallery({
          page: page.value,
          size: PAGE_SIZE,
          keyword: appliedKeyword.value || undefined,
        })
    works.value = result.records
    total.value = result.total
    brokenImages.value = new Set()
  } catch (cause) {
    works.value = []
    total.value = 0
    error.value = resolveError(cause)
  } finally {
    loading.value = false
  }
}

function switchSource(next: Source) {
  if (source.value === next) return
  source.value = next
  page.value = 1
  keyword.value = ''
  appliedKeyword.value = ''
  void load()
}

function search() {
  appliedKeyword.value = keyword.value.trim()
  page.value = 1
  void load()
}

function changePage(next: number) {
  if (next < 1 || next > totalPages.value || next === page.value || loading.value) return
  page.value = next
  void load()
}

function isSelected(id: number) {
  return props.selectedIds.includes(id)
}

function markBroken(id: number) {
  brokenImages.value = new Set(brokenImages.value).add(id)
}

onMounted(() => { void load() })
</script>

<template>
  <section class="picker" aria-labelledby="work-picker-title">
    <header class="picker-heading">
      <div>
        <h3 id="work-picker-title">添加公开作品</h3>
        <p>仅可选择审核状态为 APPROVED（已公开）的作品。</p>
      </div>
      <div class="source-tabs" aria-label="作品来源">
        <button type="button" :class="{ active: source === 'mine' }" :aria-pressed="source === 'mine'" @click="switchSource('mine')">我的已公开作品</button>
        <button type="button" :class="{ active: source === 'gallery' }" :aria-pressed="source === 'gallery'" @click="switchSource('gallery')">公开展厅</button>
      </div>
    </header>

    <form v-if="source === 'gallery'" class="picker-search" @submit.prevent="search">
      <input v-model="keyword" type="search" maxlength="100" placeholder="搜索公开作品标题或说明" aria-label="搜索可收录的公开作品" />
      <button type="submit" :disabled="loading">搜索</button>
    </form>

    <div v-if="loading" class="picker-state" aria-busy="true">正在读取真实作品数据…</div>
    <div v-else-if="error" class="picker-state error" role="alert">
      <p>{{ error }}</p>
      <button type="button" @click="load">重试</button>
    </div>
    <div v-else-if="selectableWorks.length === 0" class="picker-state">
      <template v-if="source === 'mine'">本页没有已公开作品。待审核或未通过的作品不能加入策展，可翻页查看或切换到公开展厅。</template>
      <template v-else>没有找到可收录的公开作品，请更换关键词。</template>
    </div>

    <template v-else>
      <div class="picker-grid">
        <article v-for="work in selectableWorks" :key="work.id" class="picker-work">
          <div class="picker-image">
            <img
              v-if="(work.imageUrl || work.coverUrl) && !brokenImages.has(work.id)"
              :src="fileThumb(work.imageUrl || work.coverUrl, 360)"
              :alt="work.title"
              loading="lazy"
              decoding="async"
              @error="markBroken(work.id)"
            />
            <div v-else class="image-fallback">图片暂不可见</div>
            <span>APPROVED</span>
          </div>
          <div class="picker-work-body">
            <h4>{{ work.title }}</h4>
            <p>{{ work.author?.nickname || '承艺作者' }}</p>
            <button
              type="button"
              :disabled="disabled || isSelected(work.id) || selectedIds.length >= 50"
              @click="emit('add', work)"
            >
              {{ isSelected(work.id) ? '已加入' : selectedIds.length >= 50 ? '已达 50 件上限' : '+ 加入策展' }}
            </button>
          </div>
        </article>
      </div>

      <nav v-if="totalPages > 1" class="picker-pagination" aria-label="可选作品分页">
        <button type="button" :disabled="page === 1 || loading" @click="changePage(page - 1)">上一页</button>
        <span>{{ page }} / {{ totalPages }}</span>
        <button type="button" :disabled="page === totalPages || loading" @click="changePage(page + 1)">下一页</button>
      </nav>
    </template>
  </section>
</template>

<style scoped>
.picker {
  padding-top: 26px;
  border-top: 1px solid var(--hair);
}

.picker-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
}

.picker-heading h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: 21px;
  font-weight: 600;
}

.picker-heading p {
  margin: 7px 0 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.source-tabs {
  display: flex;
  flex: 0 0 auto;
  gap: 16px;
}

.source-tabs button {
  padding: 5px 0 8px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--ink-3);
  font-size: 12px;
  cursor: pointer;
}

.source-tabs button.active {
  border-bottom-color: var(--gold);
  color: var(--ink);
}

.picker-search {
  display: flex;
  max-width: 440px;
  margin-top: 20px;
  border-bottom: 1px solid var(--hair);
}

.picker-search input {
  flex: 1;
  min-width: 0;
  height: 38px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
}

.picker-search button, .picker-state button, .picker-pagination button {
  border: 0;
  background: transparent;
  color: var(--gold-deep);
  cursor: pointer;
}

.picker-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
  margin-top: 22px;
}

.picker-work { min-width: 0; }

.picker-image {
  position: relative;
  aspect-ratio: 1;
  overflow: hidden;
  background: var(--bg-deep);
}

.picker-image img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.picker-image > span {
  position: absolute;
  right: 7px;
  bottom: 7px;
  padding: 3px 5px;
  background: rgba(18, 17, 13, 0.72);
  color: var(--cream);
  font-size: 8px;
  letter-spacing: 0.08em;
}

.image-fallback {
  display: grid;
  width: 100%;
  height: 100%;
  place-items: center;
  color: var(--ink-3);
  font-size: 11px;
}

.picker-work-body { padding-top: 10px; }

.picker-work h4 {
  margin: 0;
  overflow: hidden;
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.picker-work p {
  margin: 5px 0 8px;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.picker-work-body button {
  padding: 4px 0;
  border: 0;
  border-bottom: 1px solid var(--gold);
  background: transparent;
  color: var(--gold-deep);
  font-size: 12px;
  cursor: pointer;
}

.picker-work-body button:disabled {
  border-bottom-color: transparent;
  color: var(--ink-3);
  cursor: not-allowed;
  opacity: 0.65;
}

.picker-state {
  margin-top: 20px;
  padding: 34px 18px;
  border: 1px dashed var(--hair);
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
  text-align: center;
}

.picker-state p { margin: 0 0 8px; }
.picker-state.error { color: var(--cinnabar); }

.picker-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 18px;
  margin-top: 24px;
  color: var(--ink-3);
  font-size: 12px;
}

.picker-pagination button:disabled { cursor: not-allowed; opacity: 0.4; }

@media (max-width: 1100px) {
  .picker-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}

@media (max-width: 760px) {
  .picker-heading { align-items: flex-start; flex-direction: column; }
  .picker-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 420px) {
  .source-tabs { gap: 12px; }
  .source-tabs button { font-size: 11px; }
}
</style>
