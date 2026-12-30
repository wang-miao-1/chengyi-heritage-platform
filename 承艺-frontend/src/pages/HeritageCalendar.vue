<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchEventsByMonth, fetchUpcomingEvents, type HeritageEvent } from '@/api/heritage'

const today = new Date()
const year = ref(today.getFullYear())
const month = ref(today.getMonth() + 1)
const selectedDay = ref<number | null>(null)
const events = ref<HeritageEvent[]>([])
const upcoming = ref<HeritageEvent[]>([])
const loading = ref(true)
const error = ref('')
const category = ref('')

const categoryText: Record<string, string> = {
  FESTIVAL: '节庆',
  CEREMONY: '仪式',
  EXHIBITION: '展览',
  WORKSHOP: '工坊',
}
const categoryColor: Record<string, string> = {
  FESTIVAL: '#a64b3c',
  CEREMONY: '#8f6c36',
  EXHIBITION: '#3c6e57',
  WORKSHOP: '#3f5560',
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

const visibleEvents = computed(() => {
  if (selectedDay.value === null) return events.value
  return eventsByDay.value[selectedDay.value] ?? []
})

function isToday(day: number | null) {
  return day !== null && day === today.getDate() && month.value === today.getMonth() + 1 && year.value === today.getFullYear()
}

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
    error.value = '活动日历加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function prevMonth() {
  selectedDay.value = null
  if (month.value === 1) { month.value = 12; year.value-- }
  else month.value--
}

function nextMonth() {
  selectedDay.value = null
  if (month.value === 12) { month.value = 1; year.value++ }
  else month.value++
}

function goToday() {
  year.value = today.getFullYear()
  month.value = today.getMonth() + 1
  selectedDay.value = today.getDate()
}

function selectDay(day: number | null) {
  if (day === null) return
  selectedDay.value = selectedDay.value === day ? null : day
}

function formatDate(value: string) {
  return new Date(value).toLocaleDateString('zh-CN')
}

watch([year, month, category], load)
onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="岁时 / CALENDAR"
      title="非遗文化日历"
      description="按月一览传统节庆、仪式、展览与工坊活动。点击日期格可快速筛选当日安排。"
    />

    <section class="cy-container calendar-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <div class="calendar-layout">
        <div class="cy-card calendar-card">
          <div class="calendar-head">
            <div class="month-nav">
              <button type="button" class="nav-btn" aria-label="上个月" @click="prevMonth">‹</button>
              <h2>{{ year }} 年 {{ monthNames[month - 1] }}</h2>
              <button type="button" class="nav-btn" aria-label="下个月" @click="nextMonth">›</button>
            </div>
            <button type="button" class="today-btn" @click="goToday">回到今天</button>
          </div>

          <div class="category-filter" role="tablist" aria-label="活动分类">
            <button type="button" :class="{ active: !category }" @click="category = ''">全部</button>
            <button
              v-for="(label, key) in categoryText"
              :key="key"
              type="button"
              :class="{ active: category === key }"
              @click="category = key"
            >
              <i class="cat-dot" :style="{ background: categoryColor[key] }" aria-hidden="true" />
              {{ label }}
            </button>
          </div>

          <div class="weekday-row">
            <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
          </div>

          <div class="calendar-grid">
            <button
              v-for="(day, idx) in calendarCells"
              :key="idx"
              type="button"
              :disabled="!day"
              :class="[
                'cell',
                {
                  empty: !day,
                  today: isToday(day),
                  selected: day !== null && selectedDay === day,
                  hasEvents: day !== null && Boolean(eventsByDay[day]?.length),
                },
              ]"
              @click="selectDay(day)"
            >
              <span v-if="day" class="day-num">{{ day }}</span>
              <span v-if="day && eventsByDay[day]" class="day-events">
                <span
                  v-for="e in eventsByDay[day].slice(0, 3)"
                  :key="e.id"
                  class="event-dot"
                  :style="{ background: categoryColor[e.category] }"
                  :title="e.title"
                />
              </span>
            </button>
          </div>

          <div class="legend">
            <span v-for="(label, key) in categoryText" :key="key">
              <i :style="{ background: categoryColor[key] }" />{{ label }}
            </span>
          </div>
        </div>

        <aside class="events-panel">
          <div class="panel-head">
            <h3>{{ selectedDay ? `${month} 月 ${selectedDay} 日活动` : '本月活动' }}</h3>
            <button v-if="selectedDay !== null" type="button" class="clear-day" @click="selectedDay = null">
              查看全月
            </button>
          </div>

          <CySkeleton v-if="loading" variant="rows" :count="4" />

          <CyEmptyState
            v-else-if="!visibleEvents.length"
            seal="历"
            :title="selectedDay ? '当日暂无活动安排' : '本月暂无活动安排'"
            variant="compact"
          />

          <ul v-else class="event-list">
            <li v-for="e in visibleEvents" :key="e.id" class="cy-card event-item">
              <div class="event-date" :style="{ borderColor: categoryColor[e.category] }">
                <span class="event-day">{{ new Date(e.eventDate).getDate() }}</span>
                <span class="event-month">{{ monthNames[new Date(e.eventDate).getMonth()].replace('月', '') }}月</span>
              </div>
              <div class="event-body">
                <div class="event-title">
                  <span class="event-cat" :style="{ color: categoryColor[e.category], borderColor: categoryColor[e.category] }">
                    {{ categoryText[e.category] }}
                  </span>
                  <strong>{{ e.title }}</strong>
                </div>
                <p v-if="e.description" class="event-desc">{{ e.description }}</p>
                <p v-if="e.location" class="event-loc">
                  <svg viewBox="0 0 16 16" fill="none" aria-hidden="true">
                    <path d="M8 14S3.5 9.6 3.5 6.4A4.5 4.5 0 0 1 12.5 6.4C12.5 9.6 8 14 8 14Z" stroke="currentColor" stroke-width="1.2" />
                    <circle cx="8" cy="6.4" r="1.4" fill="currentColor" />
                  </svg>
                  {{ e.location }}
                </p>
              </div>
            </li>
          </ul>

          <div v-if="upcoming.length" class="upcoming-block">
            <h3 class="upcoming-title">即将到来</h3>
            <ul class="cy-card upcoming-list">
              <li v-for="e in upcoming" :key="e.id">
                <span class="up-date">{{ formatDate(e.eventDate) }}</span>
                <span class="up-title">{{ e.title }}</span>
              </li>
            </ul>
          </div>
        </aside>
      </div>
    </section>
  </div>
