<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { fetchMasterSchedule, fetchMyBookings, type Booking } from '@/api/booking'
import BookingList from '@/components/master/BookingList.vue'
import PageHero from '@/components/PageHero.vue'

const auth = useAuthStore()
const canManage = computed(() => auth.user?.role === 'MASTER' || auth.user?.role === 'ADMIN')
const tab = ref<'mine' | 'master'>('mine')
const mine = ref<Booking[]>([])
const schedule = ref<Booking[]>([])
const loadingMine = ref(true)
const loadingSchedule = ref(false)
const errorMsg = ref('')

async function loadMine() {
  loadingMine.value = true
  try {
    mine.value = await fetchMyBookings()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loadingMine.value = false
  }
}

async function loadSchedule() {
  if (!canManage.value) return
  loadingSchedule.value = true
  try {
    schedule.value = await fetchMasterSchedule()
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loadingSchedule.value = false
  }
}

function updateMine(updated: Booking) {
  mine.value = mine.value.map(item => item.id === updated.id ? updated : item)
}

function updateSchedule(updated: Booking) {
  schedule.value = schedule.value.map(item => item.id === updated.id ? updated : item)
  if (updated.status === 'CANCELLED') loadMine()
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '加载失败' : '加载失败，请稍后重试'
}

onMounted(() => {
  loadMine()
  loadSchedule()
})
</script>

<template>
  <div class="bookings-page">
    <PageHero
      eyebrow="预约 / BOOKINGS"
      title="我的预约"
      description="查看预约进度；传承人可在日程中确认、完成或取消预约。"
    />

    <div class="cy-container page-body">
      <div class="toolbar">
        <nav v-if="canManage" class="tabs" aria-label="预约视图">
          <button type="button" :class="{ on: tab === 'mine' }" @click="tab = 'mine'">我发起的预约</button>
          <button type="button" :class="{ on: tab === 'master' }" @click="tab = 'master'">传承人日程</button>
        </nav>
      </div>

      <p v-if="errorMsg" class="page-error" role="alert">{{ errorMsg }}</p>

      <section class="list-panel" aria-label="预约记录">
        <BookingList v-if="tab === 'mine'" :bookings="mine" :loading="loadingMine" mode="user" @updated="updateMine" />
        <BookingList v-else :bookings="schedule" :loading="loadingSchedule" mode="master" @updated="updateSchedule" />
      </section>
    </div>
  </div>
</template>

<style scoped>
.bookings-page {
  background: transparent;
}

.page-body {
  padding-block: clamp(64px, 6vw, 80px) clamp(64px, 8vw, 96px);
}

/* 文字标签 + 金色下划线 */
.toolbar {
  border-bottom: 1px solid var(--hair);
}

.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 0 clamp(20px, 3vw, 36px);
}

.tabs button {
  flex: 0 0 auto;
  margin-bottom: -1px;
  padding: 16px 0 14px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.02em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.tabs button:hover {
  color: var(--cinnabar);
}

.tabs button.on {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

.page-error {
  margin: 20px 0 0;
  padding: 10px 0 10px 14px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12px;
  line-height: 1.7;
}

/* 预约记录：去掉卡片，改为发丝线行 */
.list-panel :deep(.error) {
  margin: 0;
  padding: 14px 0 14px 14px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12px;
}

.list-panel :deep(.empty) {
  display: flex;
  min-height: 240px;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
  text-align: center;
}

.list-panel :deep(.booking-list) {
  gap: 0;
}

.list-panel :deep(.booking-list article) {
  grid-template-columns: minmax(140px, 176px) minmax(0, 1fr) auto;
  align-items: start;
  gap: 20px;
  padding: 24px 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
}

.list-panel :deep(.date-block strong) {
  font-family: var(--serif);
  font-size: clamp(20px, 2vw, 24px);
  font-weight: 600;
  line-height: 1.2;
  letter-spacing: 0.02em;
}

.list-panel :deep(.date-block span) {
  margin-top: 6px;
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.list-panel :deep(.booking-info h3) {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.list-panel :deep(.booking-info p) {
  margin: 3px 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.list-panel :deep(.booking-actions) {
  align-items: flex-end;
  gap: 12px;
}

/* 状态：一条细线 + 文字 */
.list-panel :deep(.status) {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.list-panel :deep(.status)::before {
  width: 16px;
  height: 1px;
  background: currentColor;
  content: '';
  opacity: 0.7;
}

.list-panel :deep(.status.confirmed) {
  color: #567f63;
}

.list-panel :deep(.status.completed) {
  color: var(--gold-deep);
}

.list-panel :deep(.status.cancelled) {
  color: var(--ink-3);
}

.list-panel :deep(.booking-actions .cy-btn-solid) {
  height: 34px;
  min-height: 34px;
  padding: 0 18px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.list-panel :deep(.booking-actions .cy-btn-solid:hover:not(:disabled)) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
}

.list-panel :deep(.booking-actions .cy-btn) {
  min-height: 0;
  height: auto;
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--cinnabar);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.list-panel :deep(.booking-actions .cy-btn:hover) {
  border-bottom-color: var(--cinnabar);
  background: transparent;
  color: var(--cinnabar-deep);
}

@media (max-width: 900px) {
  .list-panel :deep(.booking-list article) {
    grid-template-columns: 140px minmax(0, 1fr);
    gap: 10px 18px;
    padding: 20px 0;
  }

  .list-panel :deep(.booking-actions) {
    grid-column: 1 / -1;
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    justify-content: flex-start;
    gap: 16px;
  }

  .list-panel :deep(.status) {
    margin-right: auto;
    align-self: center;
  }
}

@media (max-width: 640px) {
  .page-body {
    padding-block: 40px 64px;
  }

  .tabs button {
    padding: 14px 0 12px;
    font-size: 16px;
  }

  .list-panel :deep(.booking-list article) {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .list-panel :deep(.date-block) {
    display: flex;
    align-items: baseline;
    gap: 12px;
  }

  .list-panel :deep(.date-block span) {
    margin-top: 0;
  }

  .list-panel :deep(.booking-actions) {
    grid-column: auto;
    justify-content: flex-start;
  }
}
</style>
