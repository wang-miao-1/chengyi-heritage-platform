<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchPointsOverview, fetchPointLogs, type PointsOverview, type PointLog } from '@/api/points'

const overview = ref<PointsOverview | null>(null)
const logs = ref<PointLog[]>([])
const loading = ref(true)
const error = ref('')
const logFilter = ref<'all' | 'in' | 'out'>('all')

const badgeSealMap: Record<string, string> = {
  seed: '初',
  pen: '笔',
  work: '艺',
  question: '问',
  answer: '答',
  star: '星',
  medal: '学',
  gift: '赏',
  calendar: '恒',
}

const badgeCodeSeal: Record<string, string> = {
  NEWCOMER: '初',
  FIRST_POST: '笔',
  FIRST_WORK: '艺',
  FIRST_QUESTION: '问',
  FIRST_ANSWER: '答',
  FOLLOWER_10: '名',
  FOLLOWER_50: '扬',
  POINTS_1000: '勤',
  REWARD_GIVER: '赏',
  CHECKIN_7: '恒',
}

const earnedCount = computed(() =>
  overview.value?.badges.filter((b) => Boolean(b.earnedAt)).length ?? 0,
)

const filteredLogs = computed(() => {
  if (logFilter.value === 'in') return logs.value.filter((l) => l.points > 0)
  if (logFilter.value === 'out') return logs.value.filter((l) => l.points < 0)
  return logs.value
})

function sealFor(code: string, icon?: string) {
  return badgeCodeSeal[code] || (icon ? badgeSealMap[icon] : '') || '印'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [ov, lg] = await Promise.all([fetchPointsOverview(), fetchPointLogs()])
    overview.value = ov
    logs.value = lg
  } catch {
    error.value = '积分数据加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}

onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="荣光 / POINTS"
      title="积分与勋章"
      description="每一次打卡、创作、答疑与打赏都会记录在此，见证你的非遗研习历程。"
    />

    <section class="cy-container points-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="detail" />

      <template v-else-if="overview">
        <div class="overview-card cy-grain">
          <div class="level-seal">
            <span class="level-label">等级</span>
            <strong>Lv.{{ overview.level }}</strong>
          </div>
          <div class="level-info">
            <div class="points-row">
              <div class="points-big">
                <strong>{{ overview.points }}</strong>
                <span>当前积分</span>
              </div>
              <div class="badge-summary">
                已解锁勋章 <strong>{{ earnedCount }}</strong> / {{ overview.badges.length }}
              </div>
            </div>
            <div class="progress-wrap" aria-hidden="true">
              <div class="progress-bar" :style="{ width: `${overview.levelProgress}%` }" />
            </div>
            <p class="progress-text">
              <template v-if="overview.level >= 10">已达最高等级，继续探索非遗世界。</template>
              <template v-else>
                距离下一级还需 <strong>{{ Math.max(0, overview.nextLevelPoints - overview.points) }}</strong> 积分（进度 {{ overview.levelProgress }}%）
              </template>
            </p>
          </div>
        </div>

        <div class="section-head">
          <h2>勋章陈列</h2>
          <span>点亮 {{ earnedCount }} / {{ overview.badges.length }} 枚</span>
        </div>
        <div class="badge-grid">
          <div
            v-for="b in overview.badges"
            :key="b.code"
            :class="['cy-card badge-card', { earned: b.earnedAt }]"
            :title="b.description"
          >
            <div class="badge-seal">{{ sealFor(b.code, b.icon) }}</div>
            <h3>{{ b.name }}</h3>
            <p>{{ b.description }}</p>
            <span v-if="b.earnedAt" class="badge-date">{{ new Date(b.earnedAt).toLocaleDateString('zh-CN') }} 点亮</span>
            <span v-else class="badge-lock">未解锁</span>
          </div>
        </div>

        <div class="section-head">
          <h2>积分流水</h2>
          <div class="filter-tabs" role="tablist" aria-label="积分流水筛选">
            <button type="button" :class="{ active: logFilter === 'all' }" @click="logFilter = 'all'">全部</button>
            <button type="button" :class="{ active: logFilter === 'in' }" @click="logFilter = 'in'">收入</button>
            <button type="button" :class="{ active: logFilter === 'out' }" @click="logFilter = 'out'">支出</button>
          </div>
        </div>

        <CyEmptyState
          v-if="!filteredLogs.length"
          seal="账"
          title="暂无匹配的积分记录"
          variant="compact"
        />

        <ul v-else class="cy-card log-list">
          <li v-for="l in filteredLogs" :key="l.id">
            <div class="log-main">
              <strong class="log-reason">{{ l.reason }}</strong>
              <span class="log-meta">{{ formatDate(l.createdAt) }}</span>
            </div>
            <div :class="['log-points', l.points > 0 ? 'plus' : 'minus']">
              {{ l.points > 0 ? '+' : '' }}{{ l.points }}
            </div>
          </li>
        </ul>
      </template>
    </section>
  </div>
</template>

<style scoped>
.points-page {
  max-width: 940px;
  padding: 40px 0 80px;
}

.overview-card {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 28px;
  overflow: hidden;
  padding: 30px 32px;
  margin-bottom: 40px;
  border: 1px solid rgba(183, 137, 69, 0.35);
  border-radius: var(--radius-xs);
  background: var(--ink-deep);
  color: var(--cream);
}

.overview-card::before {
  position: absolute;
  inset: 0;
  background: radial-gradient(70% 80% at 95% 0%, rgba(183, 137, 69, 0.22), transparent 60%);
  content: '';
  pointer-events: none;
}

.level-seal,
.level-info {
  position: relative;
  z-index: 2;
}

.level-seal {
  display: flex;
  width: 92px;
  height: 92px;
  flex-shrink: 0;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--gold);
  background: var(--cinnabar);
  box-shadow: inset 0 0 0 3px rgba(248, 243, 231, 0.14);
}

