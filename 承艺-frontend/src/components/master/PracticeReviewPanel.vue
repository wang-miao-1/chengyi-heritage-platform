<script setup lang="ts">
import axios from 'axios'
import { onMounted, onUnmounted, ref } from 'vue'
import { fetchPracticeImage, fetchWorkbenchPractices, reviewPractice, type Practice } from '@/api/master'

const practices = ref<Practice[]>([])
const imageUrls = ref<Record<number, string>>({})
const scores = ref<Record<number, number>>({})
const comments = ref<Record<number, string>>({})
const loading = ref(true)
const savingId = ref<number>()
const errorMsg = ref('')
const successMsg = ref('')

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    practices.value = await fetchWorkbenchPractices()
    for (const item of practices.value) {
      scores.value[item.id] = item.score ?? 80
      comments.value[item.id] = item.comment ?? ''
    }
    await Promise.all(practices.value.map(async item => {
      try {
        imageUrls.value[item.id] = URL.createObjectURL(await fetchPracticeImage(item.id))
      } catch {
        imageUrls.value[item.id] = ''
      }
    }))
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

async function submit(item: Practice) {
  const comment = comments.value[item.id]?.trim()
  const score = scores.value[item.id]
  if (!comment || score == null || score < 0 || score > 100) {
    errorMsg.value = '请填写 0-100 分评分和人工点评'
    return
  }
  savingId.value = item.id
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const updated = await reviewPractice(item.id, { score, comment })
    practices.value = practices.value.map(value => value.id === updated.id ? updated : value)
    successMsg.value = `已完成对《${item.workTitle}》的人工点评`
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    savingId.value = undefined
  }
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

onMounted(load)
onUnmounted(() => Object.values(imageUrls.value).forEach(url => url && URL.revokeObjectURL(url)))
</script>

<template>
  <div>
    <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
    <p v-if="successMsg" class="message success">{{ successMsg }}</p>
    <div v-if="loading" class="empty">正在加载学员练习…</div>
    <div v-else-if="!practices.length" class="empty">暂无分配给您或关联您课程的学员练习</div>
    <div v-else class="practice-list">
      <article v-for="item in practices" :key="item.id" class="practice">
        <img v-if="imageUrls[item.id]" :src="imageUrls[item.id]" :alt="item.workTitle" />
        <div v-else class="image-fallback">图片暂不可读</div>
        <div class="practice-info">
          <div class="title-row"><h3>{{ item.workTitle }}</h3><span :class="item.workStatus.toLowerCase()">{{ item.workStatus === 'APPROVED' ? '作品已公开' : item.workStatus === 'PENDING' ? '作品待审核' : '作品未通过' }}</span></div>
          <p>学员：{{ item.studentName || `用户 ${item.studentUserId}` }}<template v-if="item.courseTitle"> · 课程：{{ item.courseTitle }}</template></p>
          <p class="time">提交于 {{ new Date(item.createdAt).toLocaleString('zh-CN') }}</p>
          <p v-if="item.reviewedAt" class="reviewed">上次由 {{ item.reviewerName || '传承人' }} 点评于 {{ new Date(item.reviewedAt).toLocaleString('zh-CN') }}</p>
        </div>
        <div class="review-form">
          <label>评分（0-100）<input v-model.number="scores[item.id]" type="number" min="0" max="100" /></label>
          <label>人工点评<textarea v-model="comments[item.id]" rows="4" maxlength="2000" placeholder="指出技法优点、问题与改进建议" /></label>
          <button class="cy-btn-solid" :disabled="savingId === item.id" @click="submit(item)">{{ savingId === item.id ? '保存中…' : item.reviewedAt ? '更新人工点评' : '提交人工点评' }}</button>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.message { padding: 10px 14px; font-size: 13px; }
.error { background: #fbeaea; color: var(--cinnabar); }
.success { background: #eef3f4; color: var(--dai); }
.empty { padding: 70px 20px; color: var(--dai-soft); text-align: center; }
.practice-list { display: flex; flex-direction: column; gap: 18px; }
.practice { display: grid; grid-template-columns: 180px 1fr 1.2fr; gap: 20px; padding: 18px; border: 1px solid var(--line); background: rgba(255,255,255,.55); }
.practice > img { width: 180px; height: 180px; object-fit: cover; }
.title-row { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.title-row h3 { margin: 0; font-family: var(--serif); }
.title-row span { padding: 2px 7px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 11px; }
.title-row span.approved { color: var(--dai); }
.title-row span.rejected { color: var(--cinnabar); }
.practice-info p { color: var(--ink); font-size: 13px; line-height: 1.7; }
.practice-info .time, .practice-info .reviewed { color: var(--dai-soft); font-size: 12px; }
.review-form label { display: block; margin-bottom: 10px; color: var(--dai-soft); font-size: 12px; }
.review-form input, .review-form textarea { display: block; width: 100%; margin-top: 6px; padding: 8px 10px; border: 1px solid var(--line); box-sizing: border-box; font: inherit; font-size: 13px; }
.review-form button { width: 100%; min-height: 38px; border: 0; cursor: pointer; }
@media (max-width: 1100px) { .practice { grid-template-columns: 150px 1fr; } .practice > img { width: 150px; height: 150px; } .review-form { grid-column: 1 / -1; } }
@media (max-width: 600px) { .practice { grid-template-columns: 100px 1fr; gap: 12px; } .practice > img { width: 100px; height: 100px; } }
</style>
