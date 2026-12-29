<script setup lang="ts">
import { computed } from 'vue'
import type {
  OperationPlacement,
  PlacementPayload,
  PlacementPosition,
  PlacementTargetType,
} from '@/api/admin-operations'
import { formatDate } from './shared'

const props = defineProps<{
  placements: OperationPlacement[]
  position: PlacementPosition | ''
  formOpen: boolean
  editingId: number | null
  form: PlacementPayload
  acting: string
}>()

const emit = defineEmits<{
  (e: 'update:position', value: PlacementPosition | ''): void
  (e: 'update:formOpen', value: boolean): void
  (e: 'update:form', value: PlacementPayload): void
  (e: 'reload'): void
  (e: 'create'): void
  (e: 'edit', item: OperationPlacement): void
  (e: 'save'): void
  (e: 'toggle', item: OperationPlacement): void
  (e: 'remove', item: OperationPlacement): void
}>()

const positionText: Record<string, string> = {
  HOME_BANNER: '首页 Banner', HOME_RECOMMEND: '首页推荐', GALLERY_RECOMMEND: '展厅推荐', COMMUNITY_RECOMMEND: '社区推荐',
}
const targetText: Record<string, string> = { ARCHIVE: '档案', WORK: '作品', POST: '动态', COURSE: '课程', EXTERNAL: '外部链接', NONE: '不跳转' }

function patch(value: Partial<PlacementPayload>) {
  emit('update:form', { ...props.form, ...value })
}

const positionModel = computed({
  get: () => props.position,
  set: (value: PlacementPosition | '') => emit('update:position', value),
})
const formOpenModel = computed({
  get: () => props.formOpen,
  set: (value: boolean) => emit('update:formOpen', value),
})
const placementPosition = computed({
  get: () => props.form.position,
  set: (value: PlacementPosition) => patch({ position: value }),
})
const title = computed({
  get: () => props.form.title,
  set: (value: string) => patch({ title: value }),
})
const subtitle = computed({
  get: () => props.form.subtitle,
  set: (value: string) => patch({ subtitle: value }),
})
const imageUrl = computed({
  get: () => props.form.imageUrl,
  set: (value: string) => patch({ imageUrl: value }),
})
const targetType = computed({
  get: () => props.form.targetType,
  set: (value: PlacementTargetType) => patch({ targetType: value }),
})
const targetId = computed({
  get: () => props.form.targetId,
  set: (value: number | null) => patch({ targetId: value }),
})
const linkUrl = computed({
  get: () => props.form.linkUrl,
  set: (value: string) => patch({ linkUrl: value }),
})
const sort = computed({
  get: () => props.form.sort,
  set: (value: number) => patch({ sort: value }),
})
const startAt = computed({
  get: () => props.form.startAt,
  set: (value: string | null) => patch({ startAt: value }),
})
const endAt = computed({
  get: () => props.form.endAt,
  set: (value: string | null) => patch({ endAt: value }),
})
const enabled = computed({
  get: () => props.form.enabled,
  set: (value: boolean) => patch({ enabled: value }),
})
</script>

