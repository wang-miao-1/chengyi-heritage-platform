<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import CoursePublisher from '@/components/master/CoursePublisher.vue'
import ArchiveManager from '@/components/master/ArchiveManager.vue'
import WorkUploader from '@/components/master/WorkUploader.vue'
import PracticeReviewPanel from '@/components/master/PracticeReviewPanel.vue'
import MasterWorkReviewPanel from '@/components/master/MasterWorkReviewPanel.vue'
import MasterCourseQuizPanel from '@/components/master/MasterCourseQuizPanel.vue'
import SlotManager from '@/components/master/SlotManager.vue'
import PageHero from '@/components/PageHero.vue'
import { fetchWorkbenchCourses, type MasterCourse } from '@/api/master'

const auth = useAuthStore()
const allowed = computed(() => auth.user?.role === 'MASTER' || auth.user?.role === 'ADMIN')
const isMaster = computed(() => auth.user?.role === 'MASTER')
const tab = ref<'archives' | 'courses' | 'works' | 'workReviews' | 'quizzes' | 'practices' | 'slots'>('archives')
const tabs = computed(() => [
  { key: 'archives' as const, label: '档案管理' },
  { key: 'courses' as const, label: '课程发布' },
  { key: 'quizzes' as const, label: '课程测验' },
  { key: 'works' as const, label: '作品上传' },
  ...(isMaster.value ? [
    { key: 'workReviews' as const, label: '作品复核' },
    { key: 'practices' as const, label: '学员练习点评' },
  ] : []),
  { key: 'slots' as const, label: '可约时段' },
])

const quizCourses = ref<MasterCourse[]>([])
const quizCourseId = ref<number>()
const quizLoading = ref(false)
const quizError = ref('')

async function loadQuizCourses() {
  if (quizCourses.value.length) return
  quizLoading.value = true
  quizError.value = ''
  try {
    quizCourses.value = await fetchWorkbenchCourses()
    quizCourseId.value ??= quizCourses.value[0]?.id
  } catch {
    quizError.value = '课程列表加载失败，请稍后重试。'
  } finally {
    quizLoading.value = false
  }
}

function selectTab(next: typeof tab.value) {
  tab.value = next
  if (next === 'quizzes') void loadQuizCourses()
}
</script>

