<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHero from '@/components/PageHero.vue'
import { fetchEventsByMonth, fetchUpcomingEvents, type HeritageEvent } from '@/api/heritage'

const today = new Date()
const year = ref(today.getFullYear())
const month = ref(today.getMonth() + 1)
const events = ref<HeritageEvent[]>([])
const upcoming = ref<HeritageEvent[]>([])
const loading = ref(true)
const error = ref('')
const category = ref('')

const categoryText: Record<string, string> = {
  FESTIVAL: '节庆', CEREMONY: '仪式', EXHIBITION: '展览', WORKSHOP: '工坊',
}
const categoryColor: Record<string, string> = {
  FESTIVAL: '#c44e3a', CEREMONY: '#8b6914', EXHIBITION: '#2e7d32', WORKSHOP: '#1565c0',
}

const monthNames = ['一月', '二月', '三月', '四月', '五月', '六月', '七月', '八月', '九月', '十月', '十一月', '十二月']

const daysInMonth = computed(() => new Date(year.value, month.value, 0).getDate())
const firstWeekday = computed(() => new Date(year.value, month.value - 1, 1).getDay())
const calendarCells = computed(() => {
  const cells: (number | null)[] = []
  for (let i = 0; i < firstWeekday.value; i++) cells.push(null)
  for (let d = 1; d <= daysInMonth.value; d++) cells.push(d)
  return cells
})

const eventsByDay = computed(() => {
  const map: Record<number, HeritageEvent[]> = {}
  for (const e of events.value) {
    const d = new Date(e.eventDate).getDate()
    ;(map[d] ||= []).push(e)
  }
  return map
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [ev, up] = await Promise.all([
      fetchEventsByMonth(year.value, month.value, category.value || undefined),
      fetchUpcomingEvents(6),
    ])
    events.value = ev
    upcoming.value = up
  } catch {
    error.value = '加载失败'
  } finally {
    loading.value = false
  }
}

function prevMonth() {
  if (month.value === 1) { month.value = 12; year.value-- }
  else month.value--
}
function nextMonth() {
  if (month.value === 12) { month.value = 1; year.value++ }
  else month.value++
}

function formatDate(value: string) {
  return new Date(value).toLocaleDateString('zh-CN')
}

watch([year, month, category], load)
onMounted(load)
</script>

<template>
  <PageHero title="非遗文化日历" subtitle="一览传统节庆、仪式、展览与工坊活动" />
  <section class="cy-container calendar-page">
    <p v-if="error" class="cy-error">{{ error }}</p>

    <div class="calendar-layout">
      <div class="calendar-card">
        <div class="calendar-head">
          <button class="nav-btn" @click="prevMonth">‹</button>
          <h2>{{ year }} 年 {{ monthNames[month - 1] }}</h2>
          <button class="nav-btn" @click="nextMonth">›</button>
        </div>
        <div class="category-filter">
          <button :class="{ active: !category }" @click="category = ''">全部</button>
          <button
            v-for="(label, key) in categoryText"
            :key="key"
            :class="{ active: category === key }"
            @click="category = key"
          >{{ label }}</button>
        </div>
        <div class="weekday-row">
          <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
        </div>
        <div class="calendar-grid">
          <div
            v-for="(day, idx) in calendarCells"
            :key="idx"
            :class="['cell', { empty: !day, today: day === today.getDate() && month === today.getMonth() + 1 && year === today.getFullYear() }]"
          >
            <span v-if="day" class="day-num">{{ day }}</span>
            <div v-if="day && eventsByDay[day]" class="day-events">
              <span
                v-for="e in eventsByDay[day].slice(0, 2)"
                :key="e.id"
                class="event-dot"
                :style="{ background: categoryColor[e.category] }"
                :title="e.title"
              ></span>
            </div>
          </div>
        </div>
      </div>

      <div class="events-panel">
        <h3>本月活动</h3>
        <div v-if="loading" class="empty">加载中…</div>
        <div v-else-if="!events.length" class="empty">本月暂无活动</div>
        <ul v-else class="event-list">
          <li v-for="e in events" :key="e.id">
            <div class="event-date" :style="{ borderColor: categoryColor[e.category] }">
              <span class="event-day">{{ new Date(e.eventDate).getDate() }}</span>
              <span class="event-month">{{ monthNames[new Date(e.eventDate).getMonth()].replace('月', '') }}</span>
            </div>
            <div class="event-body">
              <div class="event-title">
                <span class="event-cat" :style="{ color: categoryColor[e.category] }">{{ categoryText[e.category] }}</span>
                {{ e.title }}
              </div>
              <p v-if="e.description" class="event-desc">{{ e.description.length > 100 ? e.description.slice(0, 100) + '…' : e.description }}</p>
              <p v-if="e.location" class="event-loc">📍 {{ e.location }}</p>
            </div>
          </li>
        </ul>

        <h3 class="upcoming-title">即将到来</h3>
        <ul class="upcoming-list">
          <li v-for="e in upcoming" :key="e.id">
            <span class="up-date">{{ formatDate(e.eventDate) }}</span>
            <span class="up-title">{{ e.title }}</span>
          </li>
        </ul>
      </div>
    </div>
  </section>
