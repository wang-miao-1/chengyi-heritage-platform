<script setup lang="ts">
import axios from 'axios'
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  createCuration,
  deleteCuration,
  fetchCuration,
  fetchMyCurations,
  publishCuration,
  replaceCurationItems,
  unpublishCuration,
  updateCuration,
  type CurationItem,
  type CuratedCollection,
} from '@/api/curation'
import { uploadFile, type Work } from '@/api/work'
import CurationWorkPicker from '@/components/CurationWorkPicker.vue'
import PageHero from '@/components/PageHero.vue'
import { confirmDialog } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useAuthStore } from '@/stores/auth'
import { fileThumb } from '@/utils/image'

const auth = useAuthStore()
const { toast } = useToast()
const PAGE_SIZE = 6
const curations = ref<CuratedCollection[]>([])
const loading = ref(auth.isLoggedIn)
const error = ref('')
const page = ref(1)
const total = ref(0)
const listRef = ref<HTMLElement | null>(null)
const editorRef = ref<HTMLElement | null>(null)
const actionKey = ref('')
const previewLoadingId = ref<number | null>(null)
const preview = ref<CuratedCollection | null>(null)

const editorOpen = ref(false)
const editorLoading = ref(false)
const editorError = ref('')
const editingId = ref<number | null>(null)
const current = ref<CuratedCollection | null>(null)
const form = reactive({ title: '', description: '', coverUrl: '' })
const draftItems = ref<CurationItem[]>([])
const savedMetadata = ref('')
const savedItems = ref('')
const savingMetadata = ref(false)
const savingItems = ref(false)
const uploading = ref(false)

const brokenListCovers = ref<Set<number>>(new Set())
const brokenItemImages = ref<Set<number>>(new Set())
const editorCoverBroken = ref(false)
const previewCoverBroken = ref(false)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const selectedIds = computed(() => draftItems.value.map((item) => item.id))
const metadataDirty = computed(() => editorOpen.value && metadataSnapshot() !== savedMetadata.value)
const itemsDirty = computed(() => editorOpen.value && itemsSnapshot(draftItems.value) !== savedItems.value)
const hasUnsaved = computed(() => metadataDirty.value || itemsDirty.value)
const hasInvalidItems = computed(() => draftItems.value.some((item) => item.workStatus !== 'APPROVED'))
const operationPending = computed(() => Boolean(actionKey.value)
  || savingMetadata.value || savingItems.value || uploading.value)

function resolveError(cause: unknown, fallback: string) {
  if (!axios.isAxiosError(cause)) return fallback
  const status = cause.response?.status
  if (status === 401) return '登录已失效，请重新登录'
  if (status === 403) return '无权操作该策展，只能管理本人创建的内容'
  if (!cause.response) return '无法连接服务器，请确认后端已启动'
  return cause.response.data?.message ?? fallback
}

function metadataSnapshot() {
  return JSON.stringify({
    title: form.title.trim(),
    description: form.description.trim(),
    coverUrl: form.coverUrl.trim(),
  })
}

function itemsSnapshot(items: CurationItem[]) {
  return JSON.stringify(items.map((item) => ({ workId: item.id, note: item.note?.trim() || '' })))
}

function metadataPayload() {
  return {
    title: form.title.trim(),
    description: form.description.trim() || null,
    coverUrl: form.coverUrl.trim() || null,
  }
}

function replaceInList(collection: CuratedCollection) {
  const index = curations.value.findIndex((item) => item.id === collection.id)
  if (index !== -1) curations.value.splice(index, 1, collection)
  if (preview.value?.id === collection.id) preview.value = collection
}

function applyMetadata(collection: CuratedCollection) {
  current.value = collection
  form.title = collection.title
  form.description = collection.description ?? ''
  form.coverUrl = collection.coverUrl ?? ''
  savedMetadata.value = JSON.stringify({
    title: collection.title,
    description: collection.description ?? '',
    coverUrl: collection.coverUrl ?? '',
  })
  replaceInList(collection)
}

function applyItems(collection: CuratedCollection) {
  current.value = collection
  draftItems.value = collection.items.map((item) => ({ ...item }))
  savedItems.value = itemsSnapshot(collection.items)
  brokenItemImages.value = new Set()
  replaceInList(collection)
}

function setEditorData(collection: CuratedCollection) {
  editingId.value = collection.id
  applyMetadata(collection)
  applyItems(collection)
}

function resetEditor() {
  editorOpen.value = false
  editorLoading.value = false
  editorError.value = ''
  editingId.value = null
  current.value = null
  form.title = ''
  form.description = ''
  form.coverUrl = ''
  draftItems.value = []
  savedMetadata.value = ''
  savedItems.value = ''
  editorCoverBroken.value = false
}