</template>

<style scoped>
.calendar-page {
  padding: 40px 0 80px;
}

.calendar-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 28px;
  align-items: start;
}

.calendar-card {
  padding: 24px;
}

.calendar-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.month-nav {
  display: flex;
  align-items: center;
  gap: 14px;
}

.month-nav h2 {
  min-width: 126px;
  margin: 0;
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 600;
  text-align: center;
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

.today-btn {
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--ink-2);
  font-size: 12px;
  letter-spacing: 0.08em;
  cursor: pointer;
}

.today-btn:hover {
  border-color: var(--dai);
  color: var(--dai);
}

.category-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 18px;
}

.category-filter button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--bg);
  color: var(--ink-2);
  font-size: 13px;
  cursor: pointer;
}

.category-filter button.active {
  border-color: var(--ink-deep);
  background: var(--ink-deep);
  color: var(--cream);
}

.cat-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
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

.calendar-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
  margin-top: 8px;
}

.cell {
  display: flex;
  min-height: 68px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 6px;
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  color: var(--ink);
  cursor: pointer;
}

.cell.empty {
  border-color: transparent;
  background: rgba(239, 232, 219, 0.35);
  cursor: default;
}

.cell:not(.empty):hover {
  border-color: var(--border-strong);
  background: var(--paper-2);
}

.cell.hasEvents .day-num {
  font-weight: 600;
}

.cell.today {
  border-color: var(--gold);
  background: var(--gold-tint);
}

.cell.selected {
  border-color: var(--cinnabar);
  background: var(--cinnabar-tint);
  color: var(--cinnabar-deep);
}

.day-num {
  font-size: 14px;
  line-height: 1;
}

.day-events {
  display: flex;
  gap: 4px;
}

.event-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
  color: var(--ink-3);
  font-size: 12px;
}

.legend span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.legend i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.events-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
}

.panel-head h3,
.upcoming-title {
  margin: 0;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
}

.clear-day {
  border: none;
  background: transparent;
  color: var(--cinnabar);
  font-size: 12px;
  cursor: pointer;
}

.event-list,
.upcoming-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.event-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.event-item {
  display: flex;
  gap: 16px;
  padding: 16px;
}

.event-date {
  display: flex;
  width: 54px;
  flex-shrink: 0;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding-left: 10px;
  border-left: 3px solid var(--cinnabar);
}

.event-day {
  font-family: var(--serif);
  font-size: 26px;
  font-weight: 600;
  line-height: 1;
}

.event-month {
  margin-top: 4px;
  color: var(--ink-3);
  font-size: 11px;
}

.event-body {
  flex: 1;
  min-width: 0;
}

.event-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.event-title strong {
  font-size: 15px;
  font-weight: 600;
}

.event-cat {
  padding: 1px 6px;
  border: 1px solid currentColor;
  border-radius: 2px;
  font-size: 11px;
}

.event-desc {
  margin: 8px 0 0;
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.65;
}

.event-loc {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin: 8px 0 0;
  color: var(--ink-3);
  font-size: 12px;
}

.event-loc svg {
  width: 13px;
  height: 13px;
}

.upcoming-block {
  margin-top: 12px;
}

.upcoming-title {
  margin-bottom: 12px;
}

.upcoming-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  border-top: 1px solid var(--line-soft);
  font-size: 13px;
}

.upcoming-list li:first-child {
  border-top: 0;
}

.up-date {
  color: var(--cinnabar);
  font-size: 12px;
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.up-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 900px) {
  .calendar-layout {
    grid-template-columns: 1fr;
  }

  .cell {
    min-height: 54px;
  }
}
</style>
