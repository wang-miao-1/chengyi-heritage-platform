<script setup lang="ts">
import axios from 'axios'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import {
  cancelLearningPlan,
  createLearningPlan,
  fetchLearningPlan,
  fetchLearningPlans,
  updateLearningPlan,
  type LearningPlanScope,
  type LearningPlanVO,
} from '@/api/learning-plan'
import { fetchCourses, type Course } from '@/api/course'
import PageHero from '@/components/PageHero.vue'
import { confirmDialog } from '@/composables/useConfirm'
import { fileThumb } from '@/utils/image'

interface PlanForm {
  courseId: number
  weekStart: string
  targetChapters: number | ''
  targetMinutes: number | ''
}

type PlanFormErrors = Record<keyof PlanForm, string>

const scopeOptions: { value: LearningPlanScope; label: string }[] = [
  { value: 'current', label: '本周计划' },
  { value: 'history', label: '历史计划' },
  { value: 'all', label: '全部计划' },
]

function formatLocalDate(date: Date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function mondayOf(date: Date) {
  const monday = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  const day = monday.getDay()
  monday.setDate(monday.getDate() + (day === 0 ? -6 : 1 - day))
  return formatLocalDate(monday)
}

function parseLocalDate(value: string) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  if (!match) return null
  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  const date = new Date(year, month - 1, day)
  if (date.getFullYear() !== year || date.getMonth() !== month - 1 || date.getDate() !== day) return null
  return date
}

const currentWeekStart = mondayOf(new Date())
const scope = ref<LearningPlanScope>('current')
const plans = ref<LearningPlanVO[]>([])
const loading = ref(true)
const listError = ref('')
const successMessage = ref('')
const courses = ref<Course[]>([])
const coursesLoading = ref(false)
const courseError = ref('')
const brokenCovers = ref<Set<number>>(new Set())

const formOpen = ref(false)
const formPanelRef = ref<HTMLElement | null>(null)
const editingPlan = ref<LearningPlanVO | null>(null)
const detailLoadingId = ref<number | null>(null)
const submitting = ref(false)
const cancellingId = ref<number | null>(null)
const formError = ref('')
const form = reactive<PlanForm>({
  courseId: 0,
  weekStart: currentWeekStart,
  targetChapters: 1,
  targetMinutes: 60,
})
const formErrors = reactive<PlanFormErrors>({
  courseId: '',
  weekStart: '',
  targetChapters: '',
  targetMinutes: '',
})

const selectedCourse = computed(() => courses.value.find(item => item.id === form.courseId) ?? null)
const chapterLimit = computed(() => selectedCourse.value?.chapterCount ?? undefined)
const interactionLocked = computed(() =>
  submitting.value || detailLoadingId.value !== null || cancellingId.value !== null,
)
const showEditingCourseOption = computed(() =>
  Boolean(editingPlan.value && !courses.value.some(item => item.id === editingPlan.value?.courseId)),
)

let plansRequestId = 0

function errorText(error: unknown, fallback: string) {
  if (axios.isAxiosError<{ message?: unknown }>(error)) {
    const message = error.response?.data?.message
    if (typeof message === 'string' && message) return message
  }
  return fallback
}

async function loadPlans() {
  const requestId = ++plansRequestId
  loading.value = true
  listError.value = ''
  try {
    const result = await fetchLearningPlans(scope.value)
    if (requestId === plansRequestId) plans.value = result
  } catch (error) {
    if (requestId === plansRequestId) {
      plans.value = []
      listError.value = errorText(error, '学习计划加载失败，请稍后重试')
    }
  } finally {
    if (requestId === plansRequestId) loading.value = false
  }
}

async function loadCourses() {
  if (coursesLoading.value) return
  coursesLoading.value = true
  courseError.value = ''
  try {
    const size = 50
    const first = await fetchCourses({ page: 1, size })
    const records = [...first.records]
    const pageCount = Math.ceil(first.total / size)
    for (let page = 2; page <= pageCount; page += 1) {
      const result = await fetchCourses({ page, size })
      records.push(...result.records)
    }
    courses.value = records
  } catch (error) {
    courses.value = []
    courseError.value = errorText(error, '课程列表加载失败，请稍后重试')
  } finally {
    coursesLoading.value = false
  }
}

function changeScope(next: LearningPlanScope) {
  if (scope.value === next) return
  scope.value = next
  successMessage.value = ''
  void loadPlans()
}

function clearFormErrors() {
  Object.assign(formErrors, { courseId: '', weekStart: '', targetChapters: '', targetMinutes: '' })
}