async function scrollToEditor() {
  await nextTick()
  editorRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function guardUnsaved() {
  if (!editorOpen.value || !hasUnsaved.value) return true
  toast('当前策展有未保存更改，请先保存或取消编辑', 'info')
  void scrollToEditor()
  return false
}

async function openCreate() {
  if (operationPending.value || !guardUnsaved()) return
  resetEditor()
  editorOpen.value = true
  savedMetadata.value = metadataSnapshot()
  savedItems.value = itemsSnapshot([])
  await scrollToEditor()
}

async function closeEditor() {
  if (operationPending.value || editorLoading.value) return
  if (hasUnsaved.value) {
    const confirmed = await confirmDialog({
      title: '放弃未保存更改？',
      message: '关闭编辑器将丢弃尚未保存的策展信息、作品顺序或备注。',
      confirmText: '放弃更改',
      danger: true,
    })
    if (!confirmed) return
  }
  resetEditor()
}

async function startEdit(collection: CuratedCollection) {
  if (operationPending.value || editorLoading.value || !guardUnsaved()) return
  resetEditor()
  editorOpen.value = true
  editorLoading.value = true
  editingId.value = collection.id
  await scrollToEditor()
  try {
    setEditorData(await fetchCuration(collection.id))
  } catch (cause) {
    editorError.value = resolveError(cause, '策展详情加载失败')
  } finally {
    editorLoading.value = false
  }
}

async function loadMine() {
  if (!auth.isLoggedIn) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    const result = await fetchMyCurations({ page: page.value, size: PAGE_SIZE })
    curations.value = result.records
    total.value = result.total
    brokenListCovers.value = new Set()
  } catch (cause) {
    curations.value = []
    error.value = resolveError(cause, '我的策展加载失败')
  } finally {
    loading.value = false
  }
}

function changePage(next: number) {
  if (next < 1 || next > totalPages.value || next === page.value || loading.value || !guardUnsaved()) return
  page.value = next
  void loadMine()
  listRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function saveMetadata() {
  if (operationPending.value || editorLoading.value) return
  editorError.value = ''
  if (!form.title.trim()) {
    editorError.value = '请填写策展标题'
    return
  }
  savingMetadata.value = true
  try {
    if (editingId.value === null) {
      const created = await createCuration({ ...metadataPayload(), status: 'DRAFT' })
      setEditorData(created)
      page.value = 1
      await loadMine()
      toast('草稿已创建，现在可以添加作品并编排顺序', 'success')
    } else {
      const updated = await updateCuration(editingId.value, {
        ...metadataPayload(),
        status: current.value?.status,
      })
      applyMetadata(updated)
      toast('策展信息已保存', 'success')
    }
  } catch (cause) {
    editorError.value = resolveError(cause, '策展信息保存失败')
  } finally {
    savingMetadata.value = false
  }
}

async function pickCover(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file || operationPending.value) return
  if (!/^image\/(jpeg|png|webp)$/.test(file.type) || file.size > 10 * 1024 * 1024) {
    editorError.value = '封面仅支持 JPG / PNG / WebP，且不能超过 10MB'
    return
  }
  uploading.value = true
  editorError.value = ''
  try {
    const uploaded = await uploadFile(file)
    form.coverUrl = uploaded.url
    editorCoverBroken.value = false
    toast('封面已上传，请点击“保存策展信息”使其生效', 'success')
  } catch (cause) {
    editorError.value = resolveError(cause, '封面上传失败')
  } finally {
    uploading.value = false
  }
}

function addWork(work: Work) {
  if (work.status !== 'APPROVED') {
    toast('只能收录审核通过的公开作品', 'error')
    return
  }
  if (selectedIds.value.includes(work.id)) return
  if (draftItems.value.length >= 50) {
    toast('每个策展最多收录 50 件作品', 'error')
    return
  }
  draftItems.value.push({
    id: work.id,
    title: work.title,
    imageUrl: work.imageUrl || work.coverUrl,
    ownerId: work.ownerId,
    ownerNickname: work.author?.nickname ?? null,
    note: '',
    sortOrder: draftItems.value.length,
    workStatus: work.status,
  })
}

function removeItem(index: number) {
  draftItems.value = draftItems.value
    .filter((_, itemIndex) => itemIndex !== index)
    .map((item, itemIndex) => ({ ...item, sortOrder: itemIndex }))
}

function moveItem(index: number, offset: -1 | 1) {
  const target = index + offset
  if (target < 0 || target >= draftItems.value.length) return
  const next = [...draftItems.value]
  const [moved] = next.splice(index, 1)
  next.splice(target, 0, moved)
  draftItems.value = next.map((item, itemIndex) => ({ ...item, sortOrder: itemIndex }))
}

async function saveItems() {
  if (operationPending.value || editorLoading.value || editingId.value === null) return
  editorError.value = ''
  if (draftItems.value.length > 50) {
    editorError.value = '每个策展最多收录 50 件作品'
    return
  }
  if (current.value?.status === 'PUBLISHED' && draftItems.value.length < 1) {
    editorError.value = '已发布策展至少保留 1 件作品；如需清空，请先取消发布'
    return
  }
  if (hasInvalidItems.value) {
    editorError.value = '列表中存在非 APPROVED 或已失效作品，请移除后再保存'
    return
  }
  savingItems.value = true
  try {
    const updated = await replaceCurationItems(editingId.value, draftItems.value.map((item) => ({
      workId: item.id,
      note: item.note?.trim() || undefined,
    })))
    applyItems(updated)
    toast('作品、备注与展示顺序已保存', 'success')
  } catch (cause) {
    editorError.value = resolveError(cause, '作品与排序保存失败')
  } finally {
    savingItems.value = false
  }
}

function publishValidation(collection: CuratedCollection) {
  if (collection.items.length < 1 || collection.items.length > 50) {
    toast('发布策展需要 1–50 件作品', 'error')
    return false
  }
  if (collection.items.some((item) => item.workStatus !== 'APPROVED')) {
    toast('存在非公开或已失效作品，请先在编辑器中移除', 'error')
    return false
  }
  return true
}

