<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { fetchMyWorks, uploadFile, type Work } from '@/api/work'
import http from '@/api/http'

const props = defineProps<{ workIds: number[]; imageFileIds: number[] }>()
const emit = defineEmits<{
  'update:workIds': [value: number[]]
  'update:imageFileIds': [value: number[]]
}>()

const works = ref<Work[]>([])
const workImages = ref<Record<number, string>>({})
const uploads = ref<Array<{ id: number; url: string; name: string }>>([])
const loading = ref(true)
const uploading = ref(false)
const errorMsg = ref('')
const selectedCount = computed(() => props.workIds.length + props.imageFileIds.length)

onMounted(async () => {
  try {
    works.value = (await fetchMyWorks({ page: 1, size: 50 })).records
    await Promise.all(works.value.map(async work => {
      try {
        const { data } = await http.get<Blob>(work.imageUrl.replace(/^\/api/, ''), { responseType: 'blob' })
        workImages.value[work.id] = URL.createObjectURL(data)
      } catch {
        workImages.value[work.id] = ''
      }
    }))
  } catch {
    errorMsg.value = '已有作品加载失败，仍可直接上传代表作图片'
  } finally {
    loading.value = false
  }
})

function toggleWork(id: number) {
  if (props.workIds.includes(id)) {
    emit('update:workIds', props.workIds.filter(item => item !== id))
    return
  }
  if (selectedCount.value >= 9) {
    errorMsg.value = '代表作品合计最多 9 个'
    return
  }
  errorMsg.value = ''
  emit('update:workIds', [...props.workIds, id])
}

async function pickImages(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  if (!files.length) return
  if (selectedCount.value + files.length > 9) {
    errorMsg.value = '代表作品合计最多 9 个'
    return
  }
  const invalid = files.find(file => !/^image\/(jpeg|png|webp)$/.test(file.type) || file.size > 10 * 1024 * 1024)
  if (invalid) {
    errorMsg.value = '仅支持 JPG / PNG / WebP，单张不能超过 10MB'
    return
  }
  uploading.value = true
  errorMsg.value = ''
  try {
    const nextIds = [...props.imageFileIds]
    for (const file of files) {
      const uploaded = await uploadFile(file)
      uploads.value.push({ id: uploaded.id, url: URL.createObjectURL(file), name: file.name })
      nextIds.push(uploaded.id)
      emit('update:imageFileIds', [...nextIds])
    }
  } catch (error) {
    errorMsg.value = axios.isAxiosError(error) ? error.response?.data?.message ?? '图片上传失败' : '图片上传失败'
  } finally {
    uploading.value = false
  }
}

function removeUpload(id: number) {
  const target = uploads.value.find(item => item.id === id)
  if (target) URL.revokeObjectURL(target.url)
  uploads.value = uploads.value.filter(item => item.id !== id)
  emit('update:imageFileIds', props.imageFileIds.filter(item => item !== id))
}

onUnmounted(() => {
  Object.values(workImages.value).forEach(url => url && URL.revokeObjectURL(url))
  uploads.value.forEach(item => URL.revokeObjectURL(item.url))
})
</script>

<template>
  <div class="picker">
    <div class="picker-head">
      <span>从已有作品选择，或上传图片（合计最多 9 个）</span>
      <strong>{{ selectedCount }} / 9</strong>
    </div>
    <div v-if="loading" class="hint">正在加载已有作品…</div>
    <div v-else-if="works.length" class="work-grid">
      <button
        v-for="work in works"
        :key="work.id"
        type="button"
        class="work-option"
        :class="{ selected: workIds.includes(work.id) }"
        @click="toggleWork(work.id)"
      >
        <img v-if="workImages[work.id]" :src="workImages[work.id]" :alt="work.title" loading="lazy" />
        <span v-else class="image-placeholder">图片暂不可读</span>
        <span>{{ work.title }}</span>
        <i>{{ workIds.includes(work.id) ? '已选择' : work.status === 'APPROVED' ? '已公开' : '审核中' }}</i>
      </button>
    </div>
    <p v-else class="hint">暂无已有作品，可上传代表作图片。</p>

    <label class="upload-btn" :class="{ disabled: uploading || selectedCount >= 9 }">
      <input
        type="file"
        accept="image/jpeg,image/png,image/webp"
        multiple
        hidden
        :disabled="uploading || selectedCount >= 9"
        @change="pickImages"
      />
      {{ uploading ? '上传中…' : '+ 上传代表作图片' }}
    </label>
    <div v-if="uploads.length" class="upload-grid">
      <div v-for="item in uploads" :key="item.id" class="upload-item">
        <img :src="item.url" :alt="item.name" />
        <button type="button" title="移除" @click="removeUpload(item.id)">×</button>
      </div>
    </div>
    <p v-if="errorMsg" class="error">{{ errorMsg }}</p>
  </div>
</template>

<style scoped>
.picker-head { display: flex; justify-content: space-between; gap: 12px; margin-bottom: 12px; color: var(--dai-soft); font-size: 12px; }
.picker-head strong { color: var(--dai); white-space: nowrap; }
.work-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.work-option { position: relative; padding: 0; border: 2px solid transparent; background: #f6f1e8; text-align: left; cursor: pointer; overflow: hidden; }
.work-option.selected { border-color: var(--cinnabar); }
.work-option img { display: block; width: 100%; aspect-ratio: 1; object-fit: cover; }
.work-option span { display: block; padding: 8px 8px 2px; overflow: hidden; color: var(--ink); font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
.work-option i { display: block; padding: 0 8px 8px; color: var(--dai-soft); font-size: 11px; font-style: normal; }
.work-option.selected i { color: var(--cinnabar); }
.upload-btn { display: inline-flex; margin-top: 14px; padding: 9px 14px; border: 1px dashed var(--dai); color: var(--dai); font-size: 13px; cursor: pointer; }
.upload-btn.disabled { opacity: .55; cursor: not-allowed; }
.upload-grid { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 12px; }
.upload-item { position: relative; width: 84px; height: 84px; }
.upload-item img { width: 100%; height: 100%; object-fit: cover; }
.upload-item button { position: absolute; top: 2px; right: 2px; width: 22px; height: 22px; padding: 0; border: 0; background: rgba(30, 28, 24, .72); color: #fff; cursor: pointer; }
.hint { color: var(--dai-soft); font-size: 12px; }
.error { margin: 10px 0 0; color: var(--cinnabar); font-size: 12px; }
@media (max-width: 640px) { .work-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
