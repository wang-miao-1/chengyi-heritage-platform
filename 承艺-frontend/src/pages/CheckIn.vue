<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import { checkIn, fetchCheckInStatus, fetchCheckInCalendar, type CheckInStatus, type CheckInRecord } from '@/api/checkin'
import { useAuthStore } from '@/stores/auth'
import { useRouter } from 'vue-router'

const auth = useAuthStore()
const router = useRouter()
const status = ref<CheckInStatus | null>(null)
const records = ref<CheckInRecord[]>([])
const loading = ref(true)
const checking = ref(false)
const error = ref('')
const success = ref('')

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

async function load() {
  if (!auth.isLoggedIn) { loading.value = false; return }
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
    error.value = '加载失败'
  } finally {
    loading.value = false
  }
}

async function onCheckIn() {
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: '/checkin' } })
    return
  }
  if (checking.value) return
  checking.value = true
  error.value = ''
  success.value = ''
  try {
    status.value = await checkIn()
    records.value = await fetchCheckInCalendar(year.value, month.value)
    success.value = `签到成功，获得 ${status.value.todayPoints} 积分`
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '签到失败'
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
  <PageHero title="每日签到" subtitle="坚持签到，连续天数越多奖励越丰厚" />
  <section class="cy-container checkin-page">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <p v-if="success" class="cy-success">{{ success }}</p>

    <div v-if="!auth.isLoggedIn" class="login-tip">
      <p>登录后即可签到赚积分</p>
      <RouterLink to="/login" class="cy-btn-solid">去登录</RouterLink>
    </div>

    <template v-else>
      <div class="status-card">
        <div class="streak">
          <span class="streak-num">{{ status?.streakDays ?? 0 }}</span>
          <span class="streak-label">连续签到天数</span>
        </div>
        <div class="status-info">
          <p>累计签到 <strong>{{ status?.totalDays ?? 0 }}</strong> 天</p>
          <p>今日奖励 <strong>{{ status?.checkedToday ? status.todayPoints : status?.nextRewardPoints ?? 0 }}</strong> 积分</p>
        </div>
        <button
          class="cy-btn-solid checkin-btn"
          :disabled="checking || status?.checkedToday"
          @click="onCheckIn"
        >
          {{ status?.checkedToday ? '今日已签到' : checking ? '签到中…' : '立即签到' }}
        </button>
      </div>

      <div class="calendar-card">
        <div class="cal-head">
          <button class="nav-btn" @click="changeMonth(-1)">‹</button>
          <h2>{{ year }} 年 {{ monthNames[month - 1] }}</h2>
          <button class="nav-btn" @click="changeMonth(1)">›</button>
        </div>
        <div class="weekday-row">
          <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
        </div>
        <div class="cal-grid">
          <div
            v-for="(day, idx) in cells"
            :key="idx"
            :class="['cal-cell', { empty: !day, checked: day && checkedDays.has(day), today: day === today.getDate() && month === today.getMonth() + 1 && year === today.getFullYear() }]"
          >
            <span v-if="day">{{ day }}</span>
            <span v-if="day && checkedDays.has(day)" class="check-mark">✓</span>
          </div>
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
.checkin-page { padding: 32px 0 64px; max-width: 820px; }
.login-tip { text-align: center; padding: 48px; color: var(--dai-soft); }
.login-tip p { margin-bottom: 16px; }
.status-card {
  display: flex; align-items: center; gap: 24px;
  padding: 24px 28px;
  border-radius: 16px;
  background: linear-gradient(135deg, var(--cinnabar), #a83c2c);
  color: #fff;
  margin-bottom: 24px;
  flex-wrap: wrap;
}
.streak { display: flex; flex-direction: column; align-items: center; }
.streak-num { font-size: 40px; font-weight: 700; line-height: 1; }
.streak-label { font-size: 13px; opacity: 0.85; margin-top: 6px; }
.status-info { flex: 1; font-size: 14px; }
.status-info p { margin: 4px 0; }
.status-info strong { font-size: 18px; }
.checkin-btn { background: #fff; color: var(--cinnabar); border-color: #fff; }
.checkin-btn:disabled { opacity: 0.7; }
.calendar-card { border: 1px solid var(--line); border-radius: 16px; background: var(--paper); padding: 24px; }
.cal-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.cal-head h2 { margin: 0; font-size: 18px; }
.nav-btn { width: 34px; height: 34px; border: 1px solid var(--line); border-radius: 8px; background: var(--paper); cursor: pointer; font-size: 18px; color: var(--dai); }
.weekday-row { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; font-size: 13px; color: var(--dai-soft); padding-bottom: 8px; border-bottom: 1px solid var(--line-soft); }
.cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 4px; margin-top: 8px; }
.cal-cell {
  position: relative;
  aspect-ratio: 1;
  display: flex; align-items: center; justify-content: center;
  border-radius: 8px;
  font-size: 14px;
  border: 1px solid transparent;
}
.cal-cell.empty { background: transparent; }
.cal-cell.checked { background: rgba(196, 78, 58, 0.1); color: var(--cinnabar); font-weight: 600; }
.cal-cell.today { border-color: var(--cinnabar); }
.check-mark { position: absolute; bottom: 2px; right: 4px; font-size: 10px; color: var(--cinnabar); }
.cy-success { color: #2e7d32; background: rgba(76, 175, 80, 0.1); padding: 10px 14px; border-radius: 8px; }
</style>
