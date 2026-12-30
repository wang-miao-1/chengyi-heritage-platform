<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import { checkIn, fetchCheckInStatus, fetchCheckInCalendar, type CheckInStatus, type CheckInRecord } from '@/api/checkin'
import { useAuthStore } from '@/stores/auth'
import { useToast } from '@/composables/useToast'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()

const status = ref<CheckInStatus | null>(null)
const records = ref<CheckInRecord[]>([])
const loading = ref(true)
const checking = ref(false)
const error = ref('')

const today = new Date()
const year = ref(today.getFullYear())
const month = ref(today.getMonth() + 1)

const monthNames = ['一月', '二月', '三月', '四月', '五月', '六月', '七月', '八月', '九月', '十月', '十一月', '十二月']
const firstWeekday = computed(() => new Date(year.value, month.value - 1, 1).getDay())
const daysInMonth = computed(() => new Date(year.value, month.value, 0).getDate())
const cells = computed(() => {
  const arr: (number | null)[] = []
  for (let i = 0; i < firstWeekday.value; i++) arr.push(null)
  for (let d = 1; d <= daysInMonth.value; d++) arr.push(d)
  return arr
})
const checkedDays = computed(() => new Set(records.value.map((r) => new Date(r.checkDate).getDate())))
const streakCycle = computed(() => {
  const streak = status.value?.streakDays ?? 0
  return Math.min(7, streak % 7 === 0 && streak > 0 ? 7 : streak % 7)
})

function isToday(day: number | null) {
  return day !== null && day === today.getDate() && month.value === today.getMonth() + 1 && year.value === today.getFullYear()
}

async function load() {
  if (!auth.isLoggedIn) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    const [st, cal] = await Promise.all([
      fetchCheckInStatus(),
      fetchCheckInCalendar(year.value, month.value),
    ])
    status.value = st
    records.value = cal
  } catch {
    error.value = '签到数据加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function onCheckIn() {
  if (!auth.isLoggedIn) {
    void router.push({ name: 'login', query: { redirect: '/checkin' } })
    return
  }
  if (checking.value || status.value?.checkedToday) return
  checking.value = true
  error.value = ''
  try {
    status.value = await checkIn()
    records.value = await fetchCheckInCalendar(year.value, month.value)
    toast(`签到成功，获得 +${status.value.todayPoints} 积分`, 'success')
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '签到失败'
    error.value = msg
    toast(msg, 'error')
  } finally {
    checking.value = false
  }
}

function changeMonth(delta: number) {
  let m = month.value + delta
  let y = year.value
  if (m === 0) { m = 12; y-- }
  if (m === 13) { m = 1; y++ }
  month.value = m
  year.value = y
  void load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="日课 / CHECK-IN"
      title="每日签到"
      description="坚持每日打卡，连续签到 7 天即可解锁「七日不辍」专属勋章与递增积分奖励。"
    />

    <section class="cy-container checkin-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <CyEmptyState
        v-if="!auth.isLoggedIn"
        seal="签"
        title="登录后开启每日打卡"
        description="记录你的每一次非遗研习足迹，连续签到可获更多积分。"
      >
        <RouterLink to="/login?redirect=/checkin" class="cy-btn-cinnabar">前往登录</RouterLink>
      </CyEmptyState>

      <CySkeleton v-else-if="loading" variant="detail" />

      <template v-else>
        <div class="status-card cy-grain">
          <div class="status-main">
            <div class="streak">
              <span class="streak-num">{{ status?.streakDays ?? 0 }}</span>
              <span class="streak-label">连续签到（天）</span>
            </div>
            <div class="status-divider" aria-hidden="true" />
            <div class="status-info">
              <p>累计签到 <strong>{{ status?.totalDays ?? 0 }}</strong> 天</p>
              <p>今日奖励 <strong>+{{ status?.checkedToday ? status.todayPoints : status?.nextRewardPoints ?? 0 }}</strong> 积分</p>
            </div>
            <button
              type="button"
              class="checkin-btn"
              :disabled="checking || status?.checkedToday"
              @click="onCheckIn"
            >
              <span class="btn-seal" aria-hidden="true">签</span>
              {{ status?.checkedToday ? '今日已签到' : checking ? '签到中…' : '立即签到' }}
            </button>
          </div>

          <div class="cycle-track" aria-label="七日连续签到进度">
            <div
              v-for="d in 7"
              :key="d"
              class="cycle-node"
              :class="{ done: d <= streakCycle }"
            >
              <span class="cycle-dot">{{ d <= streakCycle ? '✓' : d }}</span>
              <small>第 {{ d }} 天</small>
            </div>
          </div>
        </div>

        <div class="cy-card calendar-card">
          <div class="cal-head">
            <button type="button" class="nav-btn" aria-label="上个月" @click="changeMonth(-1)">‹</button>
            <h2>{{ year }} 年 {{ monthNames[month - 1] }}</h2>
            <button type="button" class="nav-btn" aria-label="下个月" @click="changeMonth(1)">›</button>
          </div>

          <div class="weekday-row">
            <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
          </div>

          <div class="cal-grid">
            <div
              v-for="(day, idx) in cells"
              :key="idx"
              :class="[
                'cal-cell',
                {
                  empty: !day,
                  checked: day !== null && checkedDays.has(day),
                  today: isToday(day),
                },
              ]"
            >
              <span v-if="day" class="day-text">{{ day }}</span>
              <span v-if="day !== null && checkedDays.has(day)" class="check-seal" aria-label="已签到">签</span>
            </div>
          </div>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.checkin-page {
  max-width: 820px;
  padding: 40px 0 80px;
}

