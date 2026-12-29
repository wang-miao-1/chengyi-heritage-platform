<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  createArchive,
  deleteArchive,
  fetchArchive,
  fetchArchiveCategories,
  fetchArchiveTags,
  fetchMyArchives,
  submitArchive,
  updateArchive,
  type Archive,
  type ArchiveCategory,
  type ArchivePayload,
} from '@/api/archive'
import { uploadFile } from '@/api/work'
import { fetchCraftTypes } from '@/api/category'
import { confirmDialog } from '@/composables/useConfirm'

const archives = ref<Archive[]>([])
const categories = ref<ArchiveCategory[]>([])
const tags = ref<string[]>([])
const loading = ref(true)
const detailLoading = ref(false)
const saving = ref(false)
const actingId = ref<number | null>(null)
const uploading = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const editorOpen = ref(false)
const editingId = ref<number | null>(null)
const status = ref('')
const page = ref(1)
const total = ref(0)
const PAGE_SIZE = 12

function emptyStep(seq: number): NonNullable<Archive['steps']>[number] {
  return { seq, title: '', content: '', startSeconds: null, endSeconds: null, mediaFileId: null, mediaUrl: '' }
}

function emptyForm(): ArchivePayload {
  return {
    name: '', craftType: '', categoryId: 0, intro: '', richContent: '', history: '',
    toolsMaterial: '', region: '', heritageLevel: '', coverUrl: '', coverVideoUrl: '',
    galleryUrls: [], videoClips: [], tags: [], steps: [emptyStep(1)],
  }
}

const form = ref<ArchivePayload>(emptyForm())
const craftTypes = ref<string[]>([])
// 选项来自后台分类；编辑历史档案时保留其已有类型，避免出现空白选项
const craftTypeOptions = computed(() => {
  const list = [...craftTypes.value]
  const current = form.value.craftType
  if (current && !list.includes(current)) list.unshift(current)
  return list
})
const statusText: Record<string, string> = { DRAFT: '草稿', PENDING: '审核中', PUBLISHED: '已发布', REJECTED: '已驳回' }
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const categoryOptions = computed(() => {
  const result: { id: number; name: string }[] = []
  const visit = (items: ArchiveCategory[], prefix: string) => items.forEach(item => {
    result.push({ id: item.id, name: `${prefix}${item.name}` })
    visit(item.children ?? [], `${prefix}　`)
  })
  visit(categories.value, '')
  return result
})
const tagOptions = computed(() => Array.from(new Set([...tags.value, ...form.value.tags])))

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    const [result, categoryTree, tagList] = await Promise.all([
      fetchMyArchives({ status: status.value || undefined, page: page.value, size: PAGE_SIZE }),
      fetchArchiveCategories(),
      fetchArchiveTags(),
    ])
    archives.value = result.records
    total.value = result.total
    categories.value = categoryTree
    tags.value = tagList.map(tag => tag.name)
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.value = emptyForm()
  form.value.craftType = craftTypes.value[0] ?? ''
  form.value.categoryId = categoryOptions.value[0]?.id ?? 0
  errorMsg.value = ''
  successMsg.value = ''
  editorOpen.value = true
}

async function openEdit(id: number) {
  detailLoading.value = true
  errorMsg.value = ''
  try {
    const archive = await fetchArchive(id)
    editingId.value = id
    form.value = {
      name: archive.name,
      craftType: archive.craftType,
      categoryId: archive.categoryId ?? 0,
      intro: archive.intro ?? '',
      richContent: archive.richContent ?? '',
      history: archive.history ?? '',
      toolsMaterial: archive.toolsMaterial ?? '',
      region: archive.region ?? '',
      heritageLevel: archive.heritageLevel ?? '',
      coverUrl: archive.coverUrl ?? '',
      coverVideoUrl: archive.coverVideoUrl ?? '',
      galleryUrls: [...(archive.galleryUrls ?? [])],
      videoClips: (archive.videoClips ?? []).map(clip => ({ ...clip })),
      tags: [...(archive.tags ?? [])],
      masterId: archive.masterId ?? undefined,
      steps: archive.steps?.length ? archive.steps.map(step => ({ ...step })) : [emptyStep(1)],
    }
    editorOpen.value = true
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    detailLoading.value = false
  }
}