<template>
  <div class="workbench-page">
    <PageHero
      eyebrow="工作台 / WORKBENCH"
      title="传承人工作台"
      description="建设课程与代表作品，指导学员练习，并管理线下或线上交流时段。"
    >
      <div v-if="allowed" class="hero-actions">
        <RouterLink to="/bookings" class="hero-link">预约日程</RouterLink>
      </div>
    </PageHero>

    <div class="cy-container page-body">
      <section v-if="!allowed" class="denied" aria-label="权限提示">
        <h2>仅传承人或管理员可进入工作台</h2>
        <RouterLink to="/apply-master" class="btn-ink">申请成为传承人</RouterLink>
      </section>

      <template v-else>
        <nav class="tabs" aria-label="工作台功能">
          <button
            v-for="item in tabs"
            :key="item.key"
            type="button"
            :class="{ on: tab === item.key }"
            @click="selectTab(item.key)"
          >{{ item.label }}</button>
        </nav>

        <section class="workbench-body" aria-label="工作台内容">
          <ArchiveManager v-if="tab === 'archives'" />
          <CoursePublisher v-else-if="tab === 'courses'" />
          <div v-else-if="tab === 'quizzes'" aria-label="课程测验管理">
            <div class="quiz-course-bar">
              <label>
                选择课程
                <select v-model="quizCourseId" :disabled="quizLoading || !quizCourses.length">
                  <option v-for="course in quizCourses" :key="course.id" :value="course.id">
                    {{ course.title }}（{{ course.status === 'PUBLISHED' ? '已发布' : '草稿' }}）
                  </option>
                </select>
              </label>
              <button type="button" class="cy-btn" :disabled="quizLoading" @click="loadQuizCourses">
                {{ quizLoading ? '加载中…' : '刷新课程' }}
              </button>
            </div>
            <p v-if="quizError" class="quiz-error" role="alert">{{ quizError }}</p>
            <p v-if="!quizLoading && quizCourses.length === 0 && !quizError" class="quiz-empty">
              尚未创建课程，请先到“课程发布”创建课程后再配置测验。
            </p>
            <MasterCourseQuizPanel v-if="quizCourseId" :course-id="quizCourseId" />
          </div>
          <WorkUploader v-else-if="tab === 'works'" />
          <MasterWorkReviewPanel v-else-if="tab === 'workReviews'" />
          <PracticeReviewPanel v-else-if="tab === 'practices'" />
          <SlotManager v-else />
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.quiz-course-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
  margin-bottom: 16px;
}
.quiz-course-bar label {
  display: grid;
  gap: 6px;
  font-size: 13px;
  color: var(--cy-ink-soft, #6b6257);
}
.quiz-course-bar select {
  min-width: 260px;
  padding: 8px 10px;
  border: 1px solid rgba(0, 0, 0, 0.16);
  border-radius: 8px;
  background: #fff;
}
.quiz-error {
  color: #b03a2e;
  margin-bottom: 12px;
}
.quiz-empty {
  color: var(--cy-ink-soft, #6b6257);
  margin-bottom: 12px;
}
@media (max-width: 640px) {
  .quiz-course-bar select {
    min-width: 0;
    width: 100%;
  }
}
</style>

<style scoped>
.workbench-page {
  background: transparent;
}

.page-body {
  padding-block: clamp(64px, 6vw, 80px) clamp(64px, 8vw, 96px);
}

.hero-actions {
  margin-top: clamp(22px, 3vw, 30px);
}

.hero-link {
  display: inline-flex;
  padding-bottom: 4px;
  border-bottom: 1px solid rgba(248, 243, 231, 0.32);
  color: var(--gold);
  font-size: 12px;
  letter-spacing: 0.14em;
  text-decoration: none;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.hero-link:hover {
  border-bottom-color: var(--gold);
  color: var(--cream);
}

/* 文字标签 + 金色下划线 */
.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 0 clamp(18px, 2.4vw, 34px);
  border-bottom: 1px solid var(--hair);
}

.tabs button {
  flex: 0 0 auto;
  margin-bottom: -1px;
  padding: 16px 0 14px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
  white-space: nowrap;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.tabs button:hover {
  color: var(--cinnabar);
}

.tabs button.on {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

.workbench-body {
  padding-top: clamp(26px, 3vw, 36px);
}

.denied {
  display: grid;
  min-height: 320px;
  place-content: center;
  justify-items: center;
  gap: 24px;
  padding: 72px 0;
  border-block: 1px solid var(--hair);
  text-align: center;
}

.denied h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(20px, 2.4vw, 24px);
  font-weight: 600;
}

.btn-ink {
  display: inline-flex;
  min-height: 44px;
  align-items: center;
  justify-content: center;
  padding: 0 32px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.16em;
  text-decoration: none;
  transition: background-color var(--dur) ease, border-color var(--dur) ease;
}

.btn-ink:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

/* 子面板统一：下划线控件、细线按钮、无填充色块 */
.workbench-body :deep(input:not([type='checkbox']):not([type='file'])),
.workbench-body :deep(select),
.workbench-body :deep(textarea) {
  display: block;
  width: 100%;
  margin-top: 6px;
  padding: 6px 2px 9px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font: inherit;
  font-size: 13px;
  letter-spacing: normal;
  line-height: 1.6;
  outline-offset: 4px;
  transition: border-color var(--dur) ease;
}

.workbench-body :deep(textarea) {
  resize: vertical;
}

.workbench-body :deep(select) {
  padding-right: 20px;
  appearance: none;
  background-image:
    linear-gradient(45deg, transparent 50%, var(--ink-3) 50%),
    linear-gradient(135deg, var(--ink-3) 50%, transparent 50%);
  background-position: calc(100% - 9px) calc(100% - 16px), calc(100% - 4px) calc(100% - 16px);
  background-size: 5px 5px, 5px 5px;
  background-repeat: no-repeat;
}

.workbench-body :deep(input::placeholder),
.workbench-body :deep(textarea::placeholder) {
  color: rgba(38, 34, 28, 0.32);
}

.workbench-body :deep(input:focus-visible),
.workbench-body :deep(select:focus-visible),
.workbench-body :deep(textarea:focus-visible) {
  border-bottom-color: var(--gold);
}

.workbench-body :deep(.cy-btn-solid) {
  height: 36px;
  min-height: 36px;
  padding: 0 20px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.workbench-body :deep(.cy-btn-solid:hover:not(:disabled)) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

.workbench-body :deep(.cy-btn) {
  height: 34px;
  min-height: 34px;
  padding: 0 16px;
  border: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink-2);
  font-size: 12px;
  letter-spacing: 0.08em;
  text-decoration: none;
}

.workbench-body :deep(.cy-btn:hover) {
  border-color: var(--gold);
  background: transparent;
  color: var(--gold-deep);
}

.workbench-body :deep(.message) {
  margin: 0;
  padding: 11px 14px;
  border: 1px solid var(--hair);
  border-left: 2px solid var(--gold);
  border-radius: 2px;
  background: transparent;
  font-size: 12px;
  line-height: 1.7;
}

.workbench-body :deep(.message.error) {
  border-left-color: var(--cinnabar);
  color: var(--cinnabar);
}

.workbench-body :deep(.message.success) {
  border-left-color: #567f63;
  color: #567f63;
}

.workbench-body :deep(.empty) {
  display: flex;
  min-height: 180px;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
  text-align: center;
}

.workbench-body :deep(.hint) {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

/* 档案管理 */
.workbench-body :deep(.archive-manager) {
  gap: 22px;
}

.workbench-body :deep(.toolbar) {
  align-items: flex-start;
  gap: 20px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--hair);
}

.workbench-body :deep(.toolbar h3) {
  margin: 0 0 6px;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.workbench-body :deep(.toolbar p) {
  max-width: 620px;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.workbench-body :deep(.list-filter) {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.workbench-body :deep(.list-filter select) {
  width: 150px;
  margin-top: 0;
}

.workbench-body :deep(.archive-list) {
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(.archive-list article) {
  align-items: center;
  gap: 24px;
  padding: 20px 0;
  border-bottom: 1px solid var(--hair);
}

.workbench-body :deep(.archive-info > div) {
  gap: 12px;
}

.workbench-body :deep(.archive-info strong) {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.workbench-body :deep(.archive-info p) {
  margin: 6px 0 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.workbench-body :deep(.archive-info .remark) {
  color: var(--cinnabar);
}

/* 状态：细线 + 文字，去掉色块 */
.workbench-body :deep(.status),
.workbench-body :deep(.status.draft),
.workbench-body :deep(.status.published),
.workbench-body :deep(.status.pending),
.workbench-body :deep(.status.rejected) {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  flex: none;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.workbench-body :deep(.status)::before {
  width: 12px;
  height: 1px;
  background: currentColor;
  content: '';
  opacity: 0.7;
}

.workbench-body :deep(.status.published) {
  color: #567f63;
}

.workbench-body :deep(.status.pending) {
  color: var(--gold-deep);
}

.workbench-body :deep(.status.rejected) {
  color: var(--cinnabar);
}

.workbench-body :deep(.row-actions) {
  gap: 8px 18px;
}

.workbench-body :deep(.row-actions .cy-btn) {
  min-height: 0;
  height: auto;
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  font-size: 11px;
  letter-spacing: 0.12em;
}

.workbench-body :deep(.row-actions .cy-btn:hover) {
  border-bottom-color: var(--gold);
  background: transparent;
  color: var(--gold-deep);
}

.workbench-body :deep(.row-actions .danger),
.workbench-body :deep(.row-actions .cy-btn.danger) {
  color: var(--cinnabar);
}

.workbench-body :deep(.row-actions .cy-btn.danger:hover) {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar-deep);
}

.workbench-body :deep(.editor) {
  gap: 22px;
  padding: 26px 0 0;
  border: 0;
  border-top: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.editor-head h3) {
  margin: 0 0 6px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
}

.workbench-body :deep(.editor-head p) {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.workbench-body :deep(.editor label),
.workbench-body :deep(.slot-layout label),
.workbench-body :deep(.panel label),
.workbench-body :deep(.title-field),
.workbench-body :deep(.review-form label) {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.workbench-body :deep(.form-grid) {
  gap: 16px 22px;
}

.workbench-body :deep(fieldset) {
  gap: 14px;
  margin: 0;
  padding: 18px 0 0;
  border: 0;
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(legend) {
  padding: 0 0 4px;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.workbench-body :deep(.repeat-card) {
  gap: 14px;
  padding: 16px 0 0;
  border-top: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.repeat-head strong) {
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
}

.workbench-body :deep(.tag-options) {
  gap: 10px 20px;
}

.workbench-body :deep(.tag-options small) {
  color: var(--cinnabar);
}

.workbench-body :deep(.save-actions) {
  position: static;
  padding: 18px 0 0;
  border-top: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.pagination) {
  justify-content: center;
  gap: 20px;
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

/* 课程发布 */
.workbench-body :deep(.course-layout) {
  gap: 32px 40px;
}

.workbench-body :deep(.panel),
.workbench-body :deep(.course-list) {
  padding: 20px 0 0;
  border: 0;
  border-top: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.panel h3),
.workbench-body :deep(.course-list h3) {
  margin: 0 0 18px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.workbench-body :deep(.two-cols) {
  gap: 16px;
}

.workbench-body :deep(.course-row) {
  padding: 18px 0;
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(.course-row strong) {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.workbench-body :deep(.course-row span) {
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 12px;
}

/* 作品上传：列表改为发丝线行 */
.workbench-body :deep(.work-layout) {
  grid-template-columns: minmax(260px, 320px) minmax(0, 1fr);
  gap: 32px 40px;
}

.workbench-body :deep(.work-layout h3),
.workbench-body :deep(.slot-layout h3) {
  margin: 0 0 16px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.workbench-body :deep(.upload-panel) {
  padding: 20px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: transparent;
}

.workbench-body :deep(.drop) {
  min-height: 180px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.06em;
  transition: border-color var(--dur) ease;
}

.workbench-body :deep(.drop:hover) {
  border-color: var(--gold);
}

.workbench-body :deep(.title-field) {
  margin-top: 16px;
}

.workbench-body :deep(.save) {
  width: 100%;
  margin-top: 16px;
}

.workbench-body :deep(.work-grid) {
  display: flex;
  flex-direction: column;
  gap: 0;
}

.workbench-body :deep(.work-grid article) {
  display: grid;
  grid-template-columns: 84px minmax(0, 1fr);
  align-items: center;
  gap: 4px 18px;
  padding: 16px 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.work-grid article:first-child) {
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(.work-grid img),
.workbench-body :deep(.work-grid .image-placeholder) {
  grid-row: span 2;
  width: 84px;
  height: 84px;
  border-radius: 2px;
  object-fit: cover;
}

.workbench-body :deep(.work-grid .image-placeholder) {
  display: grid;
  place-items: center;
  padding: 6px;
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  color: var(--ink-3);
  font-size: 11px;
  text-align: center;
}

.workbench-body :deep(.work-grid article > div) {
  padding: 0;
}

.workbench-body :deep(.work-grid article strong) {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.workbench-body :deep(.work-grid article span) {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.1em;
}

.workbench-body :deep(.work-grid article span.approved) {
  color: #567f63;
}

.workbench-body :deep(.work-grid article span.rejected) {
  color: var(--cinnabar);
}

.workbench-body :deep(.work-grid p) {
  margin: 0;
  padding: 0;
  color: var(--cinnabar);
  font-size: 12px;
  line-height: 1.6;
}

/* 学员练习点评 */
.workbench-body :deep(.practice-list) {
  gap: 0;
}

.workbench-body :deep(.practice) {
  grid-template-columns: 150px minmax(0, 1fr) minmax(0, 1.1fr);
  gap: 24px;
  padding: 24px 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
}

.workbench-body :deep(.practice:first-child) {
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(.practice > img),
.workbench-body :deep(.practice .image-fallback) {
  width: 150px;
  height: 150px;
  border-radius: 2px;
  object-fit: cover;
}

.workbench-body :deep(.practice .image-fallback) {
  display: grid;
  place-items: center;
  padding: 8px;
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  color: var(--ink-3);
  font-size: 11px;
  text-align: center;
}

.workbench-body :deep(.title-row) {
  gap: 12px;
}

.workbench-body :deep(.title-row h3) {
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.workbench-body :deep(.title-row span),
.workbench-body :deep(.title-row span.approved),
.workbench-body :deep(.title-row span.rejected) {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.1em;
}

.workbench-body :deep(.title-row span)::before {
  width: 12px;
  height: 1px;
  background: currentColor;
  content: '';
  opacity: 0.7;
}

.workbench-body :deep(.title-row span.approved) {
  color: #567f63;
}

.workbench-body :deep(.title-row span.rejected) {
  color: var(--cinnabar);
}

.workbench-body :deep(.practice-info p) {
  margin: 4px 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.workbench-body :deep(.practice-info .time),
.workbench-body :deep(.practice-info .reviewed) {
  color: var(--ink-3);
  font-size: 12px;
}

/* 可约时段 */
.workbench-body :deep(.slot-layout) {
  grid-template-columns: minmax(260px, 320px) minmax(0, 1fr);
  gap: 32px 40px;
}

.workbench-body :deep(.slot-form) {
  padding: 20px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: transparent;
}

.workbench-body :deep(.slot-layout .two-cols) {
  gap: 14px;
}

.workbench-body :deep(.slot-layout .actions) {
  gap: 14px;
}

.workbench-body :deep(.slot-row) {
  padding: 18px 0;
  border-top: 1px solid var(--hair);
}

.workbench-body :deep(.slot-row:last-child) {
  border-bottom: 1px solid var(--hair);
}

.workbench-body :deep(.slot-row strong) {
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.workbench-body :deep(.slot-row span) {
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 12px;
}

@media (max-width: 1100px) {
  .workbench-body :deep(.practice) {
    grid-template-columns: 130px minmax(0, 1fr);
  }

  .workbench-body :deep(.practice > img),
  .workbench-body :deep(.practice .image-fallback) {
    width: 130px;
    height: 130px;
  }

  .workbench-body :deep(.review-form) {
    grid-column: 1 / -1;
  }
}

@media (max-width: 900px) {
  .workbench-body :deep(.course-layout),
  .workbench-body :deep(.work-layout),
  .workbench-body :deep(.slot-layout) {
    grid-template-columns: 1fr;
  }

  .workbench-body :deep(.toolbar),
  .workbench-body :deep(.editor-head),
  .workbench-body :deep(.archive-list article) {
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }

  .workbench-body :deep(.archive-list article .row-actions) {
    width: 100%;
  }

  .workbench-body :deep(.save-actions) {
    justify-content: flex-start;
  }
}

@media (max-width: 640px) {
  .page-body {
    padding-block: 32px 64px;
  }

  .tabs button {
    padding: 14px 0 12px;
    font-size: 16px;
  }

  .workbench-body :deep(.work-grid article) {
    grid-template-columns: 72px minmax(0, 1fr);
    gap: 4px 14px;
  }

  .workbench-body :deep(.work-grid img),
  .workbench-body :deep(.work-grid .image-placeholder) {
    width: 72px;
    height: 72px;
  }

  .workbench-body :deep(.practice) {
    grid-template-columns: 1fr;
    gap: 14px;
  }

  .workbench-body :deep(.practice > img),
  .workbench-body :deep(.practice .image-fallback) {
    width: 112px;
    height: 112px;
  }

  .workbench-body :deep(.form-grid) {
    grid-template-columns: 1fr;
  }

  .workbench-body :deep(.slot-layout .two-cols),
  .workbench-body :deep(.two-cols) {
    grid-template-columns: 1fr;
  }

  .workbench-body :deep(.toolbar),
  .workbench-body :deep(.editor-head),
  .workbench-body :deep(.repeat-head),
  .workbench-body :deep(.save-actions),
  .workbench-body :deep(.upload-actions) {
    flex-wrap: wrap;
  }
}
</style>
