<script setup lang="ts">
import axios from 'axios'
import { onMounted, ref } from 'vue'
import { createSlot, deleteSlot, fetchMySlots, updateSlot, type BookingSlot, type SlotPayload } from '@/api/master'
import { confirmDialog } from '@/composables/useConfirm'

const slots = ref<BookingSlot[]>([])
const loading = ref(true)
const saving = ref(false)
const editingId = ref<number>()
const errorMsg = ref('')
const successMsg = ref('')
const form = ref<SlotPayload>({ slotDate: '', startTime: '09:00', endTime: '10:00', capacity: 1 })

async function load() {
  loading.value = true
  try {
    slots.value = await fetchMySlots()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

function edit(slot: BookingSlot) {
  editingId.value = slot.id
  form.value = { slotDate: slot.slotDate, startTime: slot.startTime.slice(0, 5), endTime: slot.endTime.slice(0, 5), capacity: slot.capacity }
  errorMsg.value = ''
  successMsg.value = ''
}

function reset() {
  editingId.value = undefined
  form.value = { slotDate: '', startTime: '09:00', endTime: '10:00', capacity: 1 }
}

async function save() {
  if (!form.value.slotDate || !form.value.startTime || !form.value.endTime) {
    errorMsg.value = '请完整选择日期和起止时间'
    return
  }
  saving.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    if (editingId.value) {
      await updateSlot(editingId.value, form.value)
      successMsg.value = '时段已更新'
    } else {
      await createSlot(form.value)
      successMsg.value = '可约时段已创建'
    }
    reset()
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    saving.value = false
  }
}

async function remove(slot: BookingSlot) {
  if (!(await confirmDialog({ title: '删除时段', message: `确定删除 ${slot.slotDate} ${slot.startTime.slice(0, 5)} 的时段吗？`, confirmText: '删除' }))) return
  errorMsg.value = ''
  try {
    await deleteSlot(slot.id)
    await load()
  } catch (error) {
    errorMsg.value = resolveError(error)
  }
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

onMounted(load)
</script>

<template>
  <div class="slot-layout">
    <section class="slot-form">
      <h3>{{ editingId ? '编辑可约时段' : '新增可约时段' }}</h3>
      <label>日期<input v-model="form.slotDate" type="date" /></label>
      <div class="two-cols"><label>开始<input v-model="form.startTime" type="time" /></label><label>结束<input v-model="form.endTime" type="time" /></label></div>
      <label>容量<input v-model.number="form.capacity" type="number" min="1" max="100" /></label>
      <div class="actions"><button class="cy-btn-solid" :disabled="saving" @click="save">{{ saving ? '保存中…' : editingId ? '保存修改' : '创建时段' }}</button><button v-if="editingId" class="cy-btn" @click="reset">取消编辑</button></div>
      <p class="hint">同一天时段不可重叠；已有预约后只能调整容量，不能更改日期和时间。</p>
    </section>
    <section>
      <h3>我的时段</h3>
      <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
      <p v-if="successMsg" class="message success">{{ successMsg }}</p>
      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!slots.length" class="empty">尚未配置可约时段</div>
      <div v-else class="slot-list">
        <div v-for="slot in slots" :key="slot.id" class="slot-row">
          <div><strong>{{ slot.slotDate }} · {{ slot.startTime.slice(0, 5) }}–{{ slot.endTime.slice(0, 5) }}</strong><span>容量 {{ slot.capacity }}，已约 {{ slot.booked }}，剩余 {{ slot.remaining }}</span></div>
          <div class="row-actions"><button class="cy-btn" @click="edit(slot)">编辑</button><button class="cy-btn danger" :disabled="slot.booked > 0" @click="remove(slot)">删除</button></div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.slot-layout { display: grid; grid-template-columns: 320px 1fr; gap: 24px; align-items: start; }
.slot-form { padding: 20px; border: 1px solid var(--line); }
h3 { margin: 0 0 16px; font-family: var(--serif); font-size: 18px; }
label { display: block; margin-bottom: 12px; color: var(--dai-soft); font-size: 12px; }
input { display: block; width: 100%; margin-top: 6px; padding: 9px; border: 1px solid var(--line); box-sizing: border-box; }
.two-cols { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.actions, .row-actions { display: flex; gap: 8px; }
.actions button { flex: 1; min-height: 38px; border: 0; cursor: pointer; }
.hint { color: var(--dai-soft); font-size: 12px; line-height: 1.7; }
.message { padding: 9px 12px; font-size: 12px; }
.error { background: #fbeaea; color: var(--cinnabar); }
.success { background: #eef3f4; color: var(--dai); }
.slot-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 14px 0; border-top: 1px solid var(--line); }
.slot-row strong, .slot-row span { display: block; }
.slot-row span { margin-top: 5px; color: var(--dai-soft); font-size: 12px; }
.row-actions button { cursor: pointer; }
.row-actions .danger { color: var(--cinnabar); }
.row-actions button:disabled { opacity: .4; cursor: not-allowed; }
.empty { padding: 50px 0; color: var(--dai-soft); text-align: center; }
@media (max-width: 800px) { .slot-layout { grid-template-columns: 1fr; } .slot-row { align-items: flex-start; } }
</style>
