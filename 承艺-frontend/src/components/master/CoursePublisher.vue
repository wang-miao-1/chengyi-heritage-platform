<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { createCourse, publishChapter } from '@/api/course'
import { fetchCraftTypes } from '@/api/category'
import { fetchWorkbenchCourses, type MasterCourse } from '@/api/master'

const courses = ref<MasterCourse[]>([])
const loading = ref(true)
const saving = ref(false)
const publishing = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const title = ref('')
const intro = ref('')
const coverUrl = ref('')
const craftType = ref('')
const difficulty = ref('BEGINNER')
const selectedCourseId = ref<number>()
const chapterTitle = ref('')
const videoUrl = ref('')
const duration = ref<number>()
const content = ref('')
const seq = ref(1)
const craftTypes = ref<string[]>([])
// 选项来自后台分类；编辑已有课程时保留其原类型，避免下拉框空白
const craftTypeOptions = computed(() => {
  const list = [...craftTypes.value]
  if (craftType.value && !list.includes(craftType.value)) list.unshift(craftType.value)
  return list
})

async function load() {
  loading.value = true
  try {
    courses.value = await fetchWorkbenchCourses()
    selectedCourseId.value ??= courses.value[0]?.id
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

async function saveCourse() {
  if (!title.value.trim()) {
    errorMsg.value = '请填写课程标题'
    return
  }
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const course = await createCourse({ title: title.value.trim(), intro: intro.value.trim(), coverUrl: coverUrl.value.trim() || undefined, craftType: craftType.value, difficulty: difficulty.value })
    successMsg.value = '课程草稿已创建，请添加章节后发布'
    title.value = ''
    intro.value = ''
    coverUrl.value = ''
    await load()
    selectedCourseId.value = course.id
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    saving.value = false
  }
}

async function addChapter() {
  if (!selectedCourseId.value || !chapterTitle.value.trim()) {
    errorMsg.value = '请选择课程并填写章节标题'
    return
  }
  publishing.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await publishChapter(selectedCourseId.value, { title: chapterTitle.value.trim(), videoUrl: videoUrl.value.trim() || undefined, duration: duration.value, content: content.value.trim() || undefined, seq: seq.value })
    successMsg.value = '章节已保存；课程首章发布后自动进入公开展示'
    chapterTitle.value = ''
    videoUrl.value = ''
    duration.value = undefined
    content.value = ''
    seq.value += 1
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    publishing.value = false
  }
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

async function loadCraftTypes() {
  try {
    craftTypes.value = await fetchCraftTypes()
  } catch {
    craftTypes.value = []
  }
  if (!craftType.value && craftTypes.value.length) {
    craftType.value = craftTypes.value[0]
  }
}

onMounted(() => {
  void load()
  void loadCraftTypes()
})
</script>

<template>
  <div class="course-layout">
    <section class="panel">
      <h3>创建课程</h3>
      <label>课程标题<input v-model="title" maxlength="100" placeholder="例如：剪纸入门与纹样基础" /></label>
      <div class="two-cols">
        <label>工艺类别<select v-model="craftType"><option v-for="item in craftTypeOptions" :key="item">{{ item }}</option></select></label>
        <label>难度<select v-model="difficulty"><option value="BEGINNER">入门</option><option value="INTERMEDIATE">进阶</option><option value="ADVANCED">精通</option></select></label>
      </div>
      <label>封面 URL（可选）<input v-model="coverUrl" placeholder="https://… 或 /api/files/…" /></label>
      <label>课程简介<textarea v-model="intro" rows="3" maxlength="500" /></label>
      <button class="cy-btn-solid action" :disabled="saving" @click="saveCourse">{{ saving ? '保存中…' : '保存课程草稿' }}</button>
    </section>

    <section class="panel">
      <h3>发布课程章节</h3>
      <label>所属课程<select v-model="selectedCourseId"><option v-for="course in courses" :key="course.id" :value="course.id">{{ course.title }}（{{ course.status === 'PUBLISHED' ? '已发布' : '草稿' }}）</option></select></label>
      <label>章节标题<input v-model="chapterTitle" maxlength="200" /></label>
      <label>视频 URL（可选）<input v-model="videoUrl" /></label>
      <div class="two-cols">
        <label>时长（秒）<input v-model.number="duration" type="number" min="0" /></label>
        <label>章节序号<input v-model.number="seq" type="number" min="0" /></label>
      </div>
      <label>图文内容<textarea v-model="content" rows="4" /></label>
      <button class="cy-btn-solid action" :disabled="publishing || !courses.length" @click="addChapter">{{ publishing ? '发布中…' : '保存并发布章节' }}</button>
    </section>

    <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
    <p v-if="successMsg" class="message success">{{ successMsg }}</p>

    <section class="course-list">
      <h3>我的课程</h3>
      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!courses.length" class="empty">尚未创建课程</div>
      <div v-else class="rows">
        <div v-for="course in courses" :key="course.id" class="course-row">
          <div><strong>{{ course.title }}</strong><span>{{ course.craftType }} · {{ course.chapterCount }} 章节 · {{ course.status === 'PUBLISHED' ? '已发布' : '草稿' }}</span></div>
          <RouterLink v-if="course.status === 'PUBLISHED'" :to="`/courses/${course.id}`" class="cy-btn">查看课程</RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.course-layout { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
.panel, .course-list { padding: 22px; border: 1px solid var(--line); background: rgba(255,255,255,.55); }
.panel h3, .course-list h3 { margin: 0 0 18px; font-family: var(--serif); font-size: 18px; }
label { display: block; margin-bottom: 13px; color: var(--dai-soft); font-size: 12px; }
input, select, textarea { display: block; width: 100%; margin-top: 6px; padding: 9px 11px; border: 1px solid var(--line); background: #fff; box-sizing: border-box; font: inherit; font-size: 13px; color: var(--ink); }
.two-cols { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.action { width: 100%; min-height: 40px; border: 0; cursor: pointer; }
.action:disabled { opacity: .55; }
.message { grid-column: 1 / -1; margin: 0; padding: 10px 14px; font-size: 13px; }
.error { background: #fbeaea; color: var(--cinnabar); }
.success { background: #eef3f4; color: var(--dai); }
.course-list { grid-column: 1 / -1; }
.course-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 13px 0; border-top: 1px solid var(--line); }
.course-row strong, .course-row span { display: block; }
.course-row span { margin-top: 5px; color: var(--dai-soft); font-size: 12px; }
.empty { padding: 30px 0; color: var(--dai-soft); text-align: center; font-size: 13px; }
@media (max-width: 900px) { .course-layout { grid-template-columns: 1fr; } .message, .course-list { grid-column: auto; } }
</style>