.status-card {
  position: relative;
  overflow: hidden;
  padding: 28px 30px;
  margin-bottom: 24px;
  border: 1px solid rgba(183, 137, 69, 0.35);
  border-radius: var(--radius-xs);
  background: var(--ink-deep);
  color: var(--cream);
}

.status-card::before {
  position: absolute;
  inset: 0;
  background: radial-gradient(80% 90% at 100% 0%, rgba(166, 75, 60, 0.25), transparent 60%);
  content: '';
  pointer-events: none;
}

.status-main,
.cycle-track {
  position: relative;
  z-index: 2;
}

.status-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 24px;
}

.streak {
  display: flex;
  flex-direction: column;
  min-width: 96px;
}

.streak-num {
  color: var(--gold);
  font-family: var(--serif);
  font-size: 46px;
  font-weight: 600;
  line-height: 1;
}

.streak-label {
  margin-top: 8px;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.status-divider {
  width: 1px;
  height: 44px;
  background: rgba(248, 243, 231, 0.18);
}

.status-info {
  flex: 1;
  min-width: 160px;
  color: var(--cream-dim);
  font-size: 14px;
}

.status-info p {
  margin: 4px 0;
}

.status-info strong {
  color: var(--cream);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.checkin-btn {
  display: inline-flex;
  height: 44px;
  align-items: center;
  gap: 10px;
  padding: 0 22px 0 12px;
  border: 1px solid var(--cinnabar);
  border-radius: var(--radius-xs);
  background: var(--cinnabar);
  color: var(--cream);
  font-size: 14px;
  letter-spacing: 0.1em;
  cursor: pointer;
}

.checkin-btn:hover:not(:disabled) {
  border-color: var(--cinnabar-deep);
  background: var(--cinnabar-deep);
}

.checkin-btn:disabled {
  border-color: rgba(248, 243, 231, 0.25);
  background: rgba(248, 243, 231, 0.1);
  color: var(--cream-dim);
}

.btn-seal {
  display: grid;
  width: 24px;
  height: 24px;
  place-items: center;
  border: 1px solid rgba(248, 243, 231, 0.45);
  font-family: var(--serif);
  font-size: 13px;
}

.cycle-track {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
  margin-top: 26px;
  padding-top: 20px;
  border-top: 1px solid rgba(248, 243, 231, 0.14);
}

.cycle-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: rgba(248, 243, 231, 0.48);
}

.cycle-dot {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border: 1px solid rgba(248, 243, 231, 0.24);
  font-family: var(--serif);
  font-size: 13px;
}

.cycle-node.done {
  color: var(--gold);
}

.cycle-node.done .cycle-dot {
  border-color: var(--gold);
  background: var(--gold);
  color: var(--ink-deep);
  font-weight: 700;
}

.cycle-node small {
  font-size: 11px;
}

.calendar-card {
  padding: 24px;
}

.cal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.cal-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.nav-btn {
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  color: var(--dai);
  font-size: 18px;
  cursor: pointer;
}

.nav-btn:hover {
  border-color: var(--cinnabar);
  color: var(--cinnabar);
}

.weekday-row {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.1em;
  text-align: center;
}

.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 6px;
  margin-top: 10px;
}

.cal-cell {
  position: relative;
  display: flex;
  aspect-ratio: 1;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  font-size: 14px;
}

.cal-cell.empty {
  border-color: transparent;
  background: transparent;
}

.cal-cell.checked {
  border-color: rgba(166, 75, 60, 0.35);
  background: var(--cinnabar-tint);
  color: var(--cinnabar-deep);
  font-weight: 600;
}

.cal-cell.today {
  border-color: var(--gold);
  box-shadow: inset 0 0 0 1px var(--gold);
}

.check-seal {
  position: absolute;
  right: 4px;
  bottom: 4px;
  display: grid;
  width: 16px;
  height: 16px;
  place-items: center;
  background: var(--cinnabar);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 10px;
  line-height: 1;
}

@media (max-width: 640px) {
  .status-divider {
    display: none;
  }

  .cycle-track {
    gap: 4px;
  }

  .check-seal {
    width: 14px;
    height: 14px;
    font-size: 9px;
  }
}
</style>
