<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, reactive, ref } from 'vue'
import {
  createCourse,
  deleteChapter,
  deleteCourse,
  fetchCourse,
  fetchManagedCourses,
  publishChapter,
  publishCourse,
  updateChapter,
  updateCourse,
  type ChapterPayload,
  type Course,
  type CourseChapter,
  type CoursePayload,
} from '@/api/course'
import { fetchCraftTypes } from '@/api/category'
import { confirmDialog } from '@/composables/useConfirm'

const emit = defineEmits<{ close: []; changed: [] }>()
const courses = ref<Course[]>([])
const chapters = ref<CourseChapter[]>([])
const selectedId = ref<number | null>(null)
const editingCourseId = ref<number | null>(null)
const editingChapterId = ref<number | null>(null)
const showCourseForm = ref(false)
const showChapterForm = ref(false)
const loading = ref(false)
const message = ref('')
const courseForm = reactive<CoursePayload>({ title: '', intro: '', coverUrl: '', craftType: '', difficulty: 'BEGINNER' })
const chapterForm = reactive<ChapterPayload>({ title: '', videoUrl: '', duration: 0, content: '', seq: 0 })
// 工艺类别选项来自后台分类接口；编辑历史课程时保留其原值，避免出现空白选项
const craftTypes = ref<string[]>([])
const craftTypeOptions = computed(() => {
  const list = [...craftTypes.value]
  const current = courseForm.craftType
  if (current && !list.includes(current)) list.unshift(current)
  return list
})

function errorText(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败'
}

async function loadCourses() {
  loading.value = true
  try {
    courses.value = (await fetchManagedCourses({ page: 1, size: 50 })).records
  } catch (error) {
    message.value = errorText(error)
  } finally {
    loading.value = false
  }
}

async function selectCourse(course: Course) {
  selectedId.value = course.id
  showChapterForm.value = false
  try {
    const detail = await fetchCourse(course.id)
    chapters.value = detail.chapters
  } catch (error) {
    message.value = errorText(error)
  }
}

function newCourse() {
  editingCourseId.value = null
  Object.assign(courseForm, { title: '', intro: '', coverUrl: '', craftType: craftTypes.value[0] ?? '', difficulty: 'BEGINNER' })
  showCourseForm.value = true
}

function editCourse(course: Course) {
  editingCourseId.value = course.id
  Object.assign(courseForm, {
    title: course.title,
    intro: course.intro ?? '',
    coverUrl: course.coverUrl ?? '',
    craftType: course.craftType,
    difficulty: course.difficulty,
  })
  showCourseForm.value = true
}

async function saveCourse() {
  message.value = ''
  try {
    const saved = editingCourseId.value
      ? await updateCourse(editingCourseId.value, courseForm)
      : await createCourse(courseForm)
    showCourseForm.value = false
    await loadCourses()
    await selectCourse(saved)
    emit('changed')
  } catch (error) {
    message.value = errorText(error)
  }
}

async function removeCourse(course: Course) {
  if (!(await confirmDialog({ title: '删除课程', message: `确定删除课程“${course.title}”吗？`, confirmText: '删除' }))) return
  try {
    await deleteCourse(course.id)
    if (selectedId.value === course.id) {
      selectedId.value = null
      chapters.value = []
    }
    await loadCourses()
    emit('changed')
  } catch (error) {
    message.value = errorText(error)
  }
}

async function publish(course: Course) {
  try {
    await publishCourse(course.id)
    await loadCourses()
    emit('changed')
  } catch (error) {
    message.value = errorText(error)
  }
}

function newChapter() {
  editingChapterId.value = null
  Object.assign(chapterForm, { title: '', videoUrl: '', duration: 0, content: '', seq: chapters.value.length + 1 })
  showChapterForm.value = true
}

function editChapter(chapter: CourseChapter) {
  editingChapterId.value = chapter.id
  Object.assign(chapterForm, {
    title: chapter.title,
    videoUrl: chapter.videoUrl ?? '',
    duration: chapter.duration ?? 0,
    content: chapter.content ?? '',
    seq: chapter.seq,
  })
  showChapterForm.value = true
}

async function saveChapter() {
  if (!selectedId.value) return
  try {
    if (editingChapterId.value) {
      await updateChapter(selectedId.value, editingChapterId.value, chapterForm)
    } else {
      await publishChapter(selectedId.value, chapterForm)
    }
    showChapterForm.value = false
    const course = courses.value.find((item) => item.id === selectedId.value)
    if (course) await selectCourse(course)
    await loadCourses()
    emit('changed')
  } catch (error) {
    message.value = errorText(error)
  }
}

async function removeChapter(chapter: CourseChapter) {
  if (!selectedId.value || !(await confirmDialog({ title: '删除章节', message: `确定删除章节“${chapter.title}”及其学习记录吗？`, confirmText: '删除' }))) return
  try {
    await deleteChapter(selectedId.value, chapter.id)
    const course = courses.value.find((item) => item.id === selectedId.value)
    if (course) await selectCourse(course)
    await loadCourses()
  } catch (error) {
    message.value = errorText(error)
  }
}

async function loadCraftTypes() {
  try {
    craftTypes.value = await fetchCraftTypes()
  } catch {
    craftTypes.value = []
  }
}

onMounted(() => {
  void loadCourses()
  void loadCraftTypes()
})
</script>

