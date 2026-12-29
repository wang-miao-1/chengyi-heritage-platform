<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { ECharts } from 'echarts/core'
import type { OperationsStats } from '@/api/admin-operations'

type EChartsBundle = typeof import('@/lib/charts')
let echartsReady: Promise<EChartsBundle> | null = null

const props = defineProps<{ stats: OperationsStats | null }>()

const contentChartEl = ref<HTMLElement | null>(null)
const auditChartEl = ref<HTMLElement | null>(null)
let contentChart: ECharts | null = null
let auditChart: ECharts | null = null

const dashboardCards = computed(() => {
  const s = props.stats
  if (!s) return []
  return [
    { label: '注册用户', value: s.userCount }, { label: '今日访问', value: s.todayVisitCount },
    { label: '今日访客', value: s.todayVisitorCount }, { label: '累计访问', value: s.totalVisitCount },
    { label: '累计访客', value: s.totalVisitorCount }, { label: '公开档案', value: `${s.publishedArchiveCount} / ${s.archiveCount}` },
    { label: '公开动态', value: `${s.publishedPostCount} / ${s.postCount}` }, { label: '课程', value: s.courseCount },
  ]
})

/** 图表库体积较大，进入看板时才加载，避免后台其他模块为它买单。 */
function loadEcharts(): Promise<EChartsBundle> {
  if (!echartsReady) {
    echartsReady = import('@/lib/charts')
  }
  return echartsReady
}

function resizeCharts() {
  contentChart?.resize()
  auditChart?.resize()
}

async function renderCharts() {
  const s = props.stats
  if (!s) return
  await nextTick()
  if (!contentChartEl.value || !auditChartEl.value) return
  const { echarts } = await loadEcharts()
  if (!contentChartEl.value || !auditChartEl.value) return
  contentChart?.dispose()
  auditChart?.dispose()
  contentChart = echarts.init(contentChartEl.value)
  auditChart = echarts.init(auditChartEl.value)
  contentChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['内容总量', '公开 / 通过'], bottom: 0 },
    grid: { left: 45, right: 20, top: 25, bottom: 55 },
    xAxis: { type: 'category', data: ['非遗档案', '用户作品', '社区动态'] },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '内容总量', type: 'bar', data: [s.archiveCount, s.workCount, s.postCount], itemStyle: { color: '#c8bda8' }, barMaxWidth: 42 },
      { name: '公开 / 通过', type: 'bar', data: [s.publishedArchiveCount, s.approvedWorkCount, s.publishedPostCount], itemStyle: { color: '#426b63' }, barMaxWidth: 42 },
    ],
  })
  auditChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      name: '作品审核状态', type: 'pie', radius: ['42%', '68%'], center: ['50%', '45%'],
      data: [
        { name: '已通过', value: s.approvedWorkCount, itemStyle: { color: '#426b63' } },
        { name: '待审核', value: s.pendingWorkCount, itemStyle: { color: '#b78945' } },
        { name: '其他 / 驳回', value: Math.max(0, s.workCount - s.approvedWorkCount - s.pendingWorkCount), itemStyle: { color: '#a34c3f' } },
      ],
      label: { formatter: '{b}：{c}' },
    }],
  })
}

/** 统计数据到达后再绘制图表，与父组件原有加载时序保持一致。 */
watch(() => props.stats, () => {
  void renderCharts()
}, { immediate: true })

onMounted(() => {
  window.addEventListener('resize', resizeCharts)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  contentChart?.dispose()
  auditChart?.dispose()
})
</script>

<template>
  <div v-if="stats" class="stats-grid">
    <div v-for="card in dashboardCards" :key="card.label" class="cy-card stat-card">
      <span>{{ card.label }}</span><strong>{{ card.value }}</strong>
    </div>
  </div>
  <div class="chart-grid">
    <section class="cy-card chart-card"><h3>内容发布概况</h3><div ref="contentChartEl" class="chart" /></section>
    <section class="cy-card chart-card"><h3>作品审核分布</h3><div ref="auditChartEl" class="chart" /></section>
  </div>
  <section v-if="stats" class="cy-card ai-summary">
    <div><span>AI 任务总量</span><strong>{{ stats.aiTaskCount }}</strong></div>
    <div><span>成功任务</span><strong>{{ stats.aiSuccessCount }}</strong></div>
    <div><span>任务成功率</span><strong>{{ stats.aiTaskCount ? `${Math.round(stats.aiSuccessCount / stats.aiTaskCount * 100)}%` : '—' }}</strong></div>
  </section>
</template>

<style scoped>
.stats-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.stat-card { padding: 17px 19px; display: flex; flex-direction: column; gap: 8px; }
.stat-card span { color: var(--dai-soft); font-size: 12px; }
.stat-card strong { font-family: var(--serif); font-size: 26px; font-weight: 500; }
.chart-grid { display: grid; grid-template-columns: 1.35fr 1fr; gap: 14px; margin-top: 14px; }
.chart-card { padding: 18px; min-width: 0; }
.chart-card h3 { margin: 0 0 10px; font-family: var(--serif); font-size: 17px; }
.chart { height: 300px; width: 100%; }
.ai-summary { margin-top: 14px; padding: 18px 24px; display: grid; grid-template-columns: repeat(3, 1fr); }
.ai-summary div { display: flex; flex-direction: column; gap: 6px; }
.ai-summary span { color: var(--dai-soft); font-size: 12px; }
.ai-summary strong { font-size: 24px; font-family: var(--serif); }
@media (max-width: 1100px) {
  .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .chart-grid { grid-template-columns: 1fr; }
}
@media (max-width: 800px) {
  .ai-summary { grid-template-columns: 1fr; gap: 14px; }
}
</style>