async function togglePublish(collection: CuratedCollection) {
  if (operationPending.value) return
  const publishing = collection.status !== 'PUBLISHED'
  if (publishing && current.value?.id === collection.id && hasUnsaved.value) {
    toast('请先保存当前策展信息与作品排序，再发布', 'info')
    return
  }
  const latest = current.value?.id === collection.id ? current.value : collection
  if (publishing && !publishValidation(latest)) return
  const key = `${publishing ? 'publish' : 'unpublish'}-${collection.id}`
  actionKey.value = key
  try {
    const confirmed = await confirmDialog({
      title: publishing ? '公开发布这个专题？' : '取消公开这个专题？',
      message: publishing
        ? `“${collection.title}”将对所有访客可见，共 ${latest.items.length} 件作品。策展是公开展示，不等于私人收藏夹。`
        : `“${collection.title}”将转为草稿，公开详情页会立即停止访问，但策展内容和排序会保留。`,
      confirmText: publishing ? '确认发布' : '取消发布',
      danger: !publishing,
    })
    if (!confirmed) return
    const updated = publishing
      ? await publishCuration(collection.id)
      : await unpublishCuration(collection.id)
    current.value = current.value?.id === updated.id ? updated : current.value
    replaceInList(updated)
    toast(publishing ? '专题已公开发布' : '专题已转为草稿', 'success')
  } catch (cause) {
    toast(resolveError(cause, publishing ? '发布失败' : '取消发布失败'), 'error')
  } finally {
    actionKey.value = ''
  }
}

async function removeCuration(collection: CuratedCollection) {
  if (operationPending.value) return
  actionKey.value = `delete-${collection.id}`
  try {
    const confirmed = await confirmDialog({
      title: '永久删除这个专题？',
      message: `“${collection.title}”及其作品顺序、单品备注都会被删除，原作品本身不受影响。此操作无法撤销。`,
      confirmText: '永久删除',
      danger: true,
    })
    if (!confirmed) return
    await deleteCuration(collection.id)
    if (editingId.value === collection.id) resetEditor()
    if (preview.value?.id === collection.id) preview.value = null
    if (curations.value.length === 1 && page.value > 1) page.value -= 1
    await loadMine()
    toast('策展已删除，收录的作品仍保留在展厅中', 'success')
  } catch (cause) {
    toast(resolveError(cause, '删除失败'), 'error')
  } finally {
    actionKey.value = ''
  }
}

async function openPreview(collection: CuratedCollection) {
  if (previewLoadingId.value !== null) return
  previewLoadingId.value = collection.id
  previewCoverBroken.value = false
  try {
    preview.value = await fetchCuration(collection.id)
    await nextTick()
    document.getElementById('curation-private-preview')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  } catch (cause) {
    toast(resolveError(cause, '本人预览加载失败'), 'error')
  } finally {
    previewLoadingId.value = null
  }
}

function markListCoverBroken(id: number) {
  brokenListCovers.value = new Set(brokenListCovers.value).add(id)
}

function markItemBroken(id: number) {
  brokenItemImages.value = new Set(brokenItemImages.value).add(id)
}

function formatDate(value: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleDateString('zh-CN')
}

function workStatusLabel(status: CurationItem['workStatus']) {
  if (status === 'APPROVED') return '已公开'
  if (status === 'PENDING') return '审核中'
  if (status === 'REJECTED') return '未通过'
  return '作品不可用'
}

watch(() => form.coverUrl, () => { editorCoverBroken.value = false })
watch(() => preview.value?.id, () => { previewCoverBroken.value = false })
onMounted(() => { void loadMine() })
</script>