<template>
  <div class="toolbar"><select v-model="positionModel" @change="emit('reload')"><option value="">全部位置</option><option value="HOME_BANNER">首页 Banner</option><option value="HOME_RECOMMEND">首页推荐</option><option value="GALLERY_RECOMMEND">展厅推荐</option><option value="COMMUNITY_RECOMMEND">社区推荐</option></select><button class="cy-btn-solid" @click="emit('create')">新建推荐位</button></div>
  <section v-if="formOpenModel" class="cy-card edit-form"><h3>{{ editingId ? '编辑推荐位' : '新建推荐位' }}</h3>
    <div class="form-grid"><label>运营位置<select v-model="placementPosition"><option value="HOME_BANNER">首页 Banner</option><option value="HOME_RECOMMEND">首页推荐</option><option value="GALLERY_RECOMMEND">展厅推荐</option><option value="COMMUNITY_RECOMMEND">社区推荐</option></select></label><label>标题<input v-model="title" maxlength="100" /></label><label class="wide">副标题<input v-model="subtitle" maxlength="255" /></label><label class="wide">图片地址<input v-model="imageUrl" placeholder="https://… 或 /api/files/…" /></label><label>跳转类型<select v-model="targetType"><option v-for="(label, key) in targetText" :key="key" :value="key">{{ label }}</option></select></label><label v-if="!['NONE', 'EXTERNAL'].includes(targetType)">内容 ID<input v-model.number="targetId" type="number" min="1" /></label><label v-if="targetType === 'EXTERNAL'" class="wide">外部链接<input v-model="linkUrl" /></label><label>排序<input v-model.number="sort" type="number" /></label><label>开始时间<input v-model="startAt" type="datetime-local" /></label><label>结束时间<input v-model="endAt" type="datetime-local" /></label><label class="check"><input v-model="enabled" type="checkbox" />启用</label></div>
    <div class="form-actions"><button class="cy-btn" @click="formOpenModel = false">取消</button><button class="cy-btn-solid" :disabled="acting === 'placement-save'" @click="emit('save')">保存</button></div>
  </section>
  <div v-if="!placements.length" class="cy-card state">当前位置暂无推荐位。</div>
  <div v-else class="record-list"><article v-for="item in placements" :key="item.id" class="cy-card record"><img v-if="item.imageUrl" class="thumb wide-thumb" :src="item.imageUrl" :alt="item.title" /><div v-else class="thumb wide-thumb fallback">运营位</div><div class="record-main"><h3>{{ item.title }} <span>{{ positionText[item.position] }}</span></h3><p>{{ item.subtitle || '无副标题' }}</p><p>{{ targetText[item.targetType] }}<template v-if="item.targetId"> · ID {{ item.targetId }}</template> · 排序 {{ item.sort }}</p><p>有效期：{{ formatDate(item.startAt) }} 至 {{ formatDate(item.endAt) }}</p></div><span class="badge" :class="item.enabled === 1 ? 'active' : 'inactive'">{{ item.enabled === 1 ? '启用' : '停用' }}</span><div class="actions"><button class="cy-btn" @click="emit('edit', item)">编辑</button><button class="cy-btn" @click="emit('toggle', item)">{{ item.enabled === 1 ? '停用' : '启用' }}</button><button class="cy-btn danger" @click="emit('remove', item)">删除</button></div></article></div>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.filters, .toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 13px; }
select, input, textarea { box-sizing: border-box; border: 1px solid var(--line); background: #fff; color: var(--ink); border-radius: 0; font: inherit; }
select, input { min-height: 34px; padding: 5px 9px; }
textarea { width: 100%; padding: 9px; resize: vertical; }
select:focus, input:focus, textarea:focus { outline: 1px solid var(--dai); border-color: var(--dai); }
.record-list { display: flex; flex-direction: column; gap: 10px; }
.record { display: flex; align-items: center; gap: 14px; padding: 13px 15px; }
.record-main { flex: 1; min-width: 160px; }
.record-main h3 { margin: 0 0 5px; font-size: 15px; }
.record-main h3 span { margin-left: 8px; color: var(--dai-soft); font-size: 12px; font-weight: 400; }
.record-main p { margin: 2px 0; color: var(--dai-soft); font-size: 12px; line-height: 1.6; overflow-wrap: anywhere; }
.thumb { width: 68px; height: 68px; flex: 0 0 auto; object-fit: cover; border: 1px solid var(--line); }
.wide-thumb { width: 108px; }
.fallback { display: grid; place-items: center; background: #eee8dc; color: var(--dai-soft); font-size: 12px; }
.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 12px; white-space: nowrap; }
.badge.active, .badge.approved, .badge.published, .badge.success { border-color: var(--dai); color: var(--dai); }
.badge.pending, .badge.running { border-color: #b78945; color: #967038; }
.badge.inactive, .badge.rejected, .badge.failed, .badge.hidden { border-color: var(--cinnabar); color: var(--cinnabar); }
.actions { display: flex; gap: 7px; align-items: center; flex-wrap: wrap; }
.actions .cy-btn, .actions .cy-btn-solid { min-height: 32px; padding: 5px 11px; font-size: 12px; cursor: pointer; }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.edit-form { padding: 18px; margin-bottom: 14px; }
.edit-form h3 { margin: 0 0 10px; font-family: var(--serif); font-size: 17px; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 13px 16px; }
.form-grid label { display: flex; flex-direction: column; gap: 6px; color: var(--dai-soft); font-size: 12px; }
.form-grid .wide { grid-column: 1 / -1; }
.form-grid .check { flex-direction: row; align-items: center; align-self: end; min-height: 34px; }
.form-grid .check input { min-height: auto; }
.form-actions { display: flex; justify-content: flex-end; gap: 9px; margin-top: 16px; }
.form-actions button { cursor: pointer; }
@media (max-width: 1100px) {
  .record { align-items: flex-start; flex-wrap: wrap; }
  .record-main { min-width: 240px; }
}
@media (max-width: 800px) {
  .form-grid { grid-template-columns: 1fr; }
  .form-grid .wide { grid-column: auto; }
}
</style>
