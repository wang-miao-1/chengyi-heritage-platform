<script setup lang="ts">
import { computed } from 'vue'
import type { ArchiveTag, TagPayload } from '@/api/admin-content'
import { formatDate, totalPages } from './shared'

const props = defineProps<{
  tags: ArchiveTag[]
  page: number
  total: number
  keyword: string
  formOpen: boolean
  editingId: number | null
  form: TagPayload
  acting: string
}>()

const emit = defineEmits<{
  (e: 'update:keyword', value: string): void
  (e: 'update:formOpen', value: boolean): void
  (e: 'update:form', value: TagPayload): void
  (e: 'query'): void
  (e: 'create'): void
  (e: 'edit', item: ArchiveTag): void
  (e: 'save'): void
  (e: 'toggle', item: ArchiveTag): void
  (e: 'remove', item: ArchiveTag): void
  (e: 'page', next: number): void
}>()

function patch(value: Partial<TagPayload>) {
  emit('update:form', { ...props.form, ...value })
}

const keywordModel = computed({
  get: () => props.keyword,
  set: (value: string) => emit('update:keyword', value),
})
const formOpenModel = computed({
  get: () => props.formOpen,
  set: (value: boolean) => emit('update:formOpen', value),
})
const name = computed({
  get: () => props.form.name,
  set: (value: string) => patch({ name: value }),
})
const sort = computed({
  get: () => props.form.sort,
  set: (value: number) => patch({ sort: value }),
})
const enabled = computed({
  get: () => props.form.enabled,
  set: (value: boolean) => patch({ enabled: value }),
})
</script>

<template>
  <div class="toolbar">
    <input v-model="keywordModel" maxlength="30" placeholder="搜索标签名称" @keyup.enter="emit('query')" />
    <div class="actions"><button class="cy-btn" type="button" @click="emit('query')">查询</button><button class="cy-btn-solid" type="button" @click="emit('create')">新建标签</button></div>
  </div>
  <section v-if="formOpenModel" class="cy-card edit-form">
    <h3>{{ editingId ? '重命名标签' : '新建标签' }}</h3>
    <div class="form-grid"><label>标签名称<input v-model="name" maxlength="30" placeholder="1～30 个字符" /></label><label>排序<input v-model.number="sort" type="number" /></label><label class="check"><input v-model="enabled" type="checkbox" />启用</label></div>
    <div class="form-actions"><button class="cy-btn" type="button" @click="formOpenModel = false">取消</button><button class="cy-btn-solid" type="button" :disabled="acting === 'tag-save'" @click="emit('save')">保存</button></div>
  </section>
  <div v-if="!tags.length" class="cy-card state">当前筛选下没有标签。</div>
  <div v-else class="cy-card table-wrap"><table><thead><tr><th>标签名称</th><th>排序</th><th>状态</th><th>创建时间</th><th>操作</th></tr></thead><tbody><tr v-for="item in tags" :key="item.id"><td><strong>{{ item.name }}</strong><small>ID {{ item.id }}</small></td><td>{{ item.sort }}</td><td><span class="badge" :class="item.enabled ? 'active' : 'inactive'">{{ item.enabled ? '启用' : '停用' }}</span></td><td>{{ formatDate(item.createdAt) }}</td><td><div class="actions"><button class="cy-btn" type="button" @click="emit('edit', item)">重命名</button><button class="cy-btn" type="button" :disabled="acting === `tag-${item.id}`" @click="emit('toggle', item)">{{ item.enabled ? '停用' : '启用' }}</button><button class="cy-btn danger" type="button" :disabled="acting === `tag-${item.id}`" @click="emit('remove', item)">删除</button></div></td></tr></tbody></table></div>
  <nav class="pager"><button class="cy-btn" :disabled="page <= 1" @click="emit('page', page - 1)">上一页</button><span>{{ page }} / {{ totalPages(total) }} · 共 {{ total }} 条</span><button class="cy-btn" :disabled="page >= totalPages(total)" @click="emit('page', page + 1)">下一页</button></nav>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.filters, .toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 13px; }
.table-wrap { overflow-x: auto; padding: 0; }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th { padding: 13px 14px; background: #f1eee7; color: var(--dai-soft); text-align: left; font-weight: 500; white-space: nowrap; }
td { padding: 13px 14px; border-top: 1px solid var(--line); vertical-align: middle; }
td strong { display: block; }
td small { display: block; margin-top: 4px; color: var(--dai-soft); }
select, input, textarea { box-sizing: border-box; border: 1px solid var(--line); background: #fff; color: var(--ink); border-radius: 0; font: inherit; }
select, input { min-height: 34px; padding: 5px 9px; }
textarea { width: 100%; padding: 9px; resize: vertical; }
select:focus, input:focus, textarea:focus { outline: 1px solid var(--dai); border-color: var(--dai); }
.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 12px; white-space: nowrap; }
.badge.active, .badge.approved, .badge.published, .badge.success { border-color: var(--dai); color: var(--dai); }
.badge.pending, .badge.running { border-color: #b78945; color: #967038; }
.badge.inactive, .badge.rejected, .badge.failed, .badge.hidden { border-color: var(--cinnabar); color: var(--cinnabar); }
.actions { display: flex; gap: 7px; align-items: center; flex-wrap: wrap; }
.actions .cy-btn, .actions .cy-btn-solid { min-height: 32px; padding: 5px 11px; font-size: 12px; cursor: pointer; }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.pager { display: flex; align-items: center; justify-content: center; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }
.pager .cy-btn { cursor: pointer; }
.pager button:disabled { opacity: .4; cursor: not-allowed; }
.edit-form { padding: 18px; margin-bottom: 14px; }
.edit-form h3 { margin: 0 0 10px; font-family: var(--serif); font-size: 17px; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 13px 16px; }
.form-grid label { display: flex; flex-direction: column; gap: 6px; color: var(--dai-soft); font-size: 12px; }
.form-grid .wide { grid-column: 1 / -1; }
.form-grid .check { flex-direction: row; align-items: center; align-self: end; min-height: 34px; }
.form-grid .check input { min-height: auto; }
.form-actions { display: flex; justify-content: flex-end; gap: 9px; margin-top: 16px; }
.form-actions button { cursor: pointer; }
@media (max-width: 800px) {
  .form-grid { grid-template-columns: 1fr; }
  .form-grid .wide { grid-column: auto; }
}
</style>
