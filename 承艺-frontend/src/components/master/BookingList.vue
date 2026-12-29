<script setup lang="ts">
import axios from 'axios'
import { ref } from 'vue'
import { cancelBooking, completeBooking, confirmBooking, type Booking } from '@/api/booking'
import { confirmDialog } from '@/composables/useConfirm'

const props = defineProps<{ bookings: Booking[]; loading: boolean; mode: 'user' | 'master' }>()
const emit = defineEmits<{ updated: [booking: Booking] }>()
const busyId = ref<number>()
const errorMsg = ref('')
const statusText = { PENDING: '待确认', CONFIRMED: '已确认', COMPLETED: '已完成', CANCELLED: '已取消' }

async function action(id: number, type: 'confirm' | 'complete' | 'cancel') {
  if (type === 'cancel' && !(await confirmDialog({ title: '取消预约', message: '确定取消该预约吗？', confirmText: '取消预约', danger: false }))) return
  busyId.value = id
  errorMsg.value = ''
  try {
    const updated = type === 'confirm' ? await confirmBooking(id) : type === 'complete' ? await completeBooking(id) : await cancelBooking(id)
    emit('updated', updated)
  } catch (error) {
    errorMsg.value = axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
  } finally {
    busyId.value = undefined
  }
}
</script>

<template>
  <div>
    <p v-if="errorMsg" class="error">{{ errorMsg }}</p>
    <div v-if="props.loading" class="empty">正在加载预约…</div>
    <div v-else-if="!props.bookings.length" class="empty">{{ props.mode === 'user' ? '暂无预约，可前往传承人主页选择可约时段' : '暂无可处理的预约日程' }}</div>
    <div v-else class="booking-list">
      <article v-for="booking in props.bookings" :key="booking.id">
        <div class="date-block"><strong>{{ booking.slotDate }}</strong><span>{{ booking.startTime.slice(0, 5) }}–{{ booking.endTime.slice(0, 5) }}</span></div>
        <div class="booking-info">
          <h3>{{ props.mode === 'user' ? booking.masterName || `传承人 ${booking.masterUserId}` : booking.userName || `学员 ${booking.userId}` }}</h3>
          <p v-if="booking.remark">预约备注：{{ booking.remark }}</p>
          <p>下单时间：{{ new Date(booking.createdAt).toLocaleString('zh-CN') }}</p>
          <p v-if="booking.confirmedAt">确认时间：{{ new Date(booking.confirmedAt).toLocaleString('zh-CN') }}</p>
          <p v-if="booking.completedAt">完成时间：{{ new Date(booking.completedAt).toLocaleString('zh-CN') }}</p>
          <p v-if="booking.cancelledAt">取消时间：{{ new Date(booking.cancelledAt).toLocaleString('zh-CN') }}</p>
        </div>
        <div class="booking-actions">
          <span class="status" :class="booking.status.toLowerCase()">{{ statusText[booking.status] }}</span>
          <template v-if="props.mode === 'master'">
            <button v-if="booking.status === 'PENDING'" class="cy-btn-solid" :disabled="busyId === booking.id" @click="action(booking.id, 'confirm')">确认预约</button>
            <button v-if="booking.status === 'CONFIRMED'" class="cy-btn-solid" :disabled="busyId === booking.id" @click="action(booking.id, 'complete')">标记完成</button>
          </template>
          <button v-if="booking.status === 'PENDING' || booking.status === 'CONFIRMED'" class="cy-btn danger" :disabled="busyId === booking.id" @click="action(booking.id, 'cancel')">取消预约</button>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.error { padding: 10px 14px; background: #fbeaea; color: var(--cinnabar); font-size: 13px; }
.empty { padding: 70px 20px; color: var(--dai-soft); text-align: center; }
.booking-list { display: flex; flex-direction: column; gap: 14px; }
article { display: grid; grid-template-columns: 180px 1fr 150px; gap: 20px; align-items: center; padding: 18px 20px; border: 1px solid var(--line); background: rgba(255,255,255,.55); }
.date-block strong, .date-block span { display: block; }
.date-block strong { font-family: var(--serif); font-size: 18px; }
.date-block span { margin-top: 7px; color: var(--cinnabar); }
.booking-info h3 { margin: 0 0 7px; font-size: 15px; }
.booking-info p { margin: 3px 0; color: var(--dai-soft); font-size: 12px; }
.booking-actions { display: flex; flex-direction: column; gap: 8px; align-items: stretch; }
.booking-actions button { min-height: 34px; border: 0; cursor: pointer; }
.status { align-self: flex-end; padding: 3px 9px; border: 1px solid var(--line); font-size: 12px; }
.status.confirmed { color: var(--dai); border-color: var(--dai); }
.status.completed { color: #557052; border-color: #557052; }
.status.cancelled { color: var(--dai-soft); }
.danger { color: var(--cinnabar); }
@media (max-width: 800px) { article { grid-template-columns: 140px 1fr; } .booking-actions { grid-column: 1 / -1; flex-direction: row; align-items: center; } .status { margin-right: auto; align-self: center; } }
</style>