function clearFieldError(field: keyof PlanForm) {
  formErrors[field] = ''
  formError.value = ''
}

async function revealForm() {
  await nextTick()
  formPanelRef.value?.scrollIntoView({ block: 'start' })
}

function openCreate() {
  if (interactionLocked.value) return
  editingPlan.value = null
  Object.assign(form, {
    courseId: 0,
    weekStart: mondayOf(new Date()),
    targetChapters: 1,
    targetMinutes: 60,
  })
  clearFormErrors()
  formError.value = ''
  successMessage.value = ''
  formOpen.value = true
  void revealForm()
}

function closeForm() {
  if (submitting.value || detailLoadingId.value !== null) return
  formOpen.value = false
  editingPlan.value = null
  formError.value = ''
  clearFormErrors()
}

async function startEdit(plan: LearningPlanVO) {
  if (!canEdit(plan) || interactionLocked.value) return
  editingPlan.value = plan
  Object.assign(form, {
    courseId: plan.courseId,
    weekStart: plan.weekStart,
    targetChapters: plan.targetChapters,
    targetMinutes: plan.targetMinutes,
  })
  clearFormErrors()
  formError.value = ''
  successMessage.value = ''
  formOpen.value = true
  detailLoadingId.value = plan.id
  void revealForm()
  try {
    const latest = await fetchLearningPlan(plan.id)
    if (latest.status === 'CANCELLED' || latest.weekStart < mondayOf(new Date())) {
      plans.value = plans.value.map(item => item.id === latest.id ? latest : item)
      formOpen.value = false
      editingPlan.value = null
      listError.value = latest.status === 'CANCELLED'
        ? '已取消的学习计划不能修改'
        : '不能创建或修改过去周的学习计划'
      return
    }
    editingPlan.value = latest
    Object.assign(form, {
      courseId: latest.courseId,
      weekStart: latest.weekStart,
      targetChapters: latest.targetChapters,
      targetMinutes: latest.targetMinutes,
    })
  } catch (error) {
    formError.value = errorText(error, '学习计划详情加载失败，请稍后重试')
  } finally {
    detailLoadingId.value = null
  }
}

function validateForm() {
  clearFormErrors()
  let valid = true

  if (!Number.isInteger(form.courseId) || form.courseId <= 0) {
    formErrors.courseId = '请选择课程'
    valid = false
  }

  const weekStart = parseLocalDate(form.weekStart)
  if (!weekStart) {
    formErrors.weekStart = '请选择有效的周开始日期'
    valid = false
  } else if (weekStart.getDay() !== 1) {
    formErrors.weekStart = '周开始日期必须是周一'
    valid = false
  } else if (form.weekStart < mondayOf(new Date())) {
    formErrors.weekStart = '不能创建或修改过去周的学习计划'
    valid = false
  }

  if (typeof form.targetChapters !== 'number' || !Number.isInteger(form.targetChapters) || form.targetChapters < 1) {
    formErrors.targetChapters = '目标章节数须为大于 0 的整数'
    valid = false
  } else if (chapterLimit.value != null && form.targetChapters > chapterLimit.value) {
    formErrors.targetChapters = `目标章节数不能超过课程实际章节数（${chapterLimit.value}）`
    valid = false
  }

  if (typeof form.targetMinutes !== 'number' || !Number.isInteger(form.targetMinutes) || form.targetMinutes < 1) {
    formErrors.targetMinutes = '目标学习时长须为大于 0 的整数分钟'
    valid = false
  } else if (form.targetMinutes > 10080) {
    formErrors.targetMinutes = '每周目标学习时长不能超过 10080 分钟'
    valid = false
  }

  return valid
}

