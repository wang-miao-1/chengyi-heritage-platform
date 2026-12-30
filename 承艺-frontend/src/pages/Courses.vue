<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchCourses, fetchCourseFacets, fetchDashboard, type Course, type LearningDashboard } from '@/api/course'
import { fetchCraftTypes } from '@/api/category'
import { fileThumb } from '@/utils/image'
import { scrollToList } from '@/utils/scroll'
import { useAuthStore } from '@/stores/auth'
import CourseManager from '@/components/learning/CourseManager.vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'

const auth = useAuthStore()
const loading = ref(true)
const errorMsg = ref('')
const records = ref<Course[]>([])
const listRef = ref<HTMLElement | null>(null)
const total = ref(0)
const page = ref(1)
const size = 12
const brokenCovers = ref<Set<number>>(new Set())
const filterCraft = ref('')
const filterDiff = ref('')
const showManager = ref(false)
const dashboard = ref<LearningDashboard | null>(null)
const canManage = computed(() => auth.user?.role === 'MASTER' || auth.user?.role === 'ADMIN')
const difficultyNames = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '精通' }

const categoryCraftTypes = ref<string[]>([])
const difficulties = [
  { value: 'BEGINNER', label: '入门' },
  { value: 'INTERMEDIATE', label: '进阶' },
  { value: 'ADVANCED', label: '精通' },
]
const facets = ref<{ crafts: Record<string, number>; difficulties: Record<string, number> } | null>(null)
// 技艺筛选项来自后台分类；接口异常时退回课程 facets 里真实出现过的类型
const craftTypes = computed(() => (categoryCraftTypes.value.length
  ? categoryCraftTypes.value
  : Object.keys(facets.value?.crafts ?? {})))
// 只显示真实有课程的选项，避免选中后结果为空
const availableCraftTypes = computed(() => facets.value
  ? craftTypes.value.filter((item) => item === filterCraft.value || (facets.value?.crafts[item] ?? 0) > 0)
  : craftTypes.value)
const availableDifficulties = computed(() => facets.value
  ? difficulties.filter((item) => item.value === filterDiff.value || (facets.value?.difficulties[item.value] ?? 0) > 0)
  : difficulties)

function markBroken(id: number) {
  brokenCovers.value = new Set(brokenCovers.value).add(id)
}

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    const params: { page: number; size: number; craftType?: string; difficulty?: string } = { page: page.value, size }
    if (filterCraft.value) params.craftType = filterCraft.value
    if (filterDiff.value) params.difficulty = filterDiff.value
    const result = await fetchCourses(params)
    records.value = result.records
    total.value = result.total
  } catch (e) {
    errorMsg.value = axios.isAxiosError(e) ? e.response?.data?.message ?? '加载失败' : '加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function applyFilter() {
  page.value = 1
  load()
}

function resetFilter() {
  filterCraft.value = ''
  filterDiff.value = ''
  page.value = 1
  load()
}

function changePage(next: number) {
  page.value = next
  void load()
  scrollToList(listRef.value)
}

async function loadFacets() {
  try {
    facets.value = await fetchCourseFacets()
  } catch {
    facets.value = null
  }
}

async function loadCraftTypes() {
  try {
    categoryCraftTypes.value = await fetchCraftTypes()
  } catch {
    categoryCraftTypes.value = []
  }
}

onMounted(async () => {
  void loadFacets()
  void loadCraftTypes()
  await load()
  if (auth.isLoggedIn) {
    try { dashboard.value = await fetchDashboard() } catch { dashboard.value = null }
  }
})
</script>

<template>
  <div class="courses-page">
    <PageHero
      eyebrow="课程 / COURSES"
      title="课程学习"
      description="从一道工序开始，跟随传承人完成第一次动手。"
    >
      <div class="hero-actions">
        <RouterLink class="hero-link" to="/learning-path">学习路径 <span aria-hidden="true">→</span></RouterLink>
        <button v-if="canManage" class="hero-link" type="button" @click="showManager = !showManager">
          {{ showManager ? '返回课程' : '课程管理' }}
        </button>
      </div>
    </PageHero>

    <div class="cy-container content">
      <CourseManager v-if="showManager && canManage" @close="showManager = false" @changed="load" />
      <template v-else>
        <section v-if="dashboard" class="cy-card dashboard">
          <div class="stat"><strong>{{ dashboard.courseCount }}</strong><span>在学课程</span></div>
          <div class="stat"><strong>{{ dashboard.completedChapterCount }}</strong><span>已完成章节</span></div>
          <div class="stat"><strong>{{ dashboard.completedCourseCount }}</strong><span>已完成课程</span></div>
          <RouterLink v-if="dashboard.courses[0]" class="continue" :to="`/courses/${dashboard.courses[0].course.id}`">
            继续学习：{{ dashboard.courses[0].course.title }} <span aria-hidden="true">→</span>
          </RouterLink>
        </section>

        <section class="cy-card filter-bar">
          <div class="filter-group">
            <label for="filter-craft">工艺类别</label>
            <select id="filter-craft" v-model="filterCraft" @change="applyFilter">
              <option value="">全部</option>
              <option v-for="c in availableCraftTypes" :key="c" :value="c">{{ c }}</option>
            </select>
          </div>
          <div class="filter-group">
            <label for="filter-diff">难度</label>
            <select id="filter-diff" v-model="filterDiff" @change="applyFilter">
              <option value="">全部</option>
              <option v-for="d in availableDifficulties" :key="d.value" :value="d.value">{{ d.label }}</option>
            </select>
          </div>
          <button class="reset" type="button" @click="resetFilter">重置</button>
        </section>

        <p v-if="errorMsg" class="notice" role="alert">{{ errorMsg }}</p>
        <CySkeleton v-if="loading" variant="cards" :count="6" />
        <template v-else>
          <div v-if="records.length === 0" class="cy-card empty"><p>暂无课程。</p></div>
          <div v-else ref="listRef" class="grid">
            <RouterLink v-for="item in records" :key="item.id" :to="`/courses/${item.id}`" class="cy-card course-card">
              <div class="cover">
                <img
                  v-if="item.coverUrl && !brokenCovers.has(item.id)"
                  :src="fileThumb(item.coverUrl, 640)"
                  :alt="item.title"
                  loading="lazy"
                  decoding="async"
                  @error="markBroken(item.id)"
                />
                <span v-else class="fallback">{{ item.craftType }}</span>
              </div>
              <div class="body">
                <div class="tags">
                  <span class="tag craft">{{ item.craftType }}</span>
                  <span class="tag diff">{{ difficultyNames[item.difficulty] }}</span>
                </div>
                <h3>{{ item.title }}</h3>
                <p class="intro">{{ item.intro }}</p>
                <div class="meta">
                  <span v-if="item.teacherName">{{ item.teacherName }}</span>
                  <span v-if="item.chapterCount != null">· {{ item.chapterCount }} 章</span>
                  <span class="stat">· {{ item.viewCount }} 阅</span>
                </div>
              </div>
            </RouterLink>
          </div>
          <nav v-if="total > size" class="pagination" aria-label="课程分页">
            <button type="button" :disabled="page === 1" @click="changePage(page - 1)">上一页</button>
            <span>{{ page }} / {{ Math.ceil(total / size) }}</span>
            <button type="button" :disabled="page >= Math.ceil(total / size)" @click="changePage(page + 1)">下一页</button>
          </nav>
        </template>
      </template>
    </div>
  </div>