function payload(): ArchivePayload {
  return {
    ...form.value,
    name: form.value.name.trim(),
    craftType: form.value.craftType.trim(),
    intro: form.value.intro.trim(),
    coverUrl: form.value.coverUrl?.trim() || undefined,
    coverVideoUrl: form.value.coverVideoUrl?.trim() || undefined,
    galleryUrls: form.value.galleryUrls.map(url => url.trim()).filter(Boolean),
    tags: form.value.tags.map(tag => tag.trim()).filter(Boolean),
    videoClips: form.value.videoClips.map((clip, index) => ({
      ...clip,
      title: clip.title.trim(),
      url: clip.url.trim(),
      sort: index,
    })),
    steps: form.value.steps.map((step, index) => ({
      ...step,
      seq: index + 1,
      title: step.title.trim(),
      content: step.content?.trim() || '',
      mediaUrl: step.mediaUrl?.trim() || null,
    })),
  }
}

function validate(value: ArchivePayload) {
  if (!value.name || !value.craftType || !value.categoryId || !value.intro) return '请完整填写名称、技艺类型、分类和简介'
  if (!value.steps.length || value.steps.some(step => !step.title)) return '每道工序都必须填写标题'
  if (value.videoClips.some(clip => !clip.title || !clip.url)) return '每个视频切片都必须填写标题和视频地址'
  if (value.steps.some(step => step.startSeconds != null && step.endSeconds != null && step.endSeconds < step.startSeconds)) return '工序结束时间不能早于开始时间'
  if (value.videoClips.some(clip => clip.startSeconds != null && clip.endSeconds != null && clip.endSeconds < clip.startSeconds)) return '切片结束时间不能早于开始时间'
  return ''
}

async function save(submit = false) {
  if (saving.value || uploading.value) return
  const value = payload()
  const validation = validate(value)
  if (validation) {
    errorMsg.value = validation
    return
  }
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    const saved = editingId.value
      ? await updateArchive(editingId.value, value)
      : await createArchive(value)
    editingId.value = saved.id
    if (submit) await submitArchive(saved.id)
    successMsg.value = submit ? '档案已保存并提交审核' : '档案草稿已保存'
    editorOpen.value = false
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    saving.value = false
  }
}

async function submit(id: number) {
  if (actingId.value !== null) return
  actingId.value = id
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await submitArchive(id)
    successMsg.value = '档案已提交审核'
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    actingId.value = null
  }
}

async function remove(archive: Archive) {
  if (actingId.value !== null || !(await confirmDialog({ title: '删除档案', message: `确定删除档案“${archive.name}”吗？`, confirmText: '删除' }))) return
  actingId.value = archive.id
  errorMsg.value = ''
  try {
    await deleteArchive(archive.id)
    if (archives.value.length === 1 && page.value > 1) page.value -= 1
    successMsg.value = '档案已删除'
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    actingId.value = null
  }
}

async function uploadImages(event: Event, target: 'cover' | 'gallery' | 'step', stepIndex?: number) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  if (!files.length) return
  if (target === 'gallery' && form.value.galleryUrls.length + files.length > 30) {
    errorMsg.value = '图集最多 30 张图片'
    return
  }
  if (files.some(file => !/^image\/(jpeg|png|webp)$/.test(file.type) || file.size > 10 * 1024 * 1024)) {
    errorMsg.value = '图片仅支持 JPG / PNG / WebP，单张不能超过 10MB'
    return
  }
  uploading.value = true
  errorMsg.value = ''
  try {
    const uploaded = await Promise.all(files.map(file => uploadFile(file)))
    if (target === 'cover') form.value.coverUrl = uploaded[0].url
    if (target === 'gallery') form.value.galleryUrls.push(...uploaded.map(file => file.url))
    if (target === 'step' && stepIndex != null) {
      form.value.steps[stepIndex].mediaUrl = uploaded[0].url
      form.value.steps[stepIndex].mediaFileId = uploaded[0].id
    }
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    uploading.value = false
  }
}

function addClip() {
  if (form.value.videoClips.length >= 20) {
    errorMsg.value = '视频切片最多 20 个'
    return
  }
  form.value.videoClips.push({ title: '', url: '', startSeconds: null, endSeconds: null, sort: form.value.videoClips.length })
}

function addStep() {
  if (form.value.steps.length >= 100) {
    errorMsg.value = '工序最多 100 个'
    return
  }
  form.value.steps.push(emptyStep(form.value.steps.length + 1))
}

