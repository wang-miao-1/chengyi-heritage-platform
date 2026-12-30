<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import { fetchRegionStats, fetchRegionArchives, type RegionStat, type RegionArchive } from '@/api/heritageMap'
import { fileThumb } from '@/utils/image'
import { echarts } from '@/lib/charts'
import type { ECharts } from 'echarts/core'

const regions = ref<RegionStat[]>([])
const archives = ref<RegionArchive[]>([])
const activeRegion = ref<string | null>(null)
const regionQuery = ref('')
const loading = ref(true)
const detailLoading = ref(false)
const error = ref('')
const chartRef = ref<HTMLElement | null>(null)
let chart: ECharts | null = null

const totalArchives = computed(() =>
  regions.value.reduce((sum, item) => sum + item.archiveCount, 0),
)

const maxCount = computed(() =>
  regions.value.reduce((max, item) => Math.max(max, item.archiveCount), 1),
)

const filteredRegions = computed(() => {
  const q = regionQuery.value.trim().toLowerCase()
  if (!q) return regions.value
  return regions.value.filter((item) => item.region.toLowerCase().includes(q))
})

function renderChart() {
  if (!chartRef.value || !regions.value.length) return
  if (!chart) {
    chart = echarts.init(chartRef.value)
    chart.on('click', (params) => {
      if (params.name) void selectRegion(String(params.name))
    })
  }
  const sorted = [...regions.value].sort((a, b) => b.archiveCount - a.archiveCount).slice(0, 14)
  chart.setOption({
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#1d1a15',
      borderColor: '#b78945',
      textStyle: { color: '#f8f3e7', fontSize: 13 },
      formatter: (params: Array<{ name: string; value: number }>) => {
        const p = Array.isArray(params) ? params[0] : params
        return `${p.name}<br/>非遗档案：<b>${p.value}</b> 项（点击切换）`
      },
    },
    grid: { top: 20, right: 20, bottom: 38, left: 42 },
    xAxis: {
      type: 'category',
      data: sorted.map((item) => item.region),
      axisLine: { lineStyle: { color: '#ddd4c4' } },
      axisTick: { show: false },
      axisLabel: { color: '#46403a', fontSize: 12, interval: 0, rotate: sorted.length > 8 ? 24 : 0 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#e9e1d3', type: 'dashed' } },
      axisLabel: { color: '#6f675c', fontSize: 11 },
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 38,
        data: sorted.map((item) => ({
          value: item.archiveCount,
          itemStyle: {
            color: item.region === activeRegion.value ? '#a64b3c' : '#3f5560',
            borderRadius: [2, 2, 0, 0],
          },
        })),
        emphasis: { itemStyle: { color: '#a64b3c' } },
      },
    ],
  })
}

function handleResize() {
  chart?.resize()
}

