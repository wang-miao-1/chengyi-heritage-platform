<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchLeaderboard, type LeaderboardEntry, type LeaderboardType } from '@/api/leaderboard'

const type = ref<LeaderboardType>('points')
const entries = ref<LeaderboardEntry[]>([])
const loading = ref(true)
const error = ref('')

const tabs: { key: LeaderboardType; label: string; unit: string }[] = [
  { key: 'points', label: '积分榜', unit: '积分' },
  { key: 'works', label: '作品榜', unit: '作品' },
  { key: 'followers', label: '粉丝榜', unit: '粉丝' },
]

const unit = computed(() => tabs.find((t) => t.key === type.value)?.unit ?? '')
const podium = computed(() => entries.value.slice(0, 3))
const rest = computed(() => entries.value.slice(3))
const topValue = computed(() => Math.max(1, entries.value[0]?.value ?? 1))

const medalLabel: Record<number, string> = { 1: '甲', 2: '乙', 3: '丙' }
const rankName: Record<number, string> = { 1: '魁首', 2: '亚元', 3: '探花' }

async function load() {
  loading.value = true
  error.value = ''
  try {
    entries.value = await fetchLeaderboard(type.value, 20)
  } catch {
    error.value = '排行榜加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

watch(type, load)
onMounted(load)
</script>

<template>
  <div>
    <PageHero
      eyebrow="榜单 / RANKING"
      title="艺林排行榜"
      description="记录在非遗学习、作品创作与社区交流中持续前行的研习者。点击任意用户可查看其成长档案。"
    />

    <section class="cy-container leaderboard-page">
      <div class="tabs" role="tablist" aria-label="榜单类型">
        <button
          v-for="t in tabs"
          :key="t.key"
          type="button"
          role="tab"
          :aria-selected="type === t.key"
          :class="['tab', { active: type === t.key }]"
          @click="type = t.key"
        >
          {{ t.label }}
        </button>
      </div>

      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="list" :count="6" />

      <CyEmptyState v-else-if="!entries.length" seal="榜" title="暂无上榜数据" description="参与课程学习、发布作品或互动即可上榜。" />

      <template v-else>
        <div v-if="podium.length" class="podium">
          <RouterLink
            v-for="e in podium"
            :key="e.userId"
            :to="`/portfolio/${e.userId}`"
            class="cy-card podium-card"
            :class="`rank-${e.rank}`"
          >
            <span class="podium-seal">{{ medalLabel[e.rank] || e.rank }}</span>
            <span class="podium-label">{{ rankName[e.rank] || `第 ${e.rank} 名` }}</span>
            <div class="podium-avatar">{{ e.nickname?.charAt(0) || '承' }}</div>
            <h3>{{ e.nickname || '承艺用户' }}</h3>
            <span v-if="e.level != null" class="level-tag">Lv.{{ e.level }}</span>
            <div class="podium-score">
              <strong>{{ e.value }}</strong>
              <small>{{ unit }}</small>
            </div>
          </RouterLink>
        </div>

        <ul v-if="rest.length" class="cy-card rank-list">
          <li v-for="e in rest" :key="e.userId">
            <span class="rank-no">{{ String(e.rank).padStart(2, '0') }}</span>
            <div class="rank-avatar">{{ e.nickname?.charAt(0) || '承' }}</div>
            <div class="rank-info">
              <div class="rank-head">
                <RouterLink :to="`/portfolio/${e.userId}`" class="rank-name">
                  {{ e.nickname || '承艺用户' }}
                </RouterLink>
                <span v-if="e.level != null" class="level-tag">Lv.{{ e.level }}</span>
              </div>
              <span class="rank-bar" aria-hidden="true">
                <i :style="{ width: `${Math.max(4, (e.value / topValue) * 100)}%` }" />
              </span>
            </div>
            <span class="rank-value">
              {{ e.value }} <small>{{ unit }}</small>
            </span>
          </li>
        </ul>
      </template>
    </section>
  </div>
</template>

<style scoped>
.leaderboard-page {
  max-width: 860px;
  padding: 40px 0 80px;
}

.tabs {
  display: inline-flex;
  width: 100%;
  margin-bottom: 28px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
}

.tab {
  flex: 1;
  padding: 12px 16px;
  border: none;
  border-right: 1px solid var(--line);
  background: transparent;
  color: var(--ink-2);
  font-family: var(--serif);
  font-size: 16px;
  letter-spacing: 0.08em;
  cursor: pointer;
}

.tab:last-child {
  border-right: 0;
}

.tab.active {
  background: var(--ink-deep);
  color: var(--cream);
}

.podium {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
  margin-bottom: 24px;
}

.podium-card {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 26px 18px 22px;
  color: inherit;
  text-align: center;
  transition: transform var(--dur) var(--ease-out), border-color var(--dur) ease, box-shadow var(--dur) var(--ease-out);
}

.podium-card:hover {
  box-shadow: var(--shadow-soft);
  transform: translateY(-3px);
}

.podium-card.rank-1 {
  border-color: var(--gold);
  background: linear-gradient(180deg, rgba(183, 137, 69, 0.12), var(--paper) 60%);
}

.podium-card.rank-2 {
  border-color: var(--dai-soft);
}

.podium-card.rank-3 {
  border-color: var(--cinnabar-soft);
}

.podium-seal {
  position: absolute;
  top: 12px;
  left: 12px;
  display: grid;
  width: 26px;
  height: 26px;
  place-items: center;
  background: var(--dai);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 13px;
}

.rank-1 .podium-seal {
  background: var(--gold);
  color: var(--ink-deep);
}

.rank-3 .podium-seal {
  background: var(--cinnabar);
}

.podium-label {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
  margin-bottom: 14px;
}

.podium-avatar {
  display: grid;
  width: 56px;
  height: 56px;
  place-items: center;
  margin-bottom: 12px;
  border: 1px solid var(--border-strong);
  background: var(--paper-2);
  color: var(--ink);
  font-family: var(--serif);
  font-size: 22px;
}

.podium-card h3 {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.level-tag {
  padding: 2px 7px;
  background: var(--dai-tint);
  color: var(--dai);
  font-size: 11px;
  letter-spacing: 0.04em;
}

.podium-score {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin-top: 14px;
}

.podium-score strong {
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 28px;
  font-weight: 600;
  line-height: 1;
}

.podium-score small {
  color: var(--ink-3);
  font-size: 12px;
}

.rank-list {
  margin: 0;
  padding: 0;
  list-style: none;
  overflow: hidden;
}

.rank-list li {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 20px;
  border-top: 1px solid var(--line-soft);
}

.rank-list li:first-child {
  border-top: 0;
}

.rank-no {
  width: 28px;
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 15px;
  letter-spacing: 0.06em;
  text-align: center;
}

.rank-avatar {
  display: grid;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  place-items: center;
  background: var(--bg-deep);
  color: var(--ink);
  font-family: var(--serif);
  font-size: 15px;
}

.rank-info {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  gap: 8px;
}

.rank-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.rank-name {
  color: var(--ink);
  font-size: 14px;
  font-weight: 600;
}

.rank-name:hover {
  color: var(--cinnabar);
}

.rank-bar {
  display: block;
  width: 100%;
  height: 3px;
  background: var(--line-soft);
}

.rank-bar i {
  display: block;
  height: 100%;
  background: var(--dai);
}

.rank-value {
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
  white-space: nowrap;
}

.rank-value small {
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 12px;
  font-weight: 400;
}

@media (max-width: 640px) {
  .podium {
    grid-template-columns: 1fr;
  }
}
</style>