async function submitForm() {
  if (submitting.value || detailLoadingId.value !== null) return
  formError.value = ''
  successMessage.value = ''
  if (editingPlan.value?.status === 'CANCELLED') {
    formError.value = '已取消的学习计划不能修改'
    return
  }
  if (!validateForm()) return

  const editingId = editingPlan.value?.id
  const payload = {
    courseId: form.courseId,
    weekStart: form.weekStart,
    targetChapters: Number(form.targetChapters),
    targetMinutes: Number(form.targetMinutes),
  }

  submitting.value = true
  try {
    const saved = editingId
      ? await updateLearningPlan(editingId, payload)
      : await createLearningPlan(payload)
    formOpen.value = false
    editingPlan.value = null
    scope.value = saved.weekStart === mondayOf(new Date()) ? 'current' : 'all'
    await loadPlans()
    successMessage.value = editingId ? '学习计划已更新。' : '学习计划已创建。'
  } catch (error) {
    formError.value = errorText(error, editingId ? '学习计划更新失败，请稍后重试' : '学习计划创建失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

async function removePlan(plan: LearningPlanVO) {
  if (plan.status === 'CANCELLED' || interactionLocked.value) return
  const confirmed = await confirmDialog({
    title: '取消学习计划',
    message: `确认取消“${courseName(plan)}”在 ${plan.weekStart} 所在周的学习计划吗？取消后不可编辑，计划与学习记录会保留。`,
    confirmText: '确认取消',
  })
  if (!confirmed) return

  cancellingId.value = plan.id
  listError.value = ''
  successMessage.value = ''
  try {
    const updated = await cancelLearningPlan(plan.id)
    plans.value = plans.value.map(item => item.id === updated.id ? updated : item)
    if (editingPlan.value?.id === updated.id) {
      formOpen.value = false
      editingPlan.value = null
    }
    successMessage.value = '学习计划已取消，历史记录已保留。'
  } catch (error) {
    listError.value = errorText(error, '学习计划取消失败，请稍后重试')
  } finally {
    cancellingId.value = null
  }
}

function canEdit(plan: LearningPlanVO) {
  return plan.status !== 'CANCELLED' && plan.weekStart >= mondayOf(new Date())
}

function isFuture(plan: LearningPlanVO) {
  return plan.weekStart > mondayOf(new Date())
}

function courseName(plan: LearningPlanVO) {
  return plan.courseTitle || '课程信息不可用'
}

function statusText(plan: LearningPlanVO) {
  if (plan.status === 'CANCELLED') return '已取消'
  if (plan.completed) return '已完成'
  if (plan.overdue) return '已逾期'
  if (isFuture(plan)) return '未开始'
  return '进行中'
}

function statusClass(plan: LearningPlanVO) {
  if (plan.status === 'CANCELLED') return 'cancelled'
  if (plan.completed) return 'complete'
  if (plan.overdue) return 'overdue'
  if (isFuture(plan)) return 'future'
  return 'active'
}

function clampProgress(value: number) {
  return Math.min(100, Math.max(0, Number.isFinite(value) ? value : 0))
}

function formatProgress(value: number) {
  const progress = clampProgress(value)
  return Number.isInteger(progress) ? String(progress) : progress.toFixed(1)
}

function formatDate(value: string) {
  const [year, month, day] = value.split('-')
  return year && month && day ? `${year}.${month}.${day}` : value
}

function markBrokenCover(id: number) {
  brokenCovers.value = new Set(brokenCovers.value).add(id)
}

function emptyText() {
  if (scope.value === 'current') return '本周还没有学习计划，从一个课程和可达成的周目标开始。'
  if (scope.value === 'history') return '还没有本周之前的学习计划记录。'
  return '还没有学习计划，当前与未来周计划都会在这里展示。'
}

onMounted(() => {
  void loadPlans()
  void loadCourses()
})
</script>

<template>
  <div class="learning-plans-page">
    <PageHero
      eyebrow="周目标 / WEEKLY GOALS"
      title="学习计划与周目标"
      description="为每一周选定课程与目标，按真实章节完成记录和学习时长查看进度。"
    />

    <main class="cy-container plans-body">
      <section class="overview" aria-labelledby="plans-overview-title">
        <div>
          <p class="section-kicker">一周一计划</p>
          <h2 id="plans-overview-title">让目标清晰，让进度可见</h2>
          <p>章节目标与学习时长须同时达标，计划才会显示为已完成；打卡时长不会替代章节完成。</p>
        </div>
        <button class="create-btn" type="button" :disabled="interactionLocked" @click="openCreate">
          制定周计划
        </button>
      </section>

      <section
        v-if="formOpen"
        id="learning-plan-form"
        ref="formPanelRef"
        class="form-panel"
        aria-labelledby="plan-form-title"
      >
        <div class="form-head">
          <div>
            <p class="section-kicker">{{ editingPlan ? '调整目标' : '新的起点' }}</p>
            <h2 id="plan-form-title">{{ editingPlan ? '编辑学习计划' : '创建学习计划' }}</h2>
          </div>
          <button class="close-btn" type="button" :disabled="submitting || detailLoadingId !== null" @click="closeForm">
            关闭
          </button>
        </div>

        <p v-if="detailLoadingId !== null" class="detail-loading" aria-busy="true">正在读取最新计划…</p>
        <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>

        <form novalidate @submit.prevent="submitForm">
          <fieldset :disabled="submitting || detailLoadingId !== null">
            <div class="form-grid">
              <div class="field course-field">
                <label for="plan-course">选择课程</label>
                <select
                  id="plan-course"
                  v-model.number="form.courseId"
                  :class="{ invalid: formErrors.courseId }"
                  :disabled="coursesLoading"
                  @change="clearFieldError('courseId')"
                >
                  <option :value="0" disabled>{{ coursesLoading ? '公开课程加载中…' : '请选择已发布课程' }}</option>
                  <option v-if="showEditingCourseOption && editingPlan" :value="editingPlan.courseId">
                    {{ courseName(editingPlan) }}（当前课程）
                  </option>
                  <option v-for="course in courses" :key="course.id" :value="course.id">
                    {{ course.title }}{{ course.chapterCount != null ? `（${course.chapterCount} 章）` : '' }}
                  </option>
                </select>
                <small v-if="selectedCourse?.chapterCount != null">该课程共 {{ selectedCourse.chapterCount }} 章，目标章节数不能超过实际章节数。</small>
                <small v-else-if="!coursesLoading && !courseError && !courses.length && !editingPlan">暂无可选择的已发布课程。</small>
                <p v-if="formErrors.courseId" class="field-error">{{ formErrors.courseId }}</p>
                <p v-if="courseError" class="course-error" role="alert">
                  {{ courseError }}
                  <button type="button" :disabled="coursesLoading" @click="loadCourses">重新加载课程</button>
                </p>
              </div>

              <div class="field">
                <label for="plan-week">周开始日期（周一）</label>
                <input
                  id="plan-week"
                  v-model="form.weekStart"
                  type="date"
                  :min="currentWeekStart"
                  :class="{ invalid: formErrors.weekStart }"
                  @input="clearFieldError('weekStart')"
                />
                <small>可选择本周或未来周，不能选择过去周。</small>
                <p v-if="formErrors.weekStart" class="field-error">{{ formErrors.weekStart }}</p>
              </div>

              <div class="field">
                <label for="plan-chapters">目标章节数</label>
                <input
                  id="plan-chapters"
                  v-model.number="form.targetChapters"
                  type="number"
                  min="1"
                  step="1"
                  :max="chapterLimit"
                  inputmode="numeric"
                  :class="{ invalid: formErrors.targetChapters }"
                  @input="clearFieldError('targetChapters')"
                />
                <small>填写本周计划完成的章节数量，须为整数。</small>
                <p v-if="formErrors.targetChapters" class="field-error">{{ formErrors.targetChapters }}</p>
              </div>

              <div class="field">
                <label for="plan-minutes">目标学习时长（分钟）</label>
                <input
                  id="plan-minutes"
                  v-model.number="form.targetMinutes"
                  type="number"
                  min="1"
                  max="10080"
                  step="1"
                  inputmode="numeric"
                  :class="{ invalid: formErrors.targetMinutes }"
                  @input="clearFieldError('targetMinutes')"
                />
                <small>1–10080 分钟，须为整数。</small>
                <p v-if="formErrors.targetMinutes" class="field-error">{{ formErrors.targetMinutes }}</p>
              </div>

              <div class="form-note">
                <strong>完成规则</strong>
                <p>章节进度与分钟进度均达到 100% 后，计划才会标记为已完成。</p>
              </div>
            </div>

            <div class="form-actions">
              <button class="cancel-edit-btn" type="button" @click="closeForm">取消编辑</button>
              <button class="submit-btn" type="submit" :disabled="submitting || detailLoadingId !== null">
                {{ submitting ? '正在保存…' : editingPlan ? '保存修改' : '创建计划' }}
              </button>
            </div>
          </fieldset>
        </form>
      </section>

      <div class="list-toolbar">
        <nav class="scope-tabs" aria-label="学习计划筛选">
          <button
            v-for="option in scopeOptions"
            :key="option.value"
            type="button"
            :class="{ on: scope === option.value }"
            :aria-pressed="scope === option.value"
            @click="changeScope(option.value)"
          >
            {{ option.label }}
          </button>
        </nav>
        <p>未来周计划请在“全部计划”中查看</p>
      </div>

      <p v-if="successMessage" class="success-message" role="status">{{ successMessage }}</p>

      <section class="plans-section" aria-label="学习计划列表">
        <div v-if="loading" class="state-panel" aria-busy="true">
          <span class="loading-mark" aria-hidden="true" />
          <p>学习计划加载中…</p>
        </div>

        <div v-else-if="listError" class="state-panel error-state" role="alert">
          <p>{{ listError }}</p>
          <button type="button" @click="loadPlans">重新加载</button>
        </div>

        <div v-else-if="!plans.length" class="state-panel empty-state">
          <p>{{ emptyText() }}</p>
          <button v-if="!formOpen" type="button" :disabled="interactionLocked" @click="openCreate">制定周计划</button>
        </div>

        <div v-else class="plan-list">
          <article
            v-for="plan in plans"
            :key="plan.id"
            class="plan-item"
            :class="statusClass(plan)"
          >
            <RouterLink
              class="plan-cover"
              :to="`/courses/${plan.courseId}`"
              :aria-label="`查看课程：${courseName(plan)}`"
            >
              <img
                v-if="plan.courseCoverUrl && !brokenCovers.has(plan.id)"
                :src="fileThumb(plan.courseCoverUrl, 480)"
                :alt="`${courseName(plan)}封面`"
                loading="lazy"
                decoding="async"
                @error="markBrokenCover(plan.id)"
              />
              <span v-else>承艺课程</span>
            </RouterLink>

            <div class="plan-main">
              <header class="plan-head">
                <div class="plan-heading">
                  <p class="plan-week">
                    <time :datetime="plan.weekStart">{{ formatDate(plan.weekStart) }}</time>
                    <span>至</span>
                    <time :datetime="plan.weekEnd">{{ formatDate(plan.weekEnd) }}</time>
                    <em v-if="isFuture(plan)">未来计划</em>
                  </p>
                  <h3><RouterLink :to="`/courses/${plan.courseId}`">{{ courseName(plan) }}</RouterLink></h3>
                </div>
                <span class="plan-status" :class="statusClass(plan)">{{ statusText(plan) }}</span>
              </header>

              <div class="progress-grid">
                <div class="progress-item">
                  <div class="progress-label">
                    <span>章节目标</span>
                    <strong>{{ plan.completedChapters }} / {{ plan.targetChapters }} 章</strong>
                    <em>{{ formatProgress(plan.chapterProgress) }}%</em>
                  </div>
                  <div
                    class="progress-track"
                    role="progressbar"
                    aria-label="章节目标进度"
                    aria-valuemin="0"
                    aria-valuemax="100"
                    :aria-valuenow="clampProgress(plan.chapterProgress)"
                  >
                    <span class="chapter-fill" :style="{ width: `${clampProgress(plan.chapterProgress)}%` }" />
                  </div>
                </div>

                <div class="progress-item">
                  <div class="progress-label">
                    <span>分钟目标</span>
                    <strong>{{ plan.learningMinutes }} / {{ plan.targetMinutes }} 分钟</strong>
                    <em>{{ formatProgress(plan.minuteProgress) }}%</em>
                  </div>
                  <div
                    class="progress-track"
                    role="progressbar"
                    aria-label="分钟目标进度"
                    aria-valuemin="0"
                    aria-valuemax="100"
                    :aria-valuenow="clampProgress(plan.minuteProgress)"
                  >
                    <span class="minute-fill" :style="{ width: `${clampProgress(plan.minuteProgress)}%` }" />
                  </div>
                </div>
              </div>

              <p
                v-if="plan.reminderMessage"
                class="reminder"
                :class="{ overdue: plan.overdue, complete: plan.completed }"
              >
                {{ plan.reminderMessage }}
              </p>
              <p v-if="plan.status === 'CANCELLED'" class="cancelled-note">
                计划已取消，历史记录已保留，不可继续编辑。
              </p>

              <footer class="plan-footer">
                <RouterLink class="course-link" :to="`/courses/${plan.courseId}`">
                  进入课程 <span aria-hidden="true">→</span>
                </RouterLink>
                <div class="plan-actions">
                  <button
                    v-if="canEdit(plan)"
                    type="button"
                    :disabled="interactionLocked"
                    @click="startEdit(plan)"
                  >
                    {{ detailLoadingId === plan.id ? '读取中…' : '编辑计划' }}
                  </button>
                  <button
                    v-if="plan.status !== 'CANCELLED'"
                    class="cancel-plan-btn"
                    type="button"
                    :disabled="interactionLocked"
                    @click="removePlan(plan)"
                  >
                    {{ cancellingId === plan.id ? '取消中…' : '取消计划' }}
                  </button>
                  <span v-else class="locked-label">不可编辑</span>
                </div>
              </footer>
            </div>
          </article>
        </div>
      </section>
    </main>
  </div>
</template>
<style scoped src="../styles/learning-plans.css"></style>