<template>
  <div class="my-curations-page">
    <PageHero
      eyebrow="我的策展 / MY CURATIONS"
      title="编排自己的公开专题"
      description="策展是公开展示，不等于私人收藏夹。发布后，专题标题、介绍、作品顺序与策展人注都会对访客可见。"
    />

    <main class="cy-container page-body">
      <section v-if="!auth.isLoggedIn" class="state login-state">
        <p class="eyebrow">需要登录 / SIGN IN</p>
        <h2>登录后管理你的策展</h2>
        <p>你可以创建草稿、收录公开作品、编排顺序，并决定何时公开发布。</p>
        <RouterLink :to="{ name: 'login', query: { redirect: '/curations/mine' } }" class="cy-btn-solid">前往登录</RouterLink>
      </section>

      <template v-else>
        <div class="topbar">
          <div>
            <p class="eyebrow">公开表达，而非私人收藏</p>
            <p>只有审核通过的作品才能收录；发布时需保留 1–50 件公开作品。</p>
          </div>
          <div class="topbar-actions">
            <RouterLink to="/curations" class="text-link">浏览公开专题</RouterLink>
            <button type="button" class="cy-btn-solid" :disabled="operationPending" @click="openCreate">+ 新建策展</button>
          </div>
        </div>

        <section v-if="editorOpen" ref="editorRef" class="editor" aria-labelledby="editor-title">
          <header class="editor-heading">
            <div>
              <p class="eyebrow">{{ editingId === null ? '新建草稿 / NEW DRAFT' : `策展 #${editingId}` }}</p>
              <h2 id="editor-title">{{ editingId === null ? '创建专题策展' : '编辑专题策展' }}</h2>
            </div>
            <div class="editor-heading-actions">
              <span v-if="current" class="status" :class="current.status.toLowerCase()">{{ current.status === 'PUBLISHED' ? '已发布' : '草稿' }}</span>
              <button type="button" class="close-button" :disabled="operationPending || editorLoading" @click="closeEditor">关闭</button>
            </div>
          </header>

          <div v-if="editorLoading" class="editor-loading">正在读取本人策展详情…</div>
          <template v-else>
            <p v-if="hasUnsaved" class="unsaved-notice" role="status">有尚未保存的更改。发布前需要先保存。</p>
            <p v-if="editorError" class="editor-error" role="alert">{{ editorError }}</p>

            <div class="editor-layout">
              <form class="metadata-form" @submit.prevent="saveMetadata">
                <label>
                  <span>策展标题 <b>必填</b></span>
                  <input v-model="form.title" type="text" maxlength="100" required placeholder="例如：指尖上的东方秩序" />
                  <small>{{ form.title.length }} / 100</small>
                </label>
                <label>
                  <span>专题介绍</span>
                  <textarea v-model="form.description" rows="6" maxlength="2000" placeholder="说明主题、选品思路，以及希望观众如何观看……" />
                  <small>{{ form.description.length }} / 2000</small>
                </label>
                <label>
                  <span>封面地址 <b>选填</b></span>
                  <input v-model="form.coverUrl" type="text" maxlength="500" placeholder="HTTP(S) 图片地址或上传后的安全相对路径" />
                </label>
                <div class="cover-tools">
                  <label class="upload-button" :class="{ disabled: operationPending }">
                    <input type="file" accept="image/jpeg,image/png,image/webp" hidden :disabled="operationPending" @change="pickCover" />
                    {{ uploading ? '上传中…' : '上传封面图片' }}
                  </label>
                  <span>JPG / PNG / WebP，≤10MB</span>
                </div>
                <div v-if="form.coverUrl" class="editor-cover-preview">
                  <img v-if="!editorCoverBroken" :src="fileThumb(form.coverUrl, 640)" alt="策展封面预览" @error="editorCoverBroken = true" />
                  <div v-else>封面暂不可预览，保存后仍可使用该地址</div>
                </div>
                <button type="submit" class="cy-btn-solid save-metadata" :disabled="operationPending || editorLoading || !metadataDirty || !form.title.trim()">
                  {{ savingMetadata ? '保存中…' : editingId === null ? '创建草稿并添加作品' : '保存策展信息' }}
                </button>
              </form>

              <aside class="publish-panel">
                <p class="eyebrow">发布检查 / CHECKLIST</p>
                <h3>公开之前</h3>
                <ul>
                  <li>至少 1 件、最多 50 件作品</li>
                  <li>每件作品都必须保持 APPROVED</li>
                  <li>作品顺序和备注会先保存，再公开</li>
                  <li>取消发布后随时可重新编辑</li>
                </ul>
                <template v-if="current">
                  <p class="publish-count">当前已保存 <strong>{{ current.items.length }}</strong> 件作品</p>
                  <button v-if="current.status === 'DRAFT'" type="button" class="cy-btn-solid" :disabled="operationPending || hasUnsaved" @click="togglePublish(current)">
                    {{ actionKey === `publish-${current.id}` ? '处理中…' : '发布专题' }}
                  </button>
                  <button v-else type="button" class="cy-btn" :disabled="operationPending" @click="togglePublish(current)">
                    {{ actionKey === `unpublish-${current.id}` ? '处理中…' : '取消发布' }}
                  </button>
                  <button type="button" class="preview-button" :disabled="previewLoadingId !== null" @click="openPreview(current)">本人预览（已保存内容）</button>
                  <RouterLink v-if="current.status === 'PUBLISHED'" :to="`/curations/${current.id}`" class="public-link">打开公开详情 →</RouterLink>
                </template>
                <p v-else class="draft-hint">先创建草稿，即可从真实作品中选品、排序并填写策展人注。</p>
              </aside>
            </div>

            <section v-if="editingId !== null" class="items-editor" aria-labelledby="items-title">
              <header class="items-heading">
                <div>
                  <p class="eyebrow">展品与顺序 / ITEMS</p>
                  <h3 id="items-title">已选作品 <span>{{ draftItems.length }} / 50</span></h3>
                </div>
                <button type="button" class="cy-btn-solid" :disabled="operationPending || !itemsDirty" @click="saveItems">
                  {{ savingItems ? '保存中…' : '保存作品与排序' }}
                </button>
              </header>
              <p v-if="hasInvalidItems" class="invalid-warning" role="alert">有作品已不再公开或已失效。它在本人预览中可见，但不能保存或发布，请移除。</p>

              <div v-if="draftItems.length === 0" class="empty-items">
                尚未选择作品。草稿可以暂时留空，发布前请从下方添加至少 1 件公开作品。
              </div>
              <ol v-else class="selected-items">
                <li v-for="(item, index) in draftItems" :key="item.id" class="selected-item">
                  <span class="item-index">{{ String(index + 1).padStart(2, '0') }}</span>
                  <div class="selected-image">
                    <img v-if="item.imageUrl && !brokenItemImages.has(item.id)" :src="fileThumb(item.imageUrl, 240)" :alt="item.title || '作品图片'" loading="lazy" @error="markItemBroken(item.id)" />
                    <div v-else>暂无图片</div>
                  </div>
                  <div class="selected-main">
                    <div class="selected-title">
                      <div>
                        <h4>{{ item.title || `作品 #${item.id} 已不可用` }}</h4>
                        <p>{{ item.ownerNickname || '承艺作者' }} · <span :class="{ invalid: item.workStatus !== 'APPROVED' }">{{ workStatusLabel(item.workStatus) }}</span></p>
                      </div>
                      <div class="move-actions">
                        <button type="button" :disabled="index === 0 || operationPending" :aria-label="`上移${item.title || '作品'}`" @click="moveItem(index, -1)">↑ 上移</button>
                        <button type="button" :disabled="index === draftItems.length - 1 || operationPending" :aria-label="`下移${item.title || '作品'}`" @click="moveItem(index, 1)">↓ 下移</button>
                        <button type="button" class="remove-item" :disabled="operationPending" @click="removeItem(index)">移除</button>
                      </div>
                    </div>
                    <label class="item-note">
                      <span>单品备注 / 策展人注</span>
                      <textarea v-model="item.note" rows="2" maxlength="500" placeholder="说明它与主题、前一件作品或工艺线索的关系……" />
                      <small>{{ item.note?.length || 0 }} / 500</small>
                    </label>
                  </div>
                </li>
              </ol>

              <CurationWorkPicker :selected-ids="selectedIds" :disabled="operationPending" @add="addWork" />
            </section>
          </template>
        </section>

        <section v-if="preview" id="curation-private-preview" class="private-preview" aria-labelledby="preview-title">
          <header class="preview-heading">
            <div>
              <p class="eyebrow">本人预览 / PRIVATE PREVIEW</p>
              <h2 id="preview-title">{{ preview.title }}</h2>
            </div>
            <div class="preview-actions">
              <span class="status" :class="preview.status.toLowerCase()">{{ preview.status === 'PUBLISHED' ? '已发布' : '草稿，仅本人可见' }}</span>
              <RouterLink v-if="preview.status === 'PUBLISHED'" :to="`/curations/${preview.id}`">公开详情 →</RouterLink>
              <button type="button" @click="preview = null">关闭预览</button>
            </div>
          </header>
          <p class="preview-notice">此处展示服务端已保存的本人版本；非公开作品会标注，且不会出现在公开详情中。</p>
          <div v-if="preview.coverUrl" class="preview-cover">
            <img v-if="!previewCoverBroken" :src="fileThumb(preview.coverUrl, 1100)" :alt="`${preview.title}封面`" @error="previewCoverBroken = true" />
            <div v-else>封面图片暂不可见</div>
          </div>
          <p v-if="preview.description" class="preview-description">{{ preview.description }}</p>
          <div v-if="preview.items.length === 0" class="empty-items">这个策展还没有作品。</div>
          <ol v-else class="preview-items">
            <li v-for="(item, index) in preview.items" :key="item.id">
              <span>{{ String(index + 1).padStart(2, '0') }}</span>
              <div class="preview-item-image">
                <img v-if="item.imageUrl && !brokenItemImages.has(item.id)" :src="fileThumb(item.imageUrl, 360)" :alt="item.title || '作品图片'" loading="lazy" @error="markItemBroken(item.id)" />
                <div v-else>图片暂不可见</div>
              </div>
              <div>
                <p class="preview-work-status" :class="{ invalid: item.workStatus !== 'APPROVED' }">{{ workStatusLabel(item.workStatus) }}<template v-if="item.workStatus !== 'APPROVED'"> · 不会公开展出</template></p>
                <RouterLink v-if="item.workStatus === 'APPROVED'" :to="`/gallery/${item.id}`"><h3>{{ item.title || `作品 #${item.id}` }}</h3></RouterLink>
                <h3 v-else>{{ item.title || `作品 #${item.id} 已不可用` }}</h3>
                <p class="preview-author">作者 · {{ item.ownerNickname || '承艺作者' }}</p>
                <p v-if="item.note" class="preview-note"><strong>策展人注</strong>{{ item.note }}</p>
              </div>
            </li>
          </ol>
        </section>

        <section ref="listRef" class="mine-list" aria-labelledby="mine-title">
          <header class="mine-heading">
            <div>
              <p class="eyebrow">全部策展 / COLLECTIONS</p>
              <h2 id="mine-title">我的专题</h2>
            </div>
            <span v-if="!loading && !error">共 {{ total }} 个</span>
          </header>

          <div v-if="loading" class="state">正在读取我的策展…</div>
          <div v-else-if="error" class="state error-state" role="alert">
            <h3>无法读取策展</h3><p>{{ error }}</p><button type="button" class="cy-btn" @click="loadMine">重新加载</button>
          </div>
          <div v-else-if="curations.length === 0" class="state">
            <h3>还没有策展草稿</h3>
            <p>从一个主题开始，选择公开作品并写下你的观看线索。</p>
            <button type="button" class="cy-btn-solid" @click="openCreate">创建第一个策展</button>
          </div>

          <div v-else class="collection-list">
            <article v-for="collection in curations" :key="collection.id" class="collection-card">
              <div class="collection-cover">
                <img v-if="collection.coverUrl && !brokenListCovers.has(collection.id)" :src="fileThumb(collection.coverUrl, 480)" :alt="`${collection.title}封面`" loading="lazy" @error="markListCoverBroken(collection.id)" />
                <div v-else><span>{{ collection.status === 'PUBLISHED' ? '公开专题' : '策展草稿' }}</span></div>
              </div>
              <div class="collection-content">
                <div class="collection-title-row">
                  <div>
                    <p class="collection-meta"><span class="status" :class="collection.status.toLowerCase()">{{ collection.status === 'PUBLISHED' ? '已发布' : '草稿' }}</span> · {{ collection.itemCount }} 件作品 · 更新于 {{ formatDate(collection.updatedAt) }}</p>
                    <h3>{{ collection.title }}</h3>
                  </div>
                </div>
                <p v-if="collection.description" class="collection-description">{{ collection.description }}</p>
                <p v-else class="collection-description muted">尚未填写专题介绍</p>
                <div class="collection-actions">
                  <button type="button" class="primary-action" :disabled="operationPending" @click="startEdit(collection)">编辑与选品</button>
                  <button type="button" :disabled="previewLoadingId !== null" @click="openPreview(collection)">{{ previewLoadingId === collection.id ? '读取中…' : '本人预览' }}</button>
                  <button v-if="collection.status === 'DRAFT'" type="button" :disabled="operationPending" @click="togglePublish(collection)">{{ actionKey === `publish-${collection.id}` ? '发布中…' : '发布' }}</button>
                  <button v-else type="button" :disabled="operationPending" @click="togglePublish(collection)">{{ actionKey === `unpublish-${collection.id}` ? '处理中…' : '取消发布' }}</button>
                  <RouterLink v-if="collection.status === 'PUBLISHED'" :to="`/curations/${collection.id}`">公开详情 →</RouterLink>
                  <button type="button" class="delete-action" :disabled="operationPending" @click="removeCuration(collection)">{{ actionKey === `delete-${collection.id}` ? '删除中…' : '删除' }}</button>
                </div>
              </div>
            </article>
          </div>

          <nav v-if="totalPages > 1 && !loading && !error" class="pagination" aria-label="我的策展分页">
            <button type="button" :disabled="page === 1" @click="changePage(page - 1)">上一页</button>
            <span>{{ page }} / {{ totalPages }}</span>
            <button type="button" :disabled="page === totalPages" @click="changePage(page + 1)">下一页</button>
          </nav>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.page-body { padding-block: clamp(38px, 5vw, 64px) clamp(64px, 8vw, 104px); }