async function loadRegions() {
  loading.value = true
  error.value = ''
  try {
    regions.value = await fetchRegionStats()
    if (regions.value.length) {
      await selectRegion(regions.value[0].region)
      await nextTick()
      renderChart()
    }
  } catch {
    error.value = '非遗地图数据加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function selectRegion(region: string) {
  activeRegion.value = region
  renderChart()
  detailLoading.value = true
  try {
    archives.value = await fetchRegionArchives(region)
  } catch {
    archives.value = []
  } finally {
    detailLoading.value = false
  }
}

watch(activeRegion, () => renderChart())

onMounted(() => {
  void loadRegions()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div>
    <PageHero
      eyebrow="典藏 / ATLAS"
      title="非遗地图"
      description="按地域分布可视化浏览散落各地的非遗技艺与传承脉络，点击图表柱条或左侧地区即可联动筛选。"
    >
      <div v-if="!loading && regions.length" class="hero-metrics">
        <div><span>覆盖地区</span><strong>{{ regions.length }}</strong></div>
        <div><span>已收录档案</span><strong>{{ totalArchives }}</strong></div>
        <div><span>当前查看</span><strong>{{ activeRegion || '—' }}</strong></div>
      </div>
    </PageHero>

    <section class="cy-container map-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <CySkeleton v-if="loading" variant="detail" />

      <CyEmptyState
        v-else-if="!regions.length"
        seal="图"
        title="暂无地域分布数据"
        description="非遗档案发布并标注地区后，将自动呈现在地图分布视图中。"
      >
        <RouterLink to="/archives" class="cy-btn">浏览非遗档案</RouterLink>
      </CyEmptyState>

      <template v-else>
        <div class="cy-card chart-card">
          <div class="chart-head">
            <div>
              <span class="chart-eyebrow">REGIONAL DISTRIBUTION</span>
              <h2>各地区档案分布</h2>
            </div>
            <span class="chart-hint">点击柱条快速切换对应地区</span>
          </div>
          <div ref="chartRef" class="region-chart" aria-label="各地区非遗档案分布柱状图" />
        </div>

        <div class="map-layout">
          <aside class="cy-card region-list">
            <div class="region-list-head">
              <h3>地区目录</h3>
              <input
                v-model="regionQuery"
                type="search"
                class="cy-field region-search"
                placeholder="筛选地区名称…"
                aria-label="筛选地区名称"
              />
            </div>
            <ul v-if="filteredRegions.length">
              <li
                v-for="r in filteredRegions"
                :key="r.region"
                :class="{ active: r.region === activeRegion }"
              >
                <button type="button" class="region-btn" @click="selectRegion(r.region)">
                  <span class="region-row">
                    <span class="region-name">{{ r.region }}</span>
                    <span class="region-count">{{ r.archiveCount }} 项</span>
                  </span>
                  <span class="region-bar" aria-hidden="true">
                    <i :style="{ width: `${Math.max(8, (r.archiveCount / maxCount) * 100)}%` }" />
                  </span>
                </button>
              </li>
            </ul>
            <p v-else class="region-empty">未找到匹配地区</p>
          </aside>

          <div class="archive-panel">
            <div class="panel-head">
              <h3>
                <span class="panel-accent" aria-hidden="true" />
                {{ activeRegion }} · 非遗档案
              </h3>
              <span v-if="!detailLoading" class="panel-count">共 {{ archives.length }} 项</span>
            </div>

            <CySkeleton v-if="detailLoading" variant="cards" :count="4" />

            <CyEmptyState
              v-else-if="!archives.length"
              seal="档"
              title="该地区暂无公开档案"
              variant="compact"
            />

            <div v-else class="archive-grid">
              <RouterLink
                v-for="a in archives"
                :key="a.id"
                :to="`/archives/${a.id}`"
                class="cy-card cy-card--hover archive-card"
              >
                <figure class="archive-thumb">
                  <img v-if="a.coverUrl" :src="fileThumb(a.coverUrl, 480)" :alt="a.name" loading="lazy" />
                  <span v-else class="thumb-placeholder">{{ a.name?.charAt(0) || '艺' }}</span>
                </figure>
                <div class="archive-body">
                  <div class="archive-tags">
                    <span v-if="a.craftType" class="tag-craft">{{ a.craftType }}</span>
                    <span v-if="a.heritageLevel" class="tag-level">{{ a.heritageLevel }}</span>
                  </div>
                  <h4>{{ a.name }}</h4>
                  <p v-if="a.intro">{{ a.intro }}</p>
                  <span class="card-more">查阅档案 →</span>
                </div>
              </RouterLink>
            </div>
          </div>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.hero-metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 28px 44px;
  margin-top: 24px;
}

.hero-metrics div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.hero-metrics span {
  color: var(--cream-dim);
  font-size: 11px;
  letter-spacing: 0.18em;
}

.hero-metrics strong {
  color: var(--cream);
  font-family: var(--serif);
  font-size: 26px;
  font-weight: 600;
  line-height: 1.1;
}

.map-page {
  padding: 40px 0 80px;
}

.chart-card {
  padding: 24px 26px 18px;
  margin-bottom: 28px;
}

.chart-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.chart-eyebrow {
  display: block;
  color: var(--gold-deep);
  font-size: 10px;
  letter-spacing: 0.24em;
  margin-bottom: 4px;
}

.chart-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.chart-hint {
  color: var(--ink-3);
  font-size: 12px;
}

.region-chart {
  width: 100%;
  height: 260px;
}

.map-layout {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 28px;
  align-items: start;
}

.region-list {
  overflow: hidden;
  position: sticky;
  top: calc(var(--header-h) + 20px);
}

.region-list-head {
  padding: 16px;
  border-bottom: 1px solid var(--line-soft);
  background: var(--paper-2);
}

.region-list-head h3 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
}

.region-search {
  padding: 7px 10px;
  font-size: 13px;
}

.region-list ul {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 520px;
  overflow-y: auto;
}

.region-list li {
  border-bottom: 1px solid var(--line-soft);
}

.region-list li:last-child {
  border-bottom: 0;
}

.region-btn {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: 7px;
  padding: 13px 16px;
  border: none;
  border-left: 3px solid transparent;
  background: transparent;
  color: var(--ink-2);
  text-align: left;
  cursor: pointer;
}

.region-btn:hover {
  background: var(--paper-2);
}

.region-list li.active .region-btn {
  border-left-color: var(--cinnabar);
  background: var(--cinnabar-tint);
  color: var(--cinnabar-deep);
}

.region-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 14px;
}

.region-name {
  font-weight: 500;
}

.region-count {
  color: var(--ink-3);
  font-size: 12px;
}

.region-bar {
  display: block;
  width: 100%;
  height: 3px;
  background: var(--line-soft);
}

.region-bar i {
  display: block;
  height: 100%;
  background: var(--dai);
  transition: width var(--dur-slow) var(--ease-out);
}

.region-list li.active .region-bar i {
  background: var(--cinnabar);
}

.region-empty {
  margin: 0;
  padding: 28px 16px;
  color: var(--ink-3);
  font-size: 13px;
  text-align: center;
}

.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
}

.panel-head h3 {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
}

.panel-accent {
  display: inline-block;
  width: 3px;
  height: 18px;
  background: var(--cinnabar);
}

.panel-count {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.archive-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  gap: 20px;
}

.archive-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  color: inherit;
}

.archive-thumb {
  margin: 0;
  aspect-ratio: 4 / 3;
  background: var(--bg-deep);
  display: grid;
  place-items: center;
  overflow: hidden;
}

.archive-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 600ms var(--ease-out);
}

.archive-card:hover .archive-thumb img {
  transform: scale(1.04);
}

.thumb-placeholder {
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 36px;
}

.archive-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  padding: 16px;
}

.archive-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}

.archive-tags span {
  padding: 2px 8px;
  border-radius: 2px;
  font-size: 11px;
  letter-spacing: 0.06em;
}

.tag-craft {
  background: var(--dai-tint);
  color: var(--dai);
}

.tag-level {
  background: var(--cinnabar-tint);
  color: var(--cinnabar);
}

.archive-body h4 {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
  line-height: 1.35;
}

.archive-card:hover h4 {
  color: var(--cinnabar);
}

.archive-body p {
  display: -webkit-box;
  margin: 0 0 12px;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-more {
  margin-top: auto;
  color: var(--cinnabar);
  font-size: 12px;
  letter-spacing: 0.08em;
}

@media (max-width: 900px) {
  .map-layout {
    grid-template-columns: 1fr;
  }

  .region-list {
    position: static;
  }
}
</style>
