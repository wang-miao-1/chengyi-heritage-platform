<script setup lang="ts">
import axios from 'axios'
import { computed, ref, watch } from 'vue'
import { confirmDialog } from '@/composables/useConfirm'
import {
  deleteManagedCourseQuiz,
  fetchManagedCourseQuiz,
  fetchManagedCourseQuizStats,
  upsertManagedCourseQuiz,
  type CourseQuizStats,
  type CourseQuizStatus,
  type ManagedCourseQuiz,
  type QuizQuestionType,
} from '@/api/quiz'

interface ApiErrorBody {
  message?: string
}

interface OptionDraft {
  key: number
  text: string
  correct: boolean
}

interface QuestionDraft {
  key: number
  id: number | null
  questionType: QuizQuestionType
  stem: string
  explanation: string
  options: OptionDraft[]
}

const props = defineProps<{ courseId: number }>()

const courseIdInput = ref(String(props.courseId))
const currentCourseId = ref(props.courseId)
const quiz = ref<ManagedCourseQuiz | null>(null)
const stats = ref<CourseQuizStats | null>(null)
const title = ref('')
const passScore = ref(60)
const status = ref<CourseQuizStatus>('DRAFT')
const questions = ref<QuestionDraft[]>([])
const loading = ref(true)
const statsLoading = ref(false)
const saving = ref(false)
const deleting = ref(false)
const loadError = ref('')
const statsError = ref('')
const actionError = ref('')
const successMsg = ref('')
let draftKey = 0
let loadVersion = 0
let statsVersion = 0

const busy = computed(() => loading.value || saving.value || deleting.value)
const questionTypeNames: Record<QuizQuestionType, string> = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  TRUE_FALSE: '判断题',
}

function errorText(error: unknown, fallback: string) {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const message = error.response?.data?.message
    if (message) return message
    if (error.response?.status === 403) return '没有权限管理此课程测验'
    if (error.response?.status === 401) return '登录状态已失效，请重新登录'
  }
  return fallback
}

function createOption(text = '', correct = false): OptionDraft {
  draftKey += 1
  return { key: draftKey, text, correct }
}

function createQuestion(): QuestionDraft {
  draftKey += 1
  return {
    key: draftKey,
    id: null,
    questionType: 'SINGLE',
    stem: '',
    explanation: '',
    options: [createOption(), createOption()],
  }
}

function hydrateForm(value: ManagedCourseQuiz | null) {
  title.value = value?.title ?? ''
  passScore.value = value?.passScore ?? 60
  status.value = value?.status ?? 'DRAFT'
  questions.value = value?.questions.map((question) => {
    draftKey += 1
    return {
      key: draftKey,
      id: question.id,
      questionType: question.questionType,
      stem: question.stem,
      explanation: question.explanation ?? '',
      options: question.options.map((option) => createOption(
        option,
        question.correctOptions.includes(option),
      )),
    }
  }) ?? [createQuestion()]
}

async function loadStats(courseId = currentCourseId.value) {
  if (!quiz.value) return
  const version = ++statsVersion
  const quizId = quiz.value.id
  statsLoading.value = true
  statsError.value = ''
  try {
    const result = await fetchManagedCourseQuizStats(courseId)
    if (version !== statsVersion || quiz.value?.id !== quizId) return
    stats.value = result
  } catch (error) {
    if (version !== statsVersion) return
    statsError.value = errorText(error, '测验统计加载失败，请稍后重试')
  } finally {
    if (version === statsVersion) statsLoading.value = false
  }
}