function moveStep(index: number, offset: number) {
  const target = index + offset
  if (target < 0 || target >= form.value.steps.length) return
  const [step] = form.value.steps.splice(index, 1)
  form.value.steps.splice(target, 0, step)
  form.value.steps.forEach((item, itemIndex) => { item.seq = itemIndex + 1 })
}

watch(status, () => { page.value = 1; void load() })
watch(page, () => { void load() })
async function loadCraftTypes() {
  try {
    craftTypes.value = await fetchCraftTypes()
  } catch {
    craftTypes.value = []
  }
  if (!form.value.craftType && craftTypes.value.length) {
    form.value.craftType = craftTypes.value[0]
  }
}

onMounted(() => {
  void load()
  void loadCraftTypes()
})
</script>

<template>
  <div class="archive-manager">
    <div class="toolbar">
      <div>
        <h3>非遗数字档案</h3>
        <p>维护档案正文、图集、视频切片与完整工序，保存后可提交管理员审核。</p>
      </div>
      <button class="cy-btn-solid" @click="openCreate">新建档案</button>
    </div>

    <div class="list-filter">
      <select v-model="status" aria-label="按档案状态筛选">
        <option value="">全部状态</option>
        <option value="DRAFT">草稿</option>
        <option value="PENDING">审核中</option>
        <option value="PUBLISHED">已发布</option>
        <option value="REJECTED">已驳回</option>
      </select>
      <span>共 {{ total }} 份档案</span>
    </div>

    <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
    <p v-if="successMsg" class="message success">{{ successMsg }}</p>
    <div v-if="loading" class="empty">档案加载中…</div>
    <div v-else-if="!archives.length" class="empty">暂无档案，点击“新建档案”开始录入。</div>
    <div v-else class="archive-list">
      <article v-for="archive in archives" :key="archive.id">
        <div class="archive-info">
          <div><span class="status" :class="archive.status.toLowerCase()">{{ statusText[archive.status] }}</span><strong>{{ archive.name }}</strong></div>
          <p>{{ archive.craftType }} · {{ archive.categoryName || '未分类' }} · {{ archive.region || '地区未填写' }}</p>
          <p v-if="archive.reviewRemark" class="remark">审核意见：{{ archive.reviewRemark }}</p>
        </div>
        <div class="row-actions">
          <RouterLink class="cy-btn" :to="`/archives/${archive.id}`">预览</RouterLink>
          <button class="cy-btn" :disabled="archive.status === 'PENDING' || detailLoading || actingId !== null" @click="openEdit(archive.id)">编辑</button>
          <button v-if="archive.status === 'DRAFT' || archive.status === 'REJECTED'" class="cy-btn" :disabled="actingId !== null" @click="submit(archive.id)">{{ actingId === archive.id ? '提审中…' : '提审' }}</button>
          <button class="cy-btn danger" :disabled="actingId !== null" @click="remove(archive)">{{ actingId === archive.id ? '处理中…' : '删除' }}</button>
        </div>
      </article>
    </div>
    <nav v-if="totalPages > 1" class="pagination">
      <button class="cy-btn" :disabled="page <= 1" @click="page -= 1">上一页</button>
      <span>{{ page }} / {{ totalPages }}</span>
      <button class="cy-btn" :disabled="page >= totalPages" @click="page += 1">下一页</button>
    </nav>

    <section v-if="editorOpen" class="editor">
      <div class="editor-head">
        <div><h3>{{ editingId ? '编辑档案' : '新建档案' }}</h3><p>带 * 为必填项；传承人保存修改后会重新进入草稿状态。</p></div>
        <button class="cy-btn" @click="editorOpen = false">收起</button>
      </div>

      <div class="form-grid">
        <label>档案名称 *<input v-model="form.name" maxlength="100" /></label>
        <label>技艺类型 *<select v-model="form.craftType"><option v-for="item in craftTypeOptions" :key="item">{{ item }}</option></select></label>
        <label>所属分类 *<select v-model.number="form.categoryId"><option :value="0" disabled>请选择分类</option><option v-for="item in categoryOptions" :key="item.id" :value="item.id">{{ item.name }}</option></select></label>
        <label>所在地区<input v-model="form.region" maxlength="100" /></label>
        <label>非遗级别<input v-model="form.heritageLevel" maxlength="50" placeholder="国家级 / 省级 / 市级…" /></label>
        <label>封面视频地址<input v-model="form.coverVideoUrl" maxlength="512" placeholder="https://… 或 /api/files/…" /></label>
      </div>
      <label>档案简介 *<textarea v-model="form.intro" rows="4" maxlength="5000" /></label>
      <label>富文本正文<textarea v-model="form.richContent" rows="8" maxlength="50000" placeholder="支持安全的 HTML，例如 <h2>、<p>、<strong>、<ul>、<img>；脚本和事件属性会被拒绝。" /></label>
      <div class="form-grid">
        <label>历史脉络<textarea v-model="form.history" rows="5" maxlength="30000" /></label>
        <label>工具与材料<textarea v-model="form.toolsMaterial" rows="5" maxlength="10000" /></label>
      </div>

      <fieldset>
        <legend>封面与图集</legend>
        <label>封面地址<input v-model="form.coverUrl" maxlength="512" placeholder="上传后自动填写，也可输入站外 HTTP(S) 地址" /></label>
        <div class="upload-actions">
          <label class="cy-btn upload">上传封面<input type="file" accept="image/jpeg,image/png,image/webp" hidden :disabled="uploading" @change="uploadImages($event, 'cover')" /></label>
          <label class="cy-btn upload">添加图集<input type="file" accept="image/jpeg,image/png,image/webp" multiple hidden :disabled="uploading" @change="uploadImages($event, 'gallery')" /></label>
          <span v-if="uploading">图片上传中…</span>
        </div>
        <div v-for="(url, index) in form.galleryUrls" :key="`${url}-${index}`" class="repeat-row">
          <input v-model="form.galleryUrls[index]" maxlength="512" aria-label="图集图片地址" />
          <button class="cy-btn danger" @click="form.galleryUrls.splice(index, 1)">移除</button>
        </div>
      </fieldset>

      <fieldset>
        <legend>档案标签（最多 20 个）</legend>
        <div v-if="tagOptions.length" class="tag-options">
          <label v-for="tag in tagOptions" :key="tag"><input v-model="form.tags" type="checkbox" :value="tag" />{{ tag }}<small v-if="!tags.includes(tag)">（历史标签）</small></label>
        </div>
        <p v-else class="hint">暂无启用标签，可先保存无标签档案。</p>
      </fieldset>

      <fieldset>
        <legend>视频切片</legend>
        <div v-for="(clip, index) in form.videoClips" :key="index" class="repeat-card">
          <div class="repeat-head"><strong>切片 {{ index + 1 }}</strong><button class="cy-btn danger" @click="form.videoClips.splice(index, 1)">删除</button></div>
          <div class="form-grid">
            <label>切片标题<input v-model="clip.title" maxlength="100" /></label>
            <label>视频地址<input v-model="clip.url" maxlength="512" /></label>
            <label>开始秒数<input v-model.number="clip.startSeconds" type="number" min="0" max="86400" /></label>
            <label>结束秒数<input v-model.number="clip.endSeconds" type="number" min="0" max="86400" /></label>
          </div>
        </div>
        <button class="cy-btn" @click="addClip">添加视频切片</button>
      </fieldset>

      <fieldset>
        <legend>完整工序（至少一道）</legend>
        <div v-for="(step, index) in form.steps" :key="index" class="repeat-card">
          <div class="repeat-head"><strong>工序 {{ index + 1 }}</strong><div class="row-actions"><button class="cy-btn" :disabled="index === 0" @click="moveStep(index, -1)">上移</button><button class="cy-btn" :disabled="index === form.steps.length - 1" @click="moveStep(index, 1)">下移</button><button class="cy-btn danger" :disabled="form.steps.length === 1" @click="form.steps.splice(index, 1)">删除</button></div></div>
          <div class="form-grid">
            <label>工序标题<input v-model="step.title" maxlength="100" /></label>
            <label>媒体地址<input v-model="step.mediaUrl" maxlength="512" /></label>
            <label>开始秒数<input v-model.number="step.startSeconds" type="number" min="0" max="86400" /></label>
            <label>结束秒数<input v-model.number="step.endSeconds" type="number" min="0" max="86400" /></label>
          </div>
          <label>工序说明<textarea v-model="step.content" rows="3" maxlength="10000" /></label>
          <label class="cy-btn upload">上传工序图片<input type="file" accept="image/jpeg,image/png,image/webp" hidden :disabled="uploading" @change="uploadImages($event, 'step', index)" /></label>
        </div>
        <button class="cy-btn" @click="addStep">添加工序</button>
      </fieldset>

      <div class="save-actions">
        <button class="cy-btn" :disabled="saving || uploading" @click="save(false)">{{ saving ? '保存中…' : '保存草稿' }}</button>
        <button class="cy-btn-solid" :disabled="saving || uploading" @click="save(true)">保存并提交审核</button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.archive-manager { display: grid; gap: 18px; }