.eyebrow { margin: 0 0 9px; color: var(--gold-deep); font-size: 10px; letter-spacing: 0.18em; }
.topbar { display: flex; align-items: center; justify-content: space-between; gap: 24px; padding-bottom: 26px; border-bottom: 1px solid var(--hair); }
.topbar > div > p:last-child { margin: 0; color: var(--ink-3); font-size: 13px; line-height: 1.8; }
.topbar-actions { display: flex; flex: 0 0 auto; align-items: center; gap: 22px; }
.topbar button, .state button, .editor button, .private-preview button { cursor: pointer; }
.topbar button:disabled, .editor button:disabled { cursor: not-allowed; opacity: 0.5; }
.text-link { color: var(--gold-deep); font-size: 12px; text-decoration: none; }

.state { display: flex; min-height: 260px; flex-direction: column; align-items: center; justify-content: center; gap: 12px; padding: 42px 22px; border-bottom: 1px solid var(--hair); color: var(--ink-3); text-align: center; }
.state h2, .state h3 { margin: 0; color: var(--ink); font-family: var(--serif); font-size: 25px; font-weight: 600; }
.state p { max-width: 520px; margin: 0; font-size: 13px; line-height: 1.8; }
.login-state { min-height: 420px; }
.error-state { color: var(--cinnabar); }

