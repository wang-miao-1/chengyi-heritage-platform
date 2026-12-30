<script setup lang="ts">
import axios from 'axios'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import {
  fetchCourse,
  markComplete,
  markProgress,
  type CourseDetail,
  type CourseProgress,
} from '@/api/course'
import { fetchInteractionStatus, toggleLike } from '@/api/interaction'
import VideoPlayer from '@/components/learning/VideoPlayer.vue'
import ChapterNotes from '@/components/learning/ChapterNotes.vue'
import ChapterPractice from '@/components/learning/ChapterPractice.vue'
import CheckInPanel from '@/components/learning/CheckInPanel.vue'
import CertificatePanel from '@/components/learning/CertificatePanel.vue'
import CourseQuizPanel from '@/components/learning/CourseQuizPanel.vue'
import PageHero from '@/components/PageHero.vue'
import { useToast } from '@/composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { toast } = useToast()
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<CourseDetail | null>(null)
const activeChapterId = ref<number | null>(null)
const progressMap = ref(new Map<number, CourseProgress>())
/** 本次进入课程时命中的续播记录，用于页面上的「继续上次学习」提示 */
const resumeProgress = ref<CourseProgress | null>(null)
const currentPosition = ref(0)
const lastSavedPosition = ref(0)
const liked = ref(false)
const activeTab = ref<'notes' | 'practice'>('notes')
const courseId = computed(() => Number(route.params.id))
const course = computed(() => detail.value?.course)
const chapters = computed(() => detail.value?.chapters ?? [])
const activeChapter = computed(() => chapters.value.find((item) => item.id === activeChapterId.value))
const activeCompleted = computed(() => activeChapterId.value ? progressMap.value.get(activeChapterId.value)?.completed : false)
const difficultyNames = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '精通' }
const difficultyLabel = computed(() => (course.value ? difficultyNames[course.value.difficulty] : ''))

function errorText(error: unknown, fallback: string) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? fallback : fallback
}

function progressTime(item: CourseProgress) {
  return item.updatedAt ? new Date(item.updatedAt).getTime() : 0
}

/**
 * 从接口返回的学习记录里挑出续播章节：
 * 只有「有播放进度」或「已完成」的记录才算真正看过，避免点开却没播放的空记录把默认章节带偏；
 * 多条记录时取最近更新的一条，没有记录则由课程数据里的第一个章节兜底。
 */
function resolveResumeProgress(): CourseProgress | null {
  const watched = chapters.value
    .map((chapter) => progressMap.value.get(chapter.id))
    .filter((item): item is CourseProgress => Boolean(item) && (item!.completed || item!.lastPosition > 0))
  return watched.sort((a, b) => progressTime(b) - progressTime(a))[0] ?? null
}

/** 秒数统一格式化为 mm:ss，章节时长单位以接口数据为准，不在页面写死。 */
function formatDuration(seconds?: number | null) {
  if (!seconds || seconds <= 0) return ''
  const minutes = Math.floor(seconds / 60)
  const rest = Math.round(seconds % 60)
  return `${minutes}:${String(rest).padStart(2, '0')}`
}

function formatPosition(seconds: number) {
  return formatDuration(Math.max(0, Math.round(seconds))) || '0:00'
}

/** 续播提示文案完全由接口返回的学习记录生成。 */
const resumeHint = computed(() => {
  const item = resumeProgress.value
  if (!item || item.chapterId !== activeChapterId.value) return ''
  if (item.completed) return '上次已学完本章，可直接复习'
  return `已为你续播到上次看到的 ${formatPosition(item.lastPosition)}`
})

