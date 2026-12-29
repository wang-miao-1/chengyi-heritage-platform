<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import PageHero from '@/components/PageHero.vue'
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

const unit = ref('积分')

async function load() {
  loading.value = true
  error.value = ''
  try {
    entries.value = await fetchLeaderboard(type.value, 20)
    unit.value = tabs.find((t) => t.key === type.value)?.unit ?? ''
  } catch {
    error.value = '排行榜加载失败'
  } finally {
    loading.value = false
  }
}

function medal(rank: number) {
  return rank === 1 ? '🥇' : rank === 2 ? '🥈' : rank === 3 ? '🥉' : String(rank)
}

watch(type, load)
onMounted(load)
</script>

<template>
  <PageHero title="排行榜" subtitle="看看谁在传承路上走得更远" />
  <section class="cy-container leaderboard-page">
    <div class="tabs">
      <button
        v-for="t in tabs"
        :key="t.key"
        :class="['tab', { active: type === t.key }]"
        @click="type = t.key"
      >{{ t.label }}</button>
    </div>

    <p v-if="error" class="cy-error">{{ error }}</p>
    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="!entries.length" class="empty">暂无数据</div>
    <ul v-else class="rank-list">
      <li v-for="e in entries" :key="e.userId" :class="{ top: e.rank <= 3 }">
        <span class="rank-no">{{ medal(e.rank) }}</span>
        <div class="rank-avatar">{{ e.nickname?.charAt(0) || '?' }}</div>
        <div class="rank-info">
          <span class="rank-name">{{ e.nickname }}</span>
          <span v-if="e.level != null" class="rank-level">Lv.{{ e.level }}</span>
        </div>
        <span class="rank-value">{{ e.value }} <small>{{ unit }}</small></span>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.leaderboard-page { padding: 32px 0 64px; max-width: 760px; }
.tabs { display: flex; gap: 10px; margin-bottom: 20px; }
.tab {
  flex: 1;
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--paper);
  font-size: 15px;
  cursor: pointer;
  transition: all var(--dur) ease;
}
.tab.active { background: var(--cinnabar); color: #fff; border-color: var(--cinnabar); }
.rank-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 8px; }
.rank-list li {
  display: flex; align-items: center; gap: 14px;
  padding: 14px 18px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
}
.rank-list li.top { border-color: var(--gold); background: rgba(212, 166, 58, 0.05); }
.rank-no { width: 34px; text-align: center; font-size: 18px; font-weight: 700; color: var(--dai-soft); }
.rank-list li.top .rank-no { font-size: 22px; }
.rank-avatar {
  width: 40px; height: 40px; border-radius: 50%;
  background: var(--cinnabar); color: #fff;
  display: grid; place-items: center; font-size: 15px;
}
.rank-info { flex: 1; display: flex; align-items: center; gap: 10px; }
.rank-name { font-weight: 600; font-size: 15px; color: inherit; text-decoration: none; }
.rank-name:hover { color: var(--cinnabar); }
.rank-level { font-size: 11px; padding: 2px 8px; border-radius: 10px; background: var(--paper-2); color: var(--dai); }
.rank-value { font-size: 18px; font-weight: 700; color: var(--cinnabar); }
.rank-value small { font-size: 12px; font-weight: 400; color: var(--dai-soft); }
.empty { padding: 48px; text-align: center; color: var(--dai-soft); }
</style>