.editor, .private-preview { scroll-margin-top: 24px; margin-top: 36px; padding: clamp(22px, 3vw, 36px); border: 1px solid var(--hair); background: rgba(255, 253, 248, 0.5); }
.editor-heading, .preview-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; padding-bottom: 22px; border-bottom: 1px solid var(--hair); }
.editor-heading h2, .preview-heading h2, .mine-heading h2 { margin: 0; font-family: var(--serif); font-size: clamp(25px, 3vw, 34px); font-weight: 600; }
.editor-heading-actions, .preview-actions { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 12px; }
.status { display: inline-block; padding: 3px 8px; border: 1px solid var(--hair); font-size: 10px; font-weight: 400; letter-spacing: 0.06em; white-space: nowrap; }
.status.published { border-color: rgba(59, 103, 89, 0.45); color: #386853; }
.status.draft { border-color: rgba(176, 141, 87, 0.55); color: var(--gold-deep); }
.close-button, .preview-actions button { padding: 4px 0; border: 0; border-bottom: 1px solid var(--hair); background: transparent; color: var(--ink-3); font-size: 12px; }
.editor-loading { padding: 70px 0; color: var(--ink-3); text-align: center; }
.unsaved-notice, .editor-error, .invalid-warning { margin: 20px 0 0; padding: 11px 14px; font-size: 12px; line-height: 1.7; }
.unsaved-notice { background: rgba(176, 141, 87, 0.09); color: var(--gold-deep); }
.editor-error, .invalid-warning { background: rgba(166, 75, 60, 0.07); color: var(--cinnabar); }

.editor-layout { display: grid; grid-template-columns: minmax(0, 1fr) 280px; gap: clamp(28px, 4vw, 52px); padding-top: 28px; }
.metadata-form > label { position: relative; display: block; margin-bottom: 20px; }
.metadata-form label > span, .item-note > span { display: block; margin-bottom: 7px; color: var(--ink-2); font-size: 12px; }
.metadata-form label > span b { color: var(--gold-deep); font-size: 10px; font-weight: 400; }
.metadata-form input, .metadata-form textarea, .item-note textarea { box-sizing: border-box; width: 100%; border: 1px solid var(--hair); border-radius: 0; background: rgba(255, 255, 255, 0.5); color: var(--ink); font: inherit; font-size: 13px; outline: none; }
.metadata-form input { height: 42px; padding: 0 12px; }
.metadata-form textarea, .item-note textarea { padding: 11px 12px; line-height: 1.75; resize: vertical; }
.metadata-form input:focus, .metadata-form textarea:focus, .item-note textarea:focus { border-color: var(--gold); }
.metadata-form label > small { position: absolute; right: 8px; bottom: 7px; padding: 1px 3px; background: var(--paper); color: var(--ink-3); font-size: 9px; }
.cover-tools { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; margin: -8px 0 20px; }
.cover-tools > span { color: var(--ink-3); font-size: 10px; }
.upload-button { padding: 7px 11px; border: 1px solid var(--hair); color: var(--gold-deep); font-size: 11px; cursor: pointer; }
.upload-button.disabled { cursor: not-allowed; opacity: 0.5; }
.editor-cover-preview { width: min(300px, 100%); aspect-ratio: 16 / 9; margin-bottom: 20px; overflow: hidden; background: var(--bg-deep); }
.editor-cover-preview img { display: block; width: 100%; height: 100%; object-fit: cover; }
.editor-cover-preview > div { display: grid; height: 100%; place-items: center; padding: 18px; box-sizing: border-box; color: var(--ink-3); font-size: 11px; text-align: center; }
.save-metadata { min-height: 42px; padding-inline: 20px; }
.publish-panel { align-self: start; padding: 22px; border-left: 2px solid var(--gold); background: rgba(176, 141, 87, 0.055); }
.publish-panel h3 { margin: 0; font-family: var(--serif); font-size: 22px; font-weight: 600; }
.publish-panel ul { margin: 18px 0; padding-left: 18px; color: var(--ink-3); font-size: 12px; line-height: 2; }
.publish-count { color: var(--ink-3); font-size: 12px; }
.publish-count strong { color: var(--ink); font-family: var(--serif); font-size: 22px; }
.publish-panel > button { width: 100%; min-height: 38px; margin-top: 10px; }
.preview-button { border: 0; border-bottom: 1px solid var(--hair); background: transparent; color: var(--ink-2); font-size: 12px; }
.public-link { display: block; margin-top: 16px; color: var(--gold-deep); font-size: 12px; text-align: center; text-decoration: none; }
.draft-hint { margin: 18px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }

.items-editor { margin-top: 40px; padding-top: 30px; border-top: 1px solid var(--hair); }
.items-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 18px; }
.items-heading h3 { margin: 0; font-family: var(--serif); font-size: 25px; font-weight: 600; }
.items-heading h3 span { color: var(--ink-3); font-family: var(--sans); font-size: 12px; font-weight: 400; }
.empty-items { margin-top: 20px; padding: 28px 18px; border: 1px dashed var(--hair); color: var(--ink-3); font-size: 12px; line-height: 1.8; text-align: center; }
.selected-items { display: grid; gap: 16px; margin: 24px 0 34px; padding: 0; list-style: none; }
.selected-item { display: grid; grid-template-columns: 36px 110px minmax(0, 1fr); gap: 16px; padding: 16px; border: 1px solid var(--hair); background: rgba(255, 255, 255, 0.35); }
.item-index { padding-top: 3px; color: var(--gold-deep); font-family: var(--serif); font-size: 20px; }
.selected-image { width: 110px; aspect-ratio: 1; overflow: hidden; background: var(--bg-deep); }
.selected-image img { display: block; width: 100%; height: 100%; object-fit: cover; }
.selected-image > div { display: grid; height: 100%; place-items: center; color: var(--ink-3); font-size: 10px; }
.selected-main { min-width: 0; }
.selected-title { display: flex; justify-content: space-between; gap: 16px; }
.selected-title h4 { margin: 0; font-family: var(--serif); font-size: 19px; font-weight: 600; }
.selected-title p { margin: 5px 0 0; color: var(--ink-3); font-size: 11px; }
.invalid { color: var(--cinnabar) !important; }
.move-actions { display: flex; flex: 0 0 auto; align-items: flex-start; gap: 10px; }
.move-actions button { padding: 3px 0; border: 0; background: transparent; color: var(--ink-3); font-size: 11px; }
.move-actions .remove-item { color: var(--cinnabar); }
.item-note { position: relative; display: block; margin-top: 13px; }
.item-note small { position: absolute; right: 7px; bottom: 6px; color: var(--ink-3); font-size: 9px; }