</template>

<style scoped>
.calendar-page { padding: 32px 0 64px; }
.calendar-layout { display: grid; grid-template-columns: 1.4fr 1fr; gap: 24px; }
.calendar-card {
  border: 1px solid var(--line);
  border-radius: 16px;
  background: var(--paper);
  padding: 24px;
}
.calendar-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.calendar-head h2 { margin: 0; font-size: 20px; }
.nav-btn {
  width: 36px; height: 36px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper);
  font-size: 20px;
  cursor: pointer;
  color: var(--dai);
}
.nav-btn:hover { border-color: var(--cinnabar); color: var(--cinnabar); }
.category-filter { display: flex; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.category-filter button {
  padding: 5px 12px;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: var(--paper);
  font-size: 13px;
  cursor: pointer;
}
.category-filter button.active { background: var(--cinnabar); color: #fff; border-color: var(--cinnabar); }
.weekday-row { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; font-size: 13px; color: var(--dai-soft); padding-bottom: 8px; border-bottom: 1px solid var(--line-soft); }
.calendar-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 2px; margin-top: 4px; }
.cell {
  min-height: 72px;
  border: 1px solid var(--line-soft);
  border-radius: 6px;
  padding: 6px;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.cell.empty { background: var(--paper-2); border: none; }
.cell.today { border-color: var(--cinnabar); background: rgba(196, 78, 58, 0.04); }
.day-num { font-size: 14px; font-weight: 600; }
.day-events { display: flex; gap: 3px; margin-top: 6px; }
.event-dot { width: 8px; height: 8px; border-radius: 50%; }
.events-panel { display: flex; flex-direction: column; gap: 16px; }
.events-panel h3 { margin: 0; font-size: 16px; }
.event-list, .upcoming-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 12px; }
.event-list li { display: flex; gap: 14px; padding: 14px; border: 1px solid var(--line); border-radius: 10px; background: var(--paper); }
.event-date {
  width: 52px; flex-shrink: 0;
  border-left: 3px solid var(--cinnabar);
  padding-left: 10px;
  display: flex; flex-direction: column; align-items: center;
}
.event-day { font-size: 22px; font-weight: 700; line-height: 1; }
.event-month { font-size: 12px; color: var(--dai-soft); margin-top: 4px; }
.event-body { flex: 1; min-width: 0; }
.event-title { font-weight: 600; font-size: 15px; display: flex; align-items: center; gap: 8px; }
.event-cat { font-size: 11px; font-weight: 700; }
.event-desc { margin: 6px 0 0; font-size: 13px; color: var(--dai); line-height: 1.5; }
.event-loc { margin: 6px 0 0; font-size: 12px; color: var(--dai-soft); }
.upcoming-list li {
  display: flex; justify-content: space-between; gap: 12px;
  padding: 10px 14px;
  background: var(--paper-2);
  border-radius: 8px;
  font-size: 13px;
}
.up-date { color: var(--cinnabar); font-weight: 600; white-space: nowrap; }
.up-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.empty { padding: 24px; text-align: center; color: var(--dai-soft); }
@media (max-width: 768px) {
  .calendar-layout { grid-template-columns: 1fr; }
}
</style>