.level-label {
  color: rgba(248, 243, 231, 0.72);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.level-seal strong {
  margin-top: 4px;
  font-family: var(--serif);
  font-size: 26px;
  font-weight: 600;
  line-height: 1;
}

.level-info {
  flex: 1;
  min-width: 240px;
}

.points-row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.points-big {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.points-big strong {
  color: var(--gold);
  font-family: var(--serif);
  font-size: 38px;
  font-weight: 600;
  line-height: 1;
}

.points-big span {
  color: var(--cream-dim);
  font-size: 13px;
}

.badge-summary {
  color: var(--cream-dim);
  font-size: 13px;
}

.badge-summary strong {
  color: var(--cream);
}

.progress-wrap {
  height: 6px;
  background: rgba(248, 243, 231, 0.14);
}

.progress-bar {
  height: 100%;
  background: linear-gradient(90deg, var(--gold), var(--cinnabar));
  transition: width var(--dur-slow) var(--ease-out);
}

.progress-text {
  margin: 10px 0 0;
  color: var(--cream-dim);
  font-size: 12px;
}

.progress-text strong {
  color: var(--gold);
}

.section-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
}

.section-head h2 {
  margin: 0;
  padding-left: 12px;
  border-left: 3px solid var(--cinnabar);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.section-head > span {
  color: var(--ink-3);
  font-size: 12px;
}

.badge-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(168px, 1fr));
  gap: 16px;
  margin-bottom: 40px;
}

.badge-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 22px 14px 18px;
  text-align: center;
  opacity: 0.56;
  transition: opacity var(--dur) ease, transform var(--dur) var(--ease-out), border-color var(--dur) ease;
}

.badge-card.earned {
  opacity: 1;
  border-color: var(--gold);
  background: linear-gradient(180deg, rgba(183, 137, 69, 0.08), var(--paper) 65%);
}

.badge-card.earned:hover {
  transform: translateY(-2px);
}

.badge-seal {
  display: grid;
  width: 48px;
  height: 48px;
  place-items: center;
  margin-bottom: 12px;
  border: 1px solid var(--border-strong);
  background: var(--bg);
  color: var(--dai-soft);
  font-family: var(--serif);
  font-size: 22px;
  transform: rotate(-3deg);
}

.badge-card.earned .badge-seal {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
  box-shadow: 0 6px 14px rgba(166, 75, 60, 0.2);
}

.badge-card h3 {
  margin: 0 0 6px;
  font-family: var(--serif);
  font-size: 15px;
  font-weight: 600;
}

.badge-card p {
  margin: 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.5;
}

.badge-date,
.badge-lock {
  margin-top: auto;
  padding-top: 10px;
  font-size: 11px;
  letter-spacing: 0.04em;
}

.badge-date {
  color: var(--gold-deep);
}

.badge-lock {
  color: var(--ink-3);
}

.filter-tabs {
  display: inline-flex;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
}

.filter-tabs button {
  padding: 5px 14px;
  border: none;
  border-right: 1px solid var(--line);
  background: transparent;
  color: var(--ink-2);
  font-size: 12px;
  cursor: pointer;
}

.filter-tabs button:last-child {
  border-right: 0;
}

.filter-tabs button.active {
  background: var(--ink-deep);
  color: var(--cream);
}

.log-list {
  margin: 0;
  padding: 0;
  list-style: none;
  overflow: hidden;
}

.log-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 15px 20px;
  border-top: 1px solid var(--line-soft);
}

.log-list li:first-child {
  border-top: 0;
}

.log-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.log-reason {
  color: var(--ink);
  font-size: 14px;
  font-weight: 500;
}

.log-meta {
  color: var(--ink-3);
  font-size: 12px;
}

.log-points {
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
  white-space: nowrap;
}

.log-points.plus {
  color: var(--jade);
}

.log-points.minus {
  color: var(--cinnabar);
}
</style>