.private-preview { scroll-margin-top: 24px; }
.preview-notice { margin: 18px 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.preview-actions a { color: var(--gold-deep); font-size: 12px; text-decoration: none; }
.preview-cover { max-height: 440px; aspect-ratio: 16 / 6; overflow: hidden; background: var(--bg-deep); }
.preview-cover img { display: block; width: 100%; height: 100%; object-fit: cover; }
.preview-cover > div { display: grid; height: 100%; place-items: center; color: var(--ink-3); font-size: 12px; }
.preview-description { margin: 24px 0; color: var(--ink-2); font-size: 14px; line-height: 2; overflow-wrap: anywhere; white-space: pre-wrap; }
.preview-items { display: grid; gap: 22px; margin: 26px 0 0; padding: 0; list-style: none; }
.preview-items > li { display: grid; grid-template-columns: 34px 130px minmax(0, 1fr); gap: 16px; padding-top: 20px; border-top: 1px solid var(--hair); }
.preview-items > li > span { color: var(--gold-deep); font-family: var(--serif); font-size: 20px; }
.preview-item-image { width: 130px; aspect-ratio: 1; overflow: hidden; background: var(--bg-deep); }
.preview-item-image img { width: 100%; height: 100%; object-fit: cover; }
.preview-item-image > div { display: grid; height: 100%; place-items: center; color: var(--ink-3); font-size: 10px; }
.preview-items h3 { margin: 2px 0 0; font-family: var(--serif); font-size: 20px; font-weight: 600; }
.preview-items a { color: inherit; text-decoration: none; }
.preview-items a:hover { color: var(--cinnabar); }
.preview-work-status { margin: 0 0 5px; color: #386853; font-size: 10px; }
.preview-author { margin: 5px 0 0; color: var(--ink-3); font-size: 11px; }
.preview-note { margin: 12px 0 0; color: var(--ink-2); font-size: 12px; line-height: 1.8; overflow-wrap: anywhere; white-space: pre-wrap; }
.preview-note strong { display: block; margin-bottom: 3px; color: var(--gold-deep); font-size: 10px; font-weight: 500; }

.mine-list { scroll-margin-top: 24px; margin-top: clamp(46px, 6vw, 72px); }
.mine-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--hair); }
.mine-heading > span { color: var(--ink-3); font-size: 12px; }
.collection-list { display: grid; gap: 22px; margin-top: 26px; }
.collection-card { display: grid; grid-template-columns: 220px minmax(0, 1fr); gap: clamp(20px, 3vw, 34px); padding-bottom: 24px; border-bottom: 1px solid var(--hair); }
.collection-cover { aspect-ratio: 4 / 3; overflow: hidden; background: var(--ink-deep); }
.collection-cover img { display: block; width: 100%; height: 100%; object-fit: cover; }
.collection-cover > div { display: grid; height: 100%; place-items: end start; padding: 18px; box-sizing: border-box; background: radial-gradient(circle at 90% 0%, rgba(176, 141, 87, 0.25), transparent 55%); color: var(--cream); font-family: var(--serif); letter-spacing: 0.12em; }
.collection-content { min-width: 0; }
.collection-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin: 0 0 9px; color: var(--ink-3); font-size: 11px; }
.collection-content h3 { margin: 0; font-family: var(--serif); font-size: clamp(23px, 2.4vw, 29px); font-weight: 600; }
.collection-description { display: -webkit-box; margin: 12px 0 0; overflow: hidden; color: var(--ink-3); font-size: 13px; line-height: 1.8; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.collection-description.muted { opacity: 0.7; }
.collection-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 18px; margin-top: 20px; }
.collection-actions button { padding: 4px 0; border: 0; border-bottom: 1px solid var(--hair); background: transparent; color: var(--ink-3); font-size: 12px; cursor: pointer; }
.collection-actions button.primary-action { border-bottom-color: var(--gold); color: var(--gold-deep); }
.collection-actions button.delete-action { margin-left: auto; color: var(--cinnabar); }
.collection-actions button:disabled { cursor: not-allowed; opacity: 0.45; }
.collection-actions a { color: var(--gold-deep); font-size: 12px; text-decoration: none; }
.pagination { display: flex; align-items: center; justify-content: center; gap: 20px; margin-top: 30px; color: var(--ink-3); font-size: 12px; }
.pagination button { padding: 5px 0; border: 0; border-bottom: 1px solid var(--hair); background: transparent; color: var(--ink-2); cursor: pointer; }
.pagination button:disabled { cursor: not-allowed; opacity: 0.4; }