/** 记录「已看过本章」：不带 position，后端会保留已有播放位置。 */
async function recordChapterView(chapterId: number) {
  if (!auth.isLoggedIn) return
  try {
    const saved = await markProgress(courseId.value, { chapterId })
    progressMap.value = new Map(progressMap.value).set(chapterId, saved)
  } catch {
    // 观看记录失败不影响课程内容，下次进入或切换章节时会重试。
  }
}

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    detail.value = await fetchCourse(courseId.value)
    const map = new Map<number, CourseProgress>()
    detail.value.chapterProgress.forEach((item) => map.set(item.chapterId, item))
    progressMap.value = map
    const resume = resolveResumeProgress()
    resumeProgress.value = resume
    activeChapterId.value = resume?.chapterId ?? chapters.value[0]?.id ?? null
    currentPosition.value = activeChapterId.value ? map.get(activeChapterId.value)?.lastPosition ?? 0 : 0
    lastSavedPosition.value = currentPosition.value
    liked.value = false
    if (activeChapterId.value) void recordChapterView(activeChapterId.value)
    if (auth.isLoggedIn) {
      try {
        const status = await fetchInteractionStatus('COURSE', [courseId.value])
        liked.value = status[courseId.value]?.liked ?? false
      } catch {
        // 互动状态失败不阻断课程内容加载。
      }
    }
  } catch (error) {
    errorMsg.value = errorText(error, '课程加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

function requireLogin() {
  if (auth.isLoggedIn) return true
  router.push({ name: 'login', query: { redirect: route.fullPath } })
  return false
}

async function persistPosition(chapterId: number, position: number) {
  if (!auth.isLoggedIn || !Number.isFinite(position)) return
  try {
    const saved = await markProgress(courseId.value, { chapterId, position: Math.max(0, Math.floor(position)) })
    const next = new Map(progressMap.value)
    next.set(chapterId, saved)
    progressMap.value = next
  } catch {
    // 播放下一次位置变化时会继续保存，避免频繁打断学习。
  }
}

function handleTimeUpdate(position: number) {
  currentPosition.value = position
  if (activeChapterId.value && Math.abs(position - lastSavedPosition.value) >= 5) {
    lastSavedPosition.value = position
    void persistPosition(activeChapterId.value, position)
  }
}

async function selectChapter(id: number) {
  if (id === activeChapterId.value) return
  if (activeChapterId.value && auth.isLoggedIn) {
    await persistPosition(activeChapterId.value, currentPosition.value)
  }
  activeChapterId.value = id
  resumeProgress.value = null
  currentPosition.value = progressMap.value.get(id)?.lastPosition ?? 0
  lastSavedPosition.value = currentPosition.value
  activeTab.value = 'notes'
  void recordChapterView(id)
}

async function completeChapter() {
  if (!requireLogin() || !activeChapterId.value) return
  try {
    const saved = await markComplete(courseId.value, activeChapterId.value)
    const next = new Map(progressMap.value)
    next.set(saved.chapterId, saved)
    progressMap.value = next
    toast('已标记本章学习完成', 'success')
  } catch (error) {
    toast(errorText(error, '完成状态保存失败'), 'error')
  }
}

async function handleEnded() {
  if (!auth.isLoggedIn || !activeChapterId.value) return
  await completeChapter()
}

async function handleLike() {
  if (!requireLogin()) return
  try {
    const result = await toggleLike('COURSE', courseId.value)
    liked.value = result.liked
    if (course.value) course.value.likeCount = result.count
  } catch {
    toast('操作失败，请稍后重试', 'error')
  }
}

onMounted(load)
onBeforeUnmount(() => {
  if (activeChapterId.value) void persistPosition(activeChapterId.value, currentPosition.value)
})
</script>

<template>
  <div class="course-detail-page">
    <PageHero
      eyebrow="课程 / 学习"
      :title="course?.title || '课程详情'"
      :description="course?.intro"
    >
      <div v-if="course" class="hero-meta">
        <span>{{ course.craftType }} · {{ difficultyLabel }}</span>
        <span v-if="course.chapterCount != null">{{ course.chapterCount }} 章</span>
        <span>{{ course.viewCount }} 次学习</span>
        <button class="hero-like" type="button" @click="handleLike">{{ liked ? '♥' : '♡' }} {{ course.likeCount }}</button>
      </div>
    </PageHero>

    <div class="cy-container content">
      <div v-if="course && detail" class="learning-layout">
        <main>
          <section class="cy-card player-card">
            <div class="chapter-heading">
              <div>
                <span class="chapter-label">当前章节</span>
                <h2>{{ activeChapter?.title ?? '暂无章节' }}</h2>
              </div>
              <button v-if="activeChapter" class="cy-btn complete-btn" type="button" :disabled="activeCompleted" @click="completeChapter">
                {{ activeCompleted ? '✓ 本章已完成' : '标记本章完成' }}
              </button>
            </div>
            <p v-if="resumeHint" class="resume-hint">{{ resumeHint }}</p>
            <VideoPlayer
              v-if="activeChapter"
              :key="activeChapter.id"
              :chapter-id="activeChapter.id"
              :src="activeChapter.videoUrl"
              :initial-position="currentPosition"
              @timeupdate="handleTimeUpdate"
              @pause="(position) => activeChapterId && persistPosition(activeChapterId, position)"
              @ended="handleEnded"
            />
            <div v-else class="empty">课程章节尚未发布。</div>
            <p v-if="activeChapter?.videoUrl?.startsWith('/api/media/videos/')" class="video-source">
              演示视频素材：中国新闻网 / Wikimedia Commons（CC BY 3.0），仅用于非遗教学演示。
            </p>
            <article v-if="activeChapter?.content" class="chapter-content">
              <h3>课程正文</h3>
              <p>{{ activeChapter.content }}</p>
            </article>
          </section>

          <section v-if="activeChapter && auth.isLoggedIn" class="cy-card resource-card">
            <div class="tabs">
              <button type="button" :class="{ active: activeTab === 'notes' }" @click="activeTab = 'notes'">学习笔记</button>
              <button type="button" :class="{ active: activeTab === 'practice' }" @click="activeTab = 'practice'">章节练习</button>
            </div>
            <ChapterNotes
              v-if="activeTab === 'notes'"
              :course-id="courseId"
              :chapter-id="activeChapter.id"
              :position="currentPosition"
            />
            <ChapterPractice
              v-else
              :course-id="courseId"
              :chapter-id="activeChapter.id"
              :course-title="course?.title"
              :chapter-title="activeChapter.title"
            />
          </section>
          <section v-else-if="activeChapter" class="cy-card login-tip">
            登录后可自动保存播放位置、记录笔记、提交章节练习、学习打卡并申请结业证书。
            <button type="button" @click="requireLogin">立即登录</button>
          </section>

          <template v-if="auth.isLoggedIn && course">
            <CourseQuizPanel :course-id="courseId" />
            <CheckInPanel
              :course-id="courseId"
              :course-title="course.title"
              :chapters="chapters"
              :active-chapter-id="activeChapterId"
            />
            <CertificatePanel :course-id="courseId" :course-title="course.title" />
          </template>
        </main>

        <aside>
          <section class="cy-card chapter-list">
            <h2>章节目录 <small>{{ Array.from(progressMap.values()).filter((item) => item.completed).length }}/{{ chapters.length }} 已完成</small></h2>
            <button
              v-for="(chapter, index) in chapters"
              :key="chapter.id"
              type="button"
              :class="{ active: activeChapterId === chapter.id }"
              @click="selectChapter(chapter.id)"
            >
              <span class="seq">{{ String(index + 1).padStart(2, '0') }}</span>
              <span><strong>{{ chapter.title }}</strong><small v-if="chapter.duration">{{ formatDuration(chapter.duration) }}</small></span>
              <i :class="{ done: progressMap.get(chapter.id)?.completed }">{{ progressMap.get(chapter.id)?.completed ? '✓' : activeChapterId === chapter.id ? '▶' : '' }}</i>
            </button>
          </section>

          <RouterLink v-if="detail.teacher" :to="`/masters/${detail.teacher.id}`" class="cy-card teacher-card">
            <img v-if="detail.teacher.avatarUrl" :src="detail.teacher.avatarUrl" :alt="detail.teacher.nickname" />
            <div v-else class="avatar-fallback">{{ detail.teacher.nickname?.slice(0, 1) }}</div>
            <div>
              <span>课程讲师 · 查看主页</span>
              <h3>{{ detail.teacher.nickname }}</h3>
              <p>{{ detail.teacher.bio || '非遗课程讲师' }}</p>
            </div>
          </RouterLink>
        </aside>
      </div>
      <div v-else-if="loading" class="empty" aria-busy="true">加载中…</div>
      <p v-else class="notice" role="alert">{{ errorMsg }}</p>
    </div>
  </div>
</template>

<style scoped>
.content {
  padding-block: clamp(64px, 7vw, 88px) clamp(64px, 8vw, 96px);
}

.hero-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  margin-top: 22px;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.hero-like {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--gold);
  font-size: 13px;
  letter-spacing: 0.06em;
  cursor: pointer;
  transition: color var(--dur) ease;
}

.hero-like:hover {
  color: var(--cream);
}

.learning-layout {
  display: grid;
  grid-template-columns: minmax(0, 2.1fr) minmax(280px, 0.9fr);
  gap: clamp(32px, 4vw, 56px);
  align-items: start;
}

main {
  display: grid;
  gap: clamp(36px, 4vw, 56px);
  min-width: 0;
}

aside {
  position: sticky;
  top: calc(var(--header-h) + 28px);
  display: grid;
  gap: clamp(24px, 3vw, 36px);
  min-width: 0;
}

.cy-card.player-card,
.cy-card.resource-card,
.cy-card.chapter-list,
.cy-card.teacher-card {
  padding: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
}

.chapter-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: 18px;
  margin-bottom: clamp(20px, 3vw, 28px);
  border-bottom: 1px solid var(--hair);
}