async function load(courseId: number) {
  const version = ++loadVersion
  statsVersion += 1
  currentCourseId.value = courseId
  loading.value = true
  loadError.value = ''
  statsError.value = ''
  actionError.value = ''
  successMsg.value = ''
  quiz.value = null
  stats.value = null
  try {
    const result = await fetchManagedCourseQuiz(courseId)
    if (version !== loadVersion) return
    quiz.value = result
    hydrateForm(result)
    if (result) await loadStats(courseId)
  } catch (error) {
    if (version !== loadVersion) return
    loadError.value = errorText(error, '课程测验加载失败，请稍后重试')
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function loadFromInput() {
  if (busy.value) return
  const normalized = courseIdInput.value.trim()
  if (!/^[1-9]\d*$/.test(normalized) || !Number.isSafeInteger(Number(normalized))) {
    actionError.value = '请输入有效的课程 ID（正整数）'
    return
  }
  void load(Number(normalized))
}

function addQuestion() {
  actionError.value = ''
  successMsg.value = ''
  if (questions.value.length >= 50) {
    actionError.value = '测验最多配置 50 题'
    return
  }
  questions.value.push(createQuestion())
}

function removeQuestion(index: number) {
  actionError.value = ''
  successMsg.value = ''
  if (questions.value.length <= 1) {
    actionError.value = '测验至少需要保留 1 题'
    return
  }
  questions.value.splice(index, 1)
}

function addOption(question: QuestionDraft) {
  actionError.value = ''
  successMsg.value = ''
  if (question.questionType === 'TRUE_FALSE') return
  if (question.options.length >= 8) {
    actionError.value = '每题最多配置 8 个选项'
    return
  }
  question.options.push(createOption())
}

function removeOption(question: QuestionDraft, optionIndex: number) {
  actionError.value = ''
  successMsg.value = ''
  if (question.questionType === 'TRUE_FALSE') return
  if (question.options.length <= 2) {
    actionError.value = '每题至少需要 2 个选项'
    return
  }
  question.options.splice(optionIndex, 1)
}

function handleQuestionTypeChange(question: QuestionDraft) {
  if (question.questionType === 'TRUE_FALSE') {
    question.options = [createOption('正确'), createOption('错误')]
    return
  }
  if (question.questionType === 'SINGLE') {
    let foundCorrect = false
    question.options.forEach((option) => {
      if (!option.correct) return
      if (foundCorrect) option.correct = false
      foundCorrect = true
    })
  }
}

function setSingleCorrect(question: QuestionDraft, selected: OptionDraft) {
  question.options.forEach((option) => {
    option.correct = option.key === selected.key
  })
}

function validateForm() {
  if (!title.value.trim()) return '请填写测验标题'
  if (title.value.trim().length > 100) return '测验标题不能超过100字'
  if (!Number.isInteger(passScore.value) || passScore.value < 0 || passScore.value > 100) {
    return '及格分数应为 0 至 100 的整数'
  }
  if (!questions.value.length || questions.value.length > 50) return '测验题目数量应为1至50题'

  for (const [index, question] of questions.value.entries()) {
    const position = `第 ${index + 1} 题`
    if (!question.stem.trim()) return `请填写${position}题干`
    if (question.stem.trim().length > 1000) return `${position}题干不能超过1000字`
    if (question.options.length < 2 || question.options.length > 8) return `${position}应配置2至8个选项`
    if (question.questionType === 'TRUE_FALSE' && question.options.length !== 2) {
      return `${position}判断题必须且只能有两个选项`
    }
    const optionTexts = question.options.map((option) => option.text.trim())
    if (optionTexts.some((option) => !option)) return `${position}存在空选项`
    if (optionTexts.some((option) => option.length > 200)) return `${position}选项内容不能超过200字`
    if (new Set(optionTexts).size !== optionTexts.length) return `${position}的选项不能重复`
    const correctCount = question.options.filter((option) => option.correct).length
    if (!correctCount) return `请设置${position}的正确答案`
    if (question.questionType !== 'MULTIPLE' && correctCount !== 1) {
      return `${position}单选题或判断题只能有一个正确答案`
    }
    if (question.explanation.trim().length > 2000) return `${position}解析不能超过2000字`
  }
  return ''
}

async function save() {
  if (busy.value) return
  const validationError = validateForm()
  if (validationError) {
    actionError.value = validationError
    successMsg.value = ''
    return
  }

  const courseId = currentCourseId.value
  saving.value = true
  actionError.value = ''
  successMsg.value = ''
  try {
    const result = await upsertManagedCourseQuiz(courseId, {
      title: title.value.trim(),
      passScore: passScore.value,
      status: status.value,
      questions: questions.value.map((question) => ({
        id: question.id,
        questionType: question.questionType,
        stem: question.stem.trim(),
        options: question.options.map((option) => option.text.trim()),
        correctOptions: question.options
          .filter((option) => option.correct)
          .map((option) => option.text.trim()),
        explanation: question.explanation.trim() || null,
      })),
    })
    if (currentCourseId.value !== courseId) return
    quiz.value = result
    hydrateForm(result)
    successMsg.value = result.status === 'PUBLISHED' ? '课程测验已保存并发布。' : '课程测验草稿已保存。'
    await loadStats(courseId)
  } catch (error) {
    actionError.value = errorText(error, '课程测验保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function removeQuiz() {
  const currentQuiz = quiz.value
  if (!currentQuiz || busy.value) return
  const confirmed = await confirmDialog({
    title: '删除课程测验',
    message: `确定删除《${currentQuiz.title}》吗？删除后需要重新创建；已有作答或关联错题时，服务端会拒绝删除。`,
    confirmText: '确认删除',
    danger: true,
  })
  if (!confirmed) return

  const courseId = currentCourseId.value
  deleting.value = true
  actionError.value = ''
  successMsg.value = ''
  try {
    await deleteManagedCourseQuiz(courseId)
    if (currentCourseId.value !== courseId) return
    quiz.value = null
    stats.value = null
    statsError.value = ''
    hydrateForm(null)
    successMsg.value = '课程测验已删除，可重新创建。'
  } catch (error) {
    actionError.value = errorText(error, '课程测验删除失败，请稍后重试')
  } finally {
    deleting.value = false
  }
}

function formatDecimal(value: number) {
  return String(Number(value.toFixed(2)))
}

watch(() => props.courseId, (courseId) => {
  courseIdInput.value = String(courseId)
  void load(courseId)
}, { immediate: true })
</script>

<template>
  <section class="master-quiz-panel" aria-labelledby="master-quiz-title">
    <header class="panel-head">
      <div>
        <p class="eyebrow">课程 / QUIZ MANAGEMENT</p>
        <h2 id="master-quiz-title">课程测验管理</h2>
      </div>
      <span v-if="quiz" class="status" :class="quiz.status === 'PUBLISHED' ? 'published' : 'draft'">
        {{ quiz.status === 'PUBLISHED' ? '已发布' : '草稿' }}
      </span>
    </header>
    <p class="intro">配置课程测验与正确答案。已有作答后，题目结构和答案是否可修改以服务端校验为准。</p>

    <form class="course-picker" @submit.prevent="loadFromInput">
      <label>
        <span>课程 ID</span>
        <input v-model="courseIdInput" inputmode="numeric" pattern="[1-9][0-9]*" :disabled="busy" aria-describedby="course-id-tip" />
      </label>
      <button type="submit" :disabled="busy">{{ loading ? '正在加载…' : '加载课程测验' }}</button>
      <p id="course-id-tip">当前编辑：课程 #{{ currentCourseId }}。课程归属与管理权限由服务端核验。</p>
    </form>

    <div v-if="loading" class="state" aria-busy="true">正在加载课程测验与统计数据…</div>
    <div v-else-if="loadError" class="load-error" role="alert">
      <span>{{ loadError }}</span>
      <button type="button" @click="load(currentCourseId)">重新加载</button>
    </div>

    <template v-else>
      <p v-if="!quiz" class="empty-notice">当前课程尚未配置测验。填写以下内容并保存即可创建，初始状态建议保留为草稿。</p>
      <p v-if="actionError" class="message error" role="alert">{{ actionError }}</p>
      <p v-if="successMsg" class="message success" role="status">{{ successMsg }}</p>

      <form class="quiz-editor" @submit.prevent="save">
        <fieldset :disabled="saving || deleting">
          <div class="meta-grid">
            <label class="title-field">
              <span>测验标题</span>
              <input v-model="title" maxlength="100" required placeholder="例如：剪纸基础课程测验" />
            </label>
            <label>
              <span>通过分（0-100）</span>
              <input v-model.number="passScore" type="number" min="0" max="100" step="1" required />
            </label>
            <label>
              <span>发布状态</span>
              <select v-model="status">
                <option value="DRAFT">DRAFT · 草稿</option>
                <option value="PUBLISHED">PUBLISHED · 发布</option>
              </select>
            </label>
          </div>

          <div class="question-list">
            <article v-for="(question, questionIndex) in questions" :key="question.key" class="question-editor">
              <header class="question-head">
                <div>
                  <span>第 {{ questionIndex + 1 }} 题</span>
                  <small v-if="question.id">题目 ID：{{ question.id }}</small>
                  <small v-else>新题目</small>
                </div>
                <button type="button" class="text-button danger-text" @click="removeQuestion(questionIndex)">删除题目</button>
              </header>

              <div class="question-main-grid">
                <label>
                  <span>题型</span>
                  <select v-model="question.questionType" @change="handleQuestionTypeChange(question)">
                    <option value="SINGLE">单选题</option>
                    <option value="MULTIPLE">多选题</option>
                    <option value="TRUE_FALSE">判断题</option>
                  </select>
                </label>
                <label class="stem-field">
                  <span>题干</span>
                  <textarea v-model="question.stem" rows="3" maxlength="1000" required placeholder="请输入题目内容" />
                </label>
              </div>

              <div class="options-editor">
                <div class="options-title">
                  <span>选项与正确答案</span>
                  <small>{{ question.questionType === 'MULTIPLE' ? '勾选一个或多个正确选项' : '选择一个正确选项' }}</small>
                </div>
                <div v-for="(option, optionIndex) in question.options" :key="option.key" class="option-row">
                  <label class="correct-picker" :title="`将选项 ${optionIndex + 1} 设为正确答案`">
                    <input
                      v-if="question.questionType === 'MULTIPLE'"
                      v-model="option.correct"
                      type="checkbox"
                      :name="`correct-${question.key}`"
                    />
                    <input
                      v-else
                      type="radio"
                      :name="`correct-${question.key}`"
                      :checked="option.correct"
                      @change="setSingleCorrect(question, option)"
                    />
                    <span>正确</span>
                  </label>
                  <span class="option-index">{{ String.fromCharCode(65 + optionIndex) }}</span>
                  <input v-model="option.text" class="option-text" maxlength="200" required :aria-label="`第 ${questionIndex + 1} 题选项 ${optionIndex + 1}`" placeholder="选项内容" />
                  <button
                    type="button"
                    class="remove-option"
                    :disabled="question.questionType === 'TRUE_FALSE' || question.options.length <= 2"
                    :aria-label="`删除选项 ${optionIndex + 1}`"
                    @click="removeOption(question, optionIndex)"
                  >×</button>
                </div>
                <button
                  v-if="question.questionType !== 'TRUE_FALSE'"
                  type="button"
                  class="text-button add-option"
                  :disabled="question.options.length >= 8"
                  @click="addOption(question)"
                >＋ 添加选项（{{ question.options.length }} / 8）</button>
                <p v-else class="fixed-option-tip">判断题固定为两个选项，可修改选项文字。</p>
              </div>

              <label class="explanation-field">
                <span>题目解析（选填）</span>
                <textarea v-model="question.explanation" rows="2" maxlength="2000" placeholder="提交作答后向学员展示的解析" />
              </label>
            </article>
          </div>

          <div class="editor-actions">
            <button type="button" class="secondary-button" :disabled="questions.length >= 50" @click="addQuestion">
              ＋ 添加题目（{{ questions.length }} / 50）
            </button>
            <div>
              <button v-if="quiz" type="button" class="delete-button" :disabled="deleting" @click="removeQuiz">
                {{ deleting ? '正在删除…' : '删除测验' }}
              </button>
              <button type="submit" class="save-button" :disabled="saving || deleting">
                {{ saving ? '正在保存…' : quiz ? '保存全部修改' : '创建课程测验' }}
              </button>
            </div>
          </div>
        </fieldset>
      </form>

      <section v-if="quiz" class="stats-section" aria-labelledby="quiz-stats-title">
        <div class="stats-head">
          <div>
            <p class="eyebrow">真实作答 / STATISTICS</p>
            <h3 id="quiz-stats-title">作答统计</h3>
          </div>
          <button type="button" :disabled="statsLoading || saving || deleting" @click="loadStats()">
            {{ statsLoading ? '更新中…' : '刷新统计' }}
          </button>
        </div>

        <div v-if="statsLoading && !stats" class="state" aria-busy="true">统计数据加载中…</div>
        <div v-else-if="statsError && !stats" class="stats-error" role="alert">
          <span>{{ statsError }}</span><button type="button" @click="loadStats()">重试</button>
        </div>
        <template v-else-if="stats">
          <p v-if="statsError" class="message error" role="alert">{{ statsError }}，当前展示上一次成功加载的数据。</p>
          <dl class="stats-grid">
            <div><dt>作答人数</dt><dd>{{ stats.learnerCount }}<small>人</small></dd></div>
            <div><dt>作答次数</dt><dd>{{ stats.attemptCount }}<small>次</small></dd></div>
            <div><dt>平均分</dt><dd>{{ formatDecimal(stats.averageScore) }}<small>分</small></dd></div>
            <div><dt>通过率</dt><dd>{{ formatDecimal(stats.passRate) }}<small>%</small></dd></div>
          </dl>

          <div v-if="stats.questions.length" class="stats-table-wrap">
            <table>
              <caption>逐题正确率（按每次作答中的该题结果统计）</caption>
              <thead><tr><th scope="col">题目</th><th scope="col">作答次数</th><th scope="col">答对次数</th><th scope="col">正确率</th></tr></thead>
              <tbody>
                <tr v-for="question in stats.questions" :key="question.questionId">
                  <th scope="row"><span>第 {{ question.seq }} 题</span>{{ question.stem }}</th>
                  <td>{{ question.answerCount }}</td>
                  <td>{{ question.correctCount }}</td>
                  <td><strong>{{ formatDecimal(question.accuracyRate) }}%</strong></td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else class="state">暂无可统计的题目。</div>
        </template>
      </section>
    </template>
  </section>
</template>

<style scoped src="../../styles/master-quiz-panel.css"></style>