@media (max-width: 900px) {
  .editor-layout { grid-template-columns: 1fr; }
  .publish-panel { border-top: 1px solid var(--hair); border-left: 0; }
  .collection-card { grid-template-columns: 180px minmax(0, 1fr); }
  .selected-title { flex-direction: column; }
}

@media (max-width: 640px) {
  .topbar, .topbar-actions, .items-heading { align-items: flex-start; flex-direction: column; }
  .topbar-actions { gap: 14px; }
  .editor, .private-preview { padding: 18px 14px; }
  .editor-heading, .preview-heading { flex-direction: column; }
  .editor-heading-actions, .preview-actions { justify-content: flex-start; }
  .selected-item { grid-template-columns: 28px 72px minmax(0, 1fr); gap: 10px; padding: 12px 10px; }
  .selected-image { width: 72px; }
  .selected-main { grid-column: 2 / -1; }
  .item-index { grid-row: 1; }
  .selected-image { grid-row: 1; }
  .selected-title { gap: 10px; }
  .move-actions { flex-wrap: wrap; }
  .collection-card { grid-template-columns: 1fr; }
  .collection-cover { aspect-ratio: 16 / 8; }
  .collection-actions button.delete-action { margin-left: 0; }
  .preview-items > li { grid-template-columns: 28px 82px minmax(0, 1fr); gap: 10px; }
  .preview-item-image { width: 82px; }
  .preview-items > li > div:last-child { grid-column: 2 / -1; }
  .preview-cover { aspect-ratio: 16 / 9; }
}

@media (prefers-reduced-motion: reduce) {
  .editor, .private-preview, .mine-list { scroll-behavior: auto; }
}
</style>