.chapter-label {
  display: block;
  margin-bottom: 10px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.24em;
}

.chapter-heading h2 {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: clamp(22px, 2.4vw, 28px);
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 0.01em;
}

.complete-btn {
  flex-shrink: 0;
  height: 40px;
  padding: 0 18px;
  border: 1px solid rgba(38, 34, 28, 0.26);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.complete-btn:hover:not(:disabled) {
  border-color: var(--ink);
  background: rgba(38, 34, 28, 0.04);
  color: var(--ink);
}

.chapter-content {
  margin-top: clamp(28px, 4vw, 40px);
  padding: 24px 0 0;
  border-top: 1px solid var(--hair);
}

.video-source {
  margin: 10px 0 0;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.04em;
}

.resume-hint {
  margin: 0 0 10px;
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.06em;
}

.chapter-content h3 {
  margin: 0 0 12px;
  color: var(--gold-deep);
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0.24em;
}

.chapter-content p {
  margin: 0;
  color: var(--ink-2);
  font-size: 15px;
  line-height: 1.95;
  white-space: pre-wrap;
}

.tabs {
  display: flex;
  gap: 28px;
  margin: 0 0 clamp(20px, 3vw, 28px);
  border-bottom: 1px solid var(--hair);
}

.tabs button {
  padding: 0 0 12px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
  letter-spacing: 0.06em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.tabs button.active {
  border-bottom-color: var(--gold);
  color: var(--ink);
}

.cy-card.login-tip {
  padding: 22px 0;
  border: 0;
  border-block: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 13px;
}

.login-tip button {
  margin-left: 12px;
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--cinnabar);
  font-size: 13px;
  cursor: pointer;
}

.chapter-list h2 {
  margin: 0;
  padding-bottom: 14px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.chapter-list h2 small {
  float: right;
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 0.06em;
}

.chapter-list > button {
  display: grid;
  grid-template-columns: 28px minmax(0, 1fr) 18px;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 14px 0;
  border: 0;
  border-top: 1px solid var(--hair);
  background: transparent;
  color: var(--ink-2);
  text-align: left;
  cursor: pointer;
  transition: color var(--dur) ease;
}

.chapter-list > button:hover {
  color: var(--cinnabar);
}

.chapter-list > button.active {
  background: transparent;
  color: var(--cinnabar);
}

.chapter-list > button.active .seq {
  color: var(--cinnabar);
}

.chapter-list strong {
  display: block;
  font-size: 13.5px;
  font-weight: 500;
  line-height: 1.5;
}

.chapter-list small {
  display: block;
  margin-top: 4px;
  color: var(--ink-3);
  font-size: 11px;
}

.seq {
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 13px;
}

.chapter-list i {
  color: var(--ink-3);
  font-style: normal;
}

.chapter-list i.done {
  color: #568064;
}

.cy-card.teacher-card {
  display: flex;
  gap: 14px;
  padding: 22px 0 0;
  border-top: 1px solid var(--hair);
}

.teacher-card img,
.avatar-fallback {
  width: 52px;
  height: 52px;
  flex-shrink: 0;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-fallback {
  display: grid;
  place-items: center;
  background: var(--bg-deep);
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 22px;
}

.teacher-card span {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.teacher-card h3 {
  margin: 5px 0 6px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.teacher-card p {
  margin: 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.empty {
  padding: 72px 0;
  color: var(--ink-3);
  font-size: 13px;
  letter-spacing: 0.04em;
  text-align: center;
}

.notice {
  padding: 20px 0 20px 16px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 13px;
}

@media (max-width: 900px) {
  .learning-layout {
    grid-template-columns: minmax(0, 1fr);
  }

  aside {
    position: static;
    grid-row: 1;
  }

  .chapter-list {
    max-height: 340px;
    overflow-y: auto;
  }
}

@media (max-width: 640px) {
  .content {
    padding-block: 40px 64px;
  }

  .chapter-heading {
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
  }

  .hero-meta {
    gap: 14px;
  }
}
</style>
