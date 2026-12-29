<script setup lang="ts">
import axios from 'axios'
import { onMounted, onUnmounted, ref } from 'vue'
import { createWork, fetchMyWorks, uploadFile, type Work } from '@/api/work'
import http from '@/api/http'

const works = ref<Work[]>([])
const workImages = ref<Record<number, string>>({})
const file = ref<File>()
const preview = ref('')
const title = ref('')
const loading = ref(true)
const saving = ref(false)
const errorMsg = ref('')
const successMsg = ref('')

async function load() {
  loading.value = true
  try {
    works.value = (await fetchMyWorks({ page: 1, size: 24 })).records
    Object.values(workImages.value).forEach(url => URL.revokeObjectURL(url))
    workImages.value = {}
    await Promise.all(works.value.map(async work => {
      try {
        const { data } = await http.get<Blob>(work.imageUrl.replace(/^\/api/, ''), { responseType: 'blob' })
        workImages.value[work.id] = URL.createObjectURL(data)
      } catch {
        workImages.value[work.id] = ''
      }
    }))
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

function pickFile(event: Event) {
  const chosen = (event.target as HTMLInputElement).files?.[0]
  if (!chosen) return
  if (!/^image\/(jpeg|png|webp)$/.test(chosen.type) || chosen.size > 10 * 1024 * 1024) {
    errorMsg.value = '仅支持 JPG / PNG / WebP，且不能超过 10MB'
    return
  }
  if (preview.value) URL.revokeObjectURL(preview.value)
  file.value = chosen
  preview.value = URL.createObjectURL(chosen)
  if (!title.value) title.value = chosen.name.replace(/\.[^.]+$/, '')
  errorMsg.value = ''
}

async function save() {
  if (!file.value || !title.value.trim()) {
    errorMsg.value = '请选择图片并填写作品标题'
    return
  }
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const uploaded = await uploadFile(file.value)
    await createWork({ title: title.value.trim(), fileId: uploaded.id })
    successMsg.value = '作品已上传并进入审核，审核通过后会展示在公开主页'
    title.value = ''
    file.value = undefined
    if (preview.value) URL.revokeObjectURL(preview.value)
    preview.value = ''
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    saving.value = false
  }
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

onMounted(load)
onUnmounted(() => {
  if (preview.value) URL.revokeObjectURL(preview.value)
  Object.values(workImages.value).forEach(url => url && URL.revokeObjectURL(url))
})
</script>

<template>
  <div class="work-layout">
    <section class="upload-panel">
      <h3>上传代表作品</h3>
      <label class="drop">
        <input type="file" accept="image/jpeg,image/png,image/webp" hidden @change="pickFile" />
        <img v-if="preview" :src="preview" alt="作品预览" />
        <span v-else>+ 选择 JPG / PNG / WebP 图片（≤10MB）</span>
      </label>
      <label class="title-field">作品标题<input v-model="title" maxlength="100" /></label>
      <button class="cy-btn-solid save" :disabled="saving" @click="save">{{ saving ? '上传中…' : '上传并提交审核' }}</button>
      <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
      <p v-if="successMsg" class="message success">{{ successMsg }}</p>
    </section>
    <section>
      <h3>我的作品</h3>
      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!works.length" class="empty">尚未上传作品</div>
      <div v-else class="work-grid">
        <article v-for="work in works" :key="work.id">
          <img v-if="workImages[work.id]" :src="workImages[work.id]" :alt="work.title" loading="lazy" />
          <div v-else class="image-placeholder">图片暂不可读</div>
          <div><strong>{{ work.title }}</strong><span :class="work.status.toLowerCase()">{{ work.status === 'APPROVED' ? '已公开' : work.status === 'PENDING' ? '待审核' : '未通过' }}</span></div>
          <p v-if="work.auditRemark">{{ work.auditRemark }}</p>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.work-layout { display: grid; grid-template-columns: 320px 1fr; gap: 24px; align-items: start; }
h3 { margin: 0 0 16px; font-family: var(--serif); font-size: 18px; }
.upload-panel { padding: 20px; border: 1px solid var(--line); }
.drop { display: grid; min-height: 200px; place-items: center; border: 1px dashed var(--line); color: var(--dai-soft); font-size: 12px; text-align: center; cursor: pointer; overflow: hidden; }
.drop img { width: 100%; max-height: 280px; object-fit: contain; }
.title-field { display: block; margin-top: 15px; color: var(--dai-soft); font-size: 12px; }
.title-field input { display: block; width: 100%; margin-top: 6px; padding: 9px; border: 1px solid var(--line); box-sizing: border-box; }
.save { width: 100%; min-height: 40px; margin-top: 14px; border: 0; cursor: pointer; }
.message { padding: 9px; font-size: 12px; }
.error { color: var(--cinnabar); background: #fbeaea; }
.success { color: var(--dai); background: #eef3f4; }
.work-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.work-grid article { min-width: 0; border: 1px solid var(--line); background: #fff; }
.work-grid img { display: block; width: 100%; aspect-ratio: 1; object-fit: cover; }
.work-grid article div { display: flex; justify-content: space-between; gap: 8px; padding: 10px; font-size: 12px; }
.work-grid article span { white-space: nowrap; color: var(--dai-soft); }
.work-grid article span.approved { color: var(--dai); }
.work-grid article span.rejected { color: var(--cinnabar); }
.work-grid p { margin: 0; padding: 0 10px 10px; color: var(--cinnabar); font-size: 11px; }
.empty { padding: 50px 0; color: var(--dai-soft); text-align: center; }
@media (max-width: 1000px) { .work-layout { grid-template-columns: 280px 1fr; } .work-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 760px) { .work-layout { grid-template-columns: 1fr; } }
</style>