</template>

<style scoped>
.content {
  padding-block: clamp(64px, 7vw, 88px) clamp(64px, 8vw, 96px);
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  margin-top: 22px;
}

.hero-link {
  padding: 0 0 4px;
  border: 0;
  border-bottom: 1px solid rgba(248, 243, 231, 0.28);
  background: transparent;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.14em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.hero-link:hover {
  border-bottom-color: var(--gold);
  color: var(--gold);
}

.cy-card.dashboard {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: clamp(24px, 4vw, 56px);
  padding: 26px 0;
  margin-bottom: 0;
  border: 0;
  border-block: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
}

.dashboard .stat {
  display: grid;
  gap: 6px;
}

.dashboard strong {
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(26px, 2.6vw, 32px);
  font-weight: 600;
  line-height: 1;
}

.dashboard span {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.dashboard .continue {
  max-width: 40%;
  margin-left: auto;
  padding-bottom: 3px;
  overflow: hidden;
  border-bottom: 1px solid transparent;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.dashboard .continue:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.cy-card.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: clamp(20px, 3vw, 40px);
  padding-block: 24px;
  margin-bottom: 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
}

.filter-group {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.filter-group label {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.filter-group select {
  min-width: 156px;
  height: 34px;
  padding: 0 22px 0 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 14px;
  outline: none;
  transition: border-color var(--dur) ease;
}

.filter-group select:focus {
  border-bottom-color: var(--ink);
}

.reset {
  padding: 0 0 6px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.1em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.reset:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.notice {
  margin: 24px 0 0;
  padding: 10px 0 10px 14px;
  border-left: 2px solid var(--cinnabar);
  background: transparent;
  color: var(--cinnabar);
  font-size: 13px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  column-gap: clamp(20px, 2.4vw, 32px);
  row-gap: clamp(36px, 4vw, 52px);
  padding-top: clamp(32px, 4vw, 48px);
}

.cy-card.course-card {
  display: flex;
  flex-direction: column;
  padding: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: inherit;
  text-decoration: none;
}

.course-card:hover {
  transform: none;
  box-shadow: none;
}

.cover {
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: var(--bg-deep);
}

.cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 700ms var(--ease-out);
}

.course-card:hover .cover img {
  transform: scale(1.03);
}

.fallback {
  display: flex;
  width: 100%;
  height: 100%;
  align-items: center;
  justify-content: center;
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 22px;
  letter-spacing: 0.3em;
}

.body {
  flex: 1;
  padding: 18px 0 0;
}

.tags {
  display: flex;
  gap: 10px;
  margin-bottom: 10px;
}

.tag {
  padding: 0;
  border: 0;
  font-size: 11px;
  letter-spacing: 0.16em;
}

.tag.craft {
  color: var(--gold-deep);
}

.tag.diff {
  color: var(--ink-3);
}

.tag.diff::before {
  margin-right: 10px;
  color: rgba(38, 34, 28, 0.3);
  content: '·';
}

.body h3 {
  margin: 0 0 8px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(20px, 1.8vw, 23px);
  font-weight: 600;
  line-height: 1.35;
  letter-spacing: 0.01em;
  transition: color var(--dur) ease;
}

.course-card:hover .body h3 {
  color: var(--cinnabar);
}

.intro {
  display: -webkit-box;
  margin: 0 0 12px;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.meta {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.meta .stat {
  float: right;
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
  font-size: 12px;
  letter-spacing: 0.08em;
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
  min-height: 220px;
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

@media (max-width: 900px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .cy-card.dashboard {
    gap: 28px;
  }

  .dashboard .continue {
    width: 100%;
    max-width: none;
    margin-left: 0;
  }
}

@media (max-width: 640px) {
  .content {
    padding-block: 40px 64px;
  }

  .grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .hero-actions {
    gap: 18px;
  }

  .cy-card.dashboard {
    gap: 22px 32px;
  }

  .cy-card.filter-bar {
    gap: 18px;
  }

  .filter-group {
    flex: 1 1 100%;
  }

  .filter-group select {
    width: 100%;
  }
}
</style>
