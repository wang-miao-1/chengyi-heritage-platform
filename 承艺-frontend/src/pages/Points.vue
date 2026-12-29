<script setup lang="ts">
import { onMounted, ref } from 'vue'
import PageHero from '@/components/PageHero.vue'
import { fetchPointsOverview, fetchPointLogs, type PointsOverview, type PointLog } from '@/api/points'

const overview = ref<PointsOverview | null>(null)
const logs = ref<PointLog[]>([])
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [ov, lg] = await Promise.all([fetchPointsOverview(), fetchPointLogs()])
    overview.value = ov
    logs.value = lg
  } catch {
    error.value = '加载失败'
  } finally {
    loading.value = false
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

onMounted(load)
</script>

<template>
  <PageHero title="积分与勋章" subtitle="记录你的传承之路，解锁专属荣誉" />
  <section class="cy-container points-page">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <div v-if="loading" class="empty">加载中…</div>
    <template v-else-if="overview">
      <div class="overview-card">
        <div class="level-section">
          <div class="level-circle">
            <span class="level-num">Lv.{{ overview.level }}</span>
          </div>
          <div class="level-info">
            <div class="points-big">{{ overview.points }} <span>积分</span></div>
            <div class="progress-wrap">
              <div class="progress-bar" :style="{ width: overview.levelProgress + '%' }"></div>
            </div>
            <p class="progress-text">
              距离下一级还需 {{ Math.max(0, overview.nextLevelPoints - overview.points) }} 积分
            </p>
          </div>
        </div>
      </div>

      <h2 class="section-title">勋章墙</h2>
      <div class="badge-grid">
        <div
          v-for="b in overview.badges"
          :key="b.code"
          :class="['badge', { earned: b.earnedAt }]"
          :title="b.description"
        >
          <div class="badge-icon">{{ b.icon?.charAt(0) || '★' }}</div>
          <div class="badge-name">{{ b.name }}</div>
          <div class="badge-desc">{{ b.description }}</div>
          <div v-if="b.earnedAt" class="badge-date">{{ formatDate(b.earnedAt) }}</div>
        </div>
      </div>

      <h2 class="section-title">积分记录</h2>
      <div v-if="!logs.length" class="empty">暂无积分记录</div>
      <ul v-else class="log-list">
        <li v-for="l in logs" :key="l.id">
          <div class="log-reason">{{ l.reason }}</div>
          <div class="log-meta">{{ formatDate(l.createdAt) }}</div>
          <div :class="['log-points', l.points > 0 ? 'plus' : 'minus']">
            {{ l.points > 0 ? '+' : '' }}{{ l.points }}
          </div>
        </li>
      </ul>
    </template>
  </section>
</template>

<style scoped>
.points-page { padding: 32px 0 64px; max-width: 900px; }
.overview-card {
  border: 1px solid var(--line);
  border-radius: 16px;
  background: linear-gradient(135deg, var(--paper) 0%, var(--paper-2) 100%);
  padding: 28px;
  margin-bottom: 32px;
}
.level-section { display: flex; align-items: center; gap: 28px; }
.level-circle {
  width: 96px; height: 96px;
  border-radius: 50%;
  background: var(--cinnabar);
  color: #fff;
  display: grid; place-items: center;
  font-size: 22px; font-weight: 700;
  flex-shrink: 0;
  box-shadow: 0 6px 20px rgba(196, 78, 58, 0.25);
}
.level-info { flex: 1; }
.points-big { font-size: 28px; font-weight: 700; color: var(--cinnabar); margin-bottom: 12px; }
.points-big span { font-size: 14px; color: var(--dai); font-weight: 400; }
.progress-wrap {
  height: 10px;
  background: var(--line-soft);
  border-radius: 5px;
  overflow: hidden;
}
.progress-bar {
  height: 100%;
  background: linear-gradient(90deg, var(--gold), var(--cinnabar));
  border-radius: 5px;
  transition: width var(--dur) ease;
}
.progress-text { margin: 8px 0 0; font-size: 13px; color: var(--dai-soft); }
.section-title { font-size: 18px; margin: 0 0 16px; padding-bottom: 8px; border-bottom: 1px solid var(--line-soft); }
.badge-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 16px;
  margin-bottom: 32px;
}
.badge {
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 18px 12px;
  text-align: center;
  background: var(--paper);
  opacity: 0.45;
  transition: opacity var(--dur) ease, transform var(--dur) ease;
}
.badge.earned { opacity: 1; border-color: var(--gold); }
.badge.earned:hover { transform: translateY(-3px); }
.badge-icon {
  width: 48px; height: 48px;
  border-radius: 50%;
  background: var(--paper-2);
  color: var(--dai);
  display: grid; place-items: center;
  font-size: 22px;
  margin: 0 auto 10px;
}
.badge.earned .badge-icon { background: var(--gold); color: #fff; }
.badge-name { font-size: 14px; font-weight: 600; margin-bottom: 4px; }
.badge-desc { font-size: 12px; color: var(--dai-soft); line-height: 1.4; }
.badge-date { font-size: 11px; color: var(--cinnabar); margin-top: 6px; }
.log-list { list-style: none; padding: 0; margin: 0; }
.log-list li {
  display: flex; align-items: center; gap: 16px;
  padding: 14px 0;
  border-bottom: 1px solid var(--line-soft);
}
.log-reason { flex: 1; font-size: 14px; }
.log-meta { font-size: 12px; color: var(--dai-soft); }
.log-points { font-weight: 700; font-size: 16px; min-width: 60px; text-align: right; }
.log-points.plus { color: #2e7d32; }
.log-points.minus { color: var(--cinnabar); }
.empty { padding: 32px; text-align: center; color: var(--dai-soft); }
</style>