.toolbar, .editor-head, .repeat-head, .save-actions, .upload-actions, .list-filter, .pagination { display: flex; align-items: center; justify-content: space-between; gap: 14px; }
.toolbar h3, .editor-head h3 { margin: 0 0 6px; font-family: var(--serif); font-size: 20px; }
.toolbar p, .editor-head p, .hint { margin: 0; color: var(--dai-soft); font-size: 12px; }
.toolbar > button, .save-actions > button { min-height: 40px; padding: 0 20px; border: 0; cursor: pointer; }
.list-filter { justify-content: flex-start; color: var(--dai-soft); font-size: 12px; }
.list-filter select { width: 160px; }
.archive-list { border-top: 1px solid var(--line); }
.archive-list article { display: flex; align-items: center; justify-content: space-between; gap: 20px; padding: 16px 0; border-bottom: 1px solid var(--line); }
.archive-info { min-width: 0; }
.archive-info > div { display: flex; align-items: center; gap: 10px; }
.archive-info strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.archive-info p { margin: 6px 0 0; color: var(--dai-soft); font-size: 12px; }
.archive-info .remark { color: var(--cinnabar); }
.status { flex: none; padding: 2px 7px; background: #eee; font-size: 11px; }
.status.published { background: #e4efec; color: #286b55; }
.status.pending { background: #f5ecd8; color: #8c6720; }
.status.rejected { background: #fbeaea; color: var(--cinnabar); }
.row-actions { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.row-actions .cy-btn, .editor .cy-btn { min-height: 32px; padding: 5px 10px; cursor: pointer; }
.cy-btn { text-decoration: none; }
.danger { color: var(--cinnabar) !important; }
button:disabled { opacity: .45; cursor: not-allowed !important; }
.message { margin: 0; padding: 11px 14px; font-size: 13px; }
.error { background: #fbeaea; color: var(--cinnabar); }
.success { background: #eef3f4; color: var(--dai); }
.empty { padding: 40px 0; color: var(--dai-soft); text-align: center; }
.editor { display: grid; gap: 18px; padding: 24px; border: 1px solid var(--line); background: rgba(255,255,255,.45); }
.editor label { display: block; color: var(--dai-soft); font-size: 12px; }
input, select, textarea { display: block; width: 100%; margin-top: 6px; padding: 9px 11px; border: 1px solid var(--line); background: #fff; box-sizing: border-box; font: inherit; font-size: 13px; color: var(--ink); }
textarea { resize: vertical; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
fieldset { display: grid; gap: 13px; min-width: 0; margin: 0; padding: 18px; border: 1px solid var(--line); }
legend { padding: 0 8px; font-family: var(--serif); font-size: 16px; }
.upload-actions { justify-content: flex-start; }
.upload { display: inline-flex !important; align-items: center; width: auto; cursor: pointer; }
.repeat-row { display: grid; grid-template-columns: 1fr auto; align-items: end; gap: 10px; }
.repeat-card { display: grid; gap: 13px; padding: 15px; background: rgba(255,255,255,.65); }
.tag-options { display: flex; gap: 10px 18px; flex-wrap: wrap; }
.tag-options label { display: flex; align-items: center; gap: 5px; }
.tag-options input { width: auto; margin: 0; }
.tag-options small { color: var(--cinnabar); }
.save-actions { justify-content: flex-end; position: sticky; bottom: 0; padding: 12px; background: rgba(255,255,255,.95); }
.pagination { justify-content: center; }
@media (max-width: 800px) {
  .form-grid { grid-template-columns: 1fr; }
  .archive-list article, .toolbar, .editor-head { align-items: flex-start; flex-direction: column; }
  .archive-list article .row-actions { width: 100%; }
  .editor { padding: 16px; }
}
</style>