<template>
  <section class="manager cy-card">
    <div class="manager-head"><div><h2>课程与章节管理</h2><p>传承人只能管理自己的课程，管理员可管理全部课程。</p></div><button type="button" @click="emit('close')">返回课程列表</button></div>
    <p v-if="message" class="message">{{ message }}</p>
    <div class="toolbar"><button class="primary" type="button" @click="newCourse">新建课程</button><span v-if="loading">加载中…</span></div>

    <form v-if="showCourseForm" class="editor" @submit.prevent="saveCourse">
      <h3>{{ editingCourseId ? '编辑课程' : '新建课程' }}</h3>
      <div class="form-grid">
        <label>课程标题<input v-model="courseForm.title" required maxlength="100" /></label>
        <label>工艺类别<select v-model="courseForm.craftType" required><option v-for="item in craftTypeOptions" :key="item" :value="item">{{ item }}</option></select></label>
        <label>难度<select v-model="courseForm.difficulty"><option value="BEGINNER">入门</option><option value="INTERMEDIATE">进阶</option><option value="ADVANCED">精通</option></select></label>
        <label>封面 URL<input v-model="courseForm.coverUrl" type="url" /></label>
        <label class="wide">课程简介<textarea v-model="courseForm.intro" rows="3" /></label>
      </div>
      <div class="form-actions"><button type="button" @click="showCourseForm = false">取消</button><button class="primary" type="submit">保存课程</button></div>
    </form>

    <div class="management-grid">
      <div class="course-table">
        <div class="table-head"><span>课程</span><span>状态</span><span>操作</span></div>
        <div v-for="course in courses" :key="course.id" class="course-row" :class="{ selected: selectedId === course.id }">
          <button class="course-name" type="button" @click="selectCourse(course)"><strong>{{ course.title }}</strong><small>{{ course.craftType }} · {{ course.chapterCount }} 章</small></button>
          <span>{{ course.status === 'PUBLISHED' ? '已发布' : '草稿' }}</span>
          <div class="row-actions"><button type="button" @click="editCourse(course)">编辑</button><button v-if="course.status === 'DRAFT'" type="button" @click="publish(course)">发布</button><button type="button" @click="removeCourse(course)">删除</button></div>
        </div>
        <p v-if="!loading && !courses.length" class="muted">还没有可管理的课程。</p>
      </div>

      <div class="chapter-manager">
        <div class="chapter-title"><h3>章节管理</h3><button v-if="selectedId" type="button" @click="newChapter">添加章节</button></div>
        <p v-if="!selectedId" class="muted">选择左侧课程后管理章节。</p>
        <template v-else>
          <form v-if="showChapterForm" class="editor" @submit.prevent="saveChapter">
            <label>章节标题<input v-model="chapterForm.title" required /></label>
            <label>视频 URL<input v-model="chapterForm.videoUrl" type="url" placeholder="https://…/video.mp4" /></label>
            <div class="form-grid"><label>时长（秒）<input v-model.number="chapterForm.duration" type="number" min="0" /></label><label>排序<input v-model.number="chapterForm.seq" type="number" min="0" /></label></div>
            <label>课程正文<textarea v-model="chapterForm.content" rows="5" /></label>
            <div class="form-actions"><button type="button" @click="showChapterForm = false">取消</button><button class="primary" type="submit">保存章节</button></div>
          </form>
          <ol class="chapters"><li v-for="chapter in chapters" :key="chapter.id"><span>{{ chapter.seq }}. {{ chapter.title }}</span><div><button type="button" @click="editChapter(chapter)">编辑</button><button type="button" @click="removeChapter(chapter)">删除</button></div></li></ol>
          <p v-if="!chapters.length" class="muted">暂无章节。</p>
        </template>
      </div>
    </div>
  </section>
</template>

<style scoped>
.manager { padding: 24px; }
.manager-head, .toolbar, .chapter-title, .form-actions { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.manager-head h2 { margin: 0 0 6px; font-family: var(--serif); }
.manager-head p { margin: 0; color: var(--dai-soft); font-size: 13px; }
.toolbar { justify-content: flex-start; margin: 20px 0; }
button { padding: 6px 10px; border: 1px solid var(--line); background: #fff; cursor: pointer; }
button.primary { border-color: var(--cinnabar); background: var(--cinnabar); color: #fff; }
.message { padding: 10px; background: #fbeaea; color: var(--cinnabar); }
.editor { padding: 18px; margin-bottom: 20px; background: #f8f5ef; }
.editor h3 { margin-top: 0; }
.form-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
.form-grid .wide { grid-column: 1 / -1; }
.editor label { display: grid; gap: 5px; margin-bottom: 10px; color: var(--dai-soft); font-size: 12px; }
input, select, textarea { box-sizing: border-box; width: 100%; padding: 8px; border: 1px solid var(--line); background: #fff; }
.form-actions { justify-content: flex-end; }
.management-grid { display: grid; grid-template-columns: 1.15fr .85fr; gap: 24px; }
.table-head, .course-row { display: grid; grid-template-columns: 1fr 60px 180px; gap: 10px; align-items: center; padding: 10px; border-bottom: 1px solid var(--line); }
.table-head { color: var(--dai-soft); font-size: 12px; }
.course-row.selected { background: rgba(166, 75, 60, .05); }
.course-name { padding: 0; border: 0; text-align: left; }
.course-name strong, .course-name small { display: block; }
.course-name small { margin-top: 4px; color: var(--dai-soft); }
.row-actions { display: flex; gap: 4px; }
.chapter-manager { padding-left: 20px; border-left: 1px solid var(--line); }
.chapters { padding: 0; list-style: none; }
.chapters li { display: flex; justify-content: space-between; gap: 8px; padding: 10px 0; border-bottom: 1px solid var(--line); }
.muted { color: var(--dai-soft); }
@media (max-width: 900px) { .management-grid { grid-template-columns: 1fr; } .chapter-manager { padding: 0; border: 0; } }
</style>
