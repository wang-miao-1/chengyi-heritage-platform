<script setup lang="ts">
import { computed } from 'vue'
import type { OperationConfig, OperationConfigPayload } from '@/api/admin-operations'
import { formatDate } from './shared'

const props = defineProps<{
  configs: OperationConfig[]
  formOpen: boolean
  editingId: number | null
  form: OperationConfigPayload
  acting: string
}>()

const emit = defineEmits<{
  (e: 'update:formOpen', value: boolean): void
  (e: 'update:form', value: OperationConfigPayload): void
  (e: 'create'): void
  (e: 'edit', item: OperationConfig): void
  (e: 'save'): void
  (e: 'remove', item: OperationConfig): void
}>()

function patch(value: Partial<OperationConfigPayload>) {
  emit('update:form', { ...props.form, ...value })
}

const formOpenModel = computed({
  get: () => props.formOpen,
  set: (value: boolean) => emit('update:formOpen', value),
})
const key = computed({
  get: () => props.form.key,
  set: (value: string) => patch({ key: value }),
})
const description = computed({
  get: () => props.form.description,
  set: (value: string) => patch({ description: value }),
})
const value = computed({
  get: () => props.form.value,
  set: (value: string) => patch({ value }),
})
const isPublic = computed({
  get: () => props.form.isPublic,
  set: (value: boolean) => patch({ isPublic: value }),
})
</script>

<template>
  <div class="toolbar"><button class="cy-btn-solid" @click="emit('create')">新建运营配置</button></div>
  <section v-if="formOpenModel" class="cy-card edit-form"><h3>{{ editingId ? '编辑配置' : '新建配置' }}</h3><div class="form-grid"><label>配置键<input v-model="key" maxlength="80" placeholder="site.notice" /></label><label>配置说明<input v-model="description" maxlength="255" /></label><label class="wide">配置值<textarea v-model="value" rows="4" maxlength="10000" /></label><label class="check"><input v-model="isPublic" type="checkbox" />允许公开读取</label></div><div class="form-actions"><button class="cy-btn" @click="formOpenModel = false">取消</button><button class="cy-btn-solid" :disabled="acting === 'config-save'" @click="emit('save')">保存</button></div></section>
  <div v-if="!configs.length" class="cy-card state">暂无运营配置。</div>
  <div v-else class="cy-card table-wrap"><table><thead><tr><th>配置键</th><th>配置值</th><th>说明</th><th>公开</th><th>更新时间</th><th>操作</th></tr></thead><tbody><tr v-for="item in configs" :key="item.id"><td><strong>{{ item.configKey }}</strong></td><td><span class="config-value">{{ item.configValue || '—' }}</span></td><td>{{ item.description || '—' }}</td><td><span class="badge" :class="item.isPublic === 1 ? 'active' : 'inactive'">{{ item.isPublic === 1 ? '公开' : '私有' }}</span></td><td>{{ formatDate(item.updatedAt || item.createdAt) }}</td><td><div class="actions"><button class="cy-btn" @click="emit('edit', item)">编辑</button><button class="cy-btn danger" @click="emit('remove', item)">删除</button></div></td></tr></tbody></table></div>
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
.config-value { display: block; max-width: 280px; max-height: 72px; overflow: auto; white-space: pre-wrap; overflow-wrap: anywhere; }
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
