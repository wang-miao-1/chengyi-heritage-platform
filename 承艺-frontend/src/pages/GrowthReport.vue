<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import { fetchGrowthReport, type GrowthReport } from '@/api/growth'

const report = ref<GrowthReport | null>(null)
const loading = ref(true)
const errorMsg = ref('')
const maxMonthlyActivity = computed(() => Math.max(
  1,
  ...(report.value?.recentActivity.map((item) => item.totalCount) ?? [0]),
))
const isEmpty = computed(() => {
  if (!report.value) return false
  const { learning, works, ai, masterReviews } = report.value
  return learning.courseCount === 0
    && learning.startedChapterCount === 0
    && learning.noteCount === 0
    && learning.practiceCount === 0
    && works.totalCount === 0
    && ai.reviewCount === 0
    && masterReviews.reviewCount === 0
})

function errorText(error: unknown) {
  return axios.isAxiosError(error)
    ? error.response?.data?.message ?? '成长报告加载失败，请稍后重试'
    : '成长报告加载失败，请稍后重试'
}

async function load() {
  if (loading.value && report.value) return
  loading.value = true
  errorMsg.value = ''
  try {
    report.value = await fetchGrowthReport()
  } catch (error) {
    errorMsg.value = errorText(error)
  } finally {
    loading.value = false
  }
}

function percent(value: number) {
  return Math.min(100, Math.max(0, value))
}

function score(value: number | null) {
  return value == null ? '暂无评分' : `${value} 分`
}

function fullMonth(value: string) {
  const [year, month] = value.split('-')
  return `${year} 年 ${Number(month)} 月`
}

function shortMonth(value: string) {
  return `${Number(value.split('-')[1])} 月`
}

function formatGeneratedAt(value: string) {
  const [date, time] = value.split('T')
  return `${date}${time ? ` ${time.slice(0, 8)}` : ''}`
}

onMounted(() => void load())
</script>

<template>
  <div class="growth-page">
    <PageHero
      eyebrow="成长 / GROWTH REPORT"
      title="个人成长报告"
      description="汇总课程学习、笔记练习、作品展出与真实评分记录，用可核对的数据看见每一步积累。"
    >
      <p class="hero-note">客观记录统计与固定规则建议，不是 AI 分析，也不替代传承人评价。</p>
    </PageHero>

    <div class="cy-container report-body">
      <div v-if="loading && !report" class="loading-state" aria-busy="true">
        <div class="cy-skeleton loading-block" />
        <p>正在汇总你的真实学习与创作记录…</p>
      </div>

      <div v-else-if="!report" class="error-state" role="alert">
        <p class="eyebrow">暂时无法生成</p>
        <h2>成长报告加载失败</h2>
        <p>{{ errorMsg || '请稍后重试。' }}</p>
        <button type="button" :disabled="loading" @click="load">重新加载</button>
      </div>

      <template v-else>
        <div class="report-meta">
          <span>数据生成于 <time :datetime="report.generatedAt">{{ formatGeneratedAt(report.generatedAt) }}</time></span>
          <button type="button" :disabled="loading" @click="load">{{ loading ? '更新中…' : '刷新数据' }}</button>
        </div>
        <p v-if="errorMsg" class="inline-error" role="alert">{{ errorMsg }}，当前展示上一次成功加载的数据。</p>

        <section v-if="isEmpty" class="empty-guide" aria-labelledby="empty-guide-title">
          <p class="eyebrow">从第一步开始</p>
          <h2 id="empty-guide-title">你的成长轨迹，等待第一条真实记录</h2>
          <p>完成一个课程章节、写下学习笔记、提交一次练习或上传作品后，这里会自动汇总对应数据。</p>
          <div>
            <RouterLink class="primary-link" to="/courses">开始学习课程</RouterLink>
            <RouterLink class="text-link" to="/studio">前往创作工作台 <span aria-hidden="true">→</span></RouterLink>
          </div>
        </section>

        <section class="report-section" aria-labelledby="learning-title">
          <header class="section-head">
            <div><p class="eyebrow">学习积累 / LEARNING</p><h2 id="learning-title">学习与练习</h2></div>
            <span>{{ report.learning.completedCourseCount }} / {{ report.learning.courseCount }} 门课程已完成</span>
          </header>
          <div class="learning-grid">
            <div class="completion-card">
              <span>章节完成率</span>
              <strong>{{ report.learning.chapterCompletionRate }}<small>%</small></strong>
              <div
                class="progress-track"
                role="progressbar"
                aria-label="已学习课程的章节完成率"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="report.learning.chapterCompletionRate"
              >
                <i :style="{ width: `${percent(report.learning.chapterCompletionRate)}%` }" />
              </div>
              <p>已完成 {{ report.learning.completedChapterCount }} / {{ report.learning.totalChapterCount }} 个已关联章节</p>
            </div>
            <dl class="metric-grid">
              <div><dt>开始学习的章节</dt><dd>{{ report.learning.startedChapterCount }}<small>个</small></dd></div>
              <div><dt>已完成章节</dt><dd>{{ report.learning.completedChapterCount }}<small>个</small></dd></div>
              <div><dt>学习笔记</dt><dd>{{ report.learning.noteCount }}<small>篇</small></dd></div>
              <div><dt>章节练习</dt><dd>{{ report.learning.practiceCount }}<small>次</small></dd></div>
            </dl>
          </div>
        </section>

        <section class="report-section" aria-labelledby="works-title">
          <header class="section-head">
            <div><p class="eyebrow">作品与反馈 / WORKS & REVIEWS</p><h2 id="works-title">创作、展出与评分</h2></div>
            <span>所有分数均来自已完成的真实点评或复核记录</span>
          </header>
          <div class="review-grid">
            <article class="review-card work-card">
              <h3>作品展出</h3>
              <div class="work-numbers">
                <div><strong>{{ report.works.totalCount }}</strong><span>作品总数</span></div>
                <div><strong>{{ report.works.exhibitedCount }}</strong><span>已展出作品</span></div>
              </div>
              <div class="rate-row"><span>展出率</span><strong>{{ report.works.exhibitionRate }}%</strong></div>
              <div class="progress-track" aria-hidden="true"><i :style="{ width: `${percent(report.works.exhibitionRate)}%` }" /></div>
              <p>展出率 = 已展出作品数 ÷ 作品总数；没有作品时计为 0。</p>
            </article>

            <article class="review-card">
              <h3>AI 点评记录</h3>
              <dl class="score-list">
                <div><dt>有效评分次数</dt><dd>{{ report.ai.reviewCount }} 次</dd></div>
                <div><dt>平均得分</dt><dd>{{ score(report.ai.averageScore) }}</dd></div>
                <div><dt>最高得分</dt><dd>{{ score(report.ai.bestScore) }}</dd></div>
              </dl>
              <p>仅汇总已成功解析总分的 AI 点评结果。</p>
            </article>

            <article class="review-card">
              <h3>传承人复核</h3>
              <dl class="score-list">
                <div><dt>有总分的复核</dt><dd>{{ report.masterReviews.reviewCount }} 次</dd></div>
                <div><dt>复核平均得分</dt><dd>{{ score(report.masterReviews.averageScore) }}</dd></div>
              </dl>
              <p>传承人复核与 AI 点评分别统计，不混合计算。</p>
            </article>
          </div>
        </section>

        <section class="report-section" aria-labelledby="trend-title">
          <header class="section-head">
            <div><p class="eyebrow">近 6 个月 / ACTIVITY</p><h2 id="trend-title">月度活动趋势</h2></div>
            <span>按后端返回的自然月记录统计</span>
          </header>
          <div v-if="report.recentActivity.length" class="trend-chart" aria-label="近六个月各类活动总次数柱状图">
            <div v-for="month in report.recentActivity" :key="month.month" class="month-column">
              <span class="month-total">{{ month.totalCount }}</span>
              <div class="bar-track">
                <i
                  :style="{ height: `${(month.totalCount / maxMonthlyActivity) * 100}%` }"
                  :title="`${fullMonth(month.month)}：共 ${month.totalCount} 次记录`"
                />
              </div>
              <time :datetime="month.month">{{ shortMonth(month.month) }}</time>
            </div>
          </div>
          <div v-else class="empty-inline">暂无近 6 个月活动数据。</div>
          <p class="chart-note">柱高表示当月学习、笔记、练习、作品、AI 点评与传承人复核记录次数之和，不代表能力或评分变化。</p>

          <div v-if="report.recentActivity.length" class="table-wrap">
            <table>
              <caption>近 6 个月活动明细</caption>
              <thead><tr><th scope="col">月份</th><th scope="col">学习</th><th scope="col">笔记</th><th scope="col">练习</th><th scope="col">作品</th><th scope="col">AI 点评</th><th scope="col">传承人复核</th><th scope="col">合计</th></tr></thead>
              <tbody>
                <tr v-for="month in report.recentActivity" :key="month.month">
                  <th scope="row">{{ fullMonth(month.month) }}</th>
                  <td>{{ month.learningCount }}</td><td>{{ month.noteCount }}</td><td>{{ month.practiceCount }}</td>
                  <td>{{ month.workCount }}</td><td>{{ month.aiReviewCount }}</td><td>{{ month.masterReviewCount }}</td>
                  <td><strong>{{ month.totalCount }}</strong></td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <section class="report-section suggestions-section" aria-labelledby="suggestions-title">
          <header class="section-head">
            <div><p class="eyebrow">固定规则建议 / NEXT STEPS</p><h2 id="suggestions-title">下一步可以做什么</h2></div>
          </header>
          <p class="suggestion-note">以下内容直接来自服务端固定规则，依据上述计数与阈值生成；它不是 AI 分析，不构成能力评价或传承人意见。</p>
          <ol v-if="report.suggestions.length" class="suggestion-list">
            <li v-for="(suggestion, index) in report.suggestions" :key="`${index}-${suggestion}`">
              <span>{{ String(index + 1).padStart(2, '0') }}</span><p>{{ suggestion }}</p>
            </li>
          </ol>
          <p v-else class="empty-inline">当前没有规则建议，可继续保持学习与创作记录。</p>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.hero-note {
  margin: 20px 0 0;
  color: var(--gold);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.report-body {
  padding-block: clamp(40px, 5vw, 64px) clamp(64px, 8vw, 96px);
}

.loading-state {
  min-height: 320px;
  text-align: center;
}

.loading-block {
  height: 180px;
}

.loading-state p {
  color: var(--ink-3);
  font-size: 12px;
}

.error-state {
  display: grid;
  min-height: 320px;
  place-content: center;
  justify-items: start;
}

.error-state h2,
.empty-guide h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 600;
}

.error-state > p:not(.eyebrow) {
  color: var(--cinnabar);
  font-size: 13px;
}

.error-state button,
.report-meta button {
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: transparent;
  color: var(--ink);
  font-size: 12px;
  cursor: pointer;
}

.report-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 32px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 11px;
}

.inline-error {
  margin: -16px 0 28px;
  color: var(--cinnabar);
  font-size: 12px;
}

.empty-guide {
  margin-bottom: clamp(44px, 6vw, 68px);
  padding: clamp(26px, 4vw, 40px);
  border: 1px solid var(--hair);
  background: rgba(252, 250, 245, 0.55);
}

.empty-guide > p:not(.eyebrow) {
  max-width: 62ch;
  margin: 14px 0 24px;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.9;
}

.empty-guide > div {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 20px;
}

.primary-link {
  display: inline-flex;
  min-height: 40px;
  align-items: center;
  padding: 0 20px;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.primary-link:hover {
  background: var(--cinnabar);
}

.text-link {
  padding-bottom: 3px;
  border-bottom: 1px solid var(--hair);
  color: var(--gold-deep);
  font-size: 12px;
}

.report-section {
  margin-top: clamp(44px, 6vw, 68px);
}

.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 22px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
}

.eyebrow {
  margin: 0 0 7px;
  color: var(--gold-deep);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.22em;
}

.section-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(22px, 2.6vw, 28px);
  font-weight: 600;
}

.section-head > span {
  max-width: 40ch;
  color: var(--ink-3);
  font-size: 10px;
  line-height: 1.7;
  text-align: right;
}

.learning-grid {
  display: grid;
  grid-template-columns: minmax(220px, 0.8fr) minmax(0, 1.6fr);
  gap: clamp(28px, 5vw, 64px);
}

.completion-card > span {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.completion-card > strong {
  display: block;
  margin: 8px 0 14px;
  font-family: var(--serif);
  font-size: 48px;
  font-weight: 600;
  line-height: 1;
}

.completion-card > strong small {
  margin-left: 3px;
  font-size: 20px;
}

.progress-track {
  height: 3px;
  overflow: hidden;
  background: var(--line-soft);
}

.progress-track i {
  display: block;
  height: 100%;
  background: var(--gold);
}

.completion-card p,
.review-card > p,
.chart-note {
  margin: 12px 0 0;
  color: var(--ink-3);
  font-size: 10px;
  line-height: 1.8;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin: 0;
  border-top: 1px solid var(--hair);
  border-left: 1px solid var(--hair);
}

.metric-grid > div {
  padding: 20px;
  border-right: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.metric-grid dt {
  color: var(--ink-3);
  font-size: 11px;
}

.metric-grid dd {
  margin: 8px 0 0;
  font-family: var(--serif);
  font-size: 28px;
  line-height: 1;
}

.metric-grid dd small {
  margin-left: 5px;
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 10px;
}

.review-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr 1fr;
  gap: clamp(20px, 3vw, 32px);
}

.review-card {
  min-width: 0;
  padding: 22px;
  border: 1px solid var(--hair);
  background: rgba(252, 250, 245, 0.42);
}

.review-card h3 {
  margin: 0 0 20px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.work-numbers {
  display: flex;
  gap: 32px;
  margin-bottom: 18px;
}

.work-numbers > div {
  display: flex;
  flex-direction: column;
}

.work-numbers strong {
  font-family: var(--serif);
  font-size: 30px;
  font-weight: 600;
  line-height: 1.2;
}

.work-numbers span,
.rate-row > span {
  color: var(--ink-3);
  font-size: 10px;
}

.rate-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 7px;
}

.rate-row strong {
  color: var(--gold-deep);
  font-size: 13px;
}

.score-list {
  display: grid;
  gap: 11px;
  margin: 0;
}

.score-list > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 9px;
  border-bottom: 1px solid var(--hair);
}

.score-list dt {
  color: var(--ink-3);
  font-size: 11px;
}

.score-list dd {
  margin: 0;
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
  text-align: right;
}

.trend-chart {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: clamp(12px, 3vw, 32px);
  height: 240px;
  padding: 18px 20px 0;
  border-bottom: 1px solid var(--hair);
  background: linear-gradient(to bottom, transparent 24.8%, var(--hair) 25%, transparent 25.2%, transparent 49.8%, var(--hair) 50%, transparent 50.2%, transparent 74.8%, var(--hair) 75%, transparent 75.2%);
}

.month-column {
  display: grid;
  min-width: 0;
  grid-template-rows: 20px minmax(0, 1fr) 30px;
  justify-items: center;
  gap: 5px;
}

.month-total {
  color: var(--ink-3);
  font-size: 10px;
  font-variant-numeric: tabular-nums;
}

.bar-track {
  display: flex;
  width: min(42px, 70%);
  height: 100%;
  align-items: flex-end;
}

.bar-track i {
  display: block;
  width: 100%;
  min-height: 0;
  background: var(--dai);
  transition: height var(--dur-slow) var(--ease-out);
}

.month-column:nth-child(even) .bar-track i {
  background: var(--gold-deep);
}

.month-column time {
  align-self: center;
  color: var(--ink-3);
  font-size: 10px;
  white-space: nowrap;
}

.chart-note {
  margin-bottom: 20px;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 720px;
  border-collapse: collapse;
  font-size: 11px;
  text-align: right;
}

caption {
  padding-bottom: 8px;
  color: var(--ink-3);
  font-size: 10px;
  text-align: left;
}

th,
td {
  padding: 11px 10px;
  border-bottom: 1px solid var(--hair);
  font-variant-numeric: tabular-nums;
}

thead th {
  color: var(--ink-3);
  font-size: 10px;
  font-weight: 400;
}

th:first-child {
  padding-left: 0;
  text-align: left;
}

tbody th {
  font-weight: 400;
  white-space: nowrap;
}

.suggestion-note {
  max-width: 76ch;
  margin: 0 0 20px;
  color: var(--ink-3);
  font-size: 11px;
  line-height: 1.85;
}

.suggestion-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 clamp(24px, 4vw, 48px);
  margin: 0;
  padding: 0;
  list-style: none;
}

.suggestion-list li {
  display: grid;
  grid-template-columns: 28px minmax(0, 1fr);
  gap: 12px;
  padding: 16px 0;
  border-top: 1px solid var(--hair);
}

.suggestion-list li > span {
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 13px;
}

.suggestion-list p {
  margin: 0;
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.8;
}

.empty-inline {
  padding: 24px 0;
  color: var(--ink-3);
  font-size: 12px;
  text-align: center;
}

@media (max-width: 900px) {
  .review-grid {
    grid-template-columns: 1fr 1fr;
  }

  .work-card {
    grid-column: 1 / -1;
  }
}

@media (max-width: 680px) {
  .section-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }

  .section-head > span {
    text-align: left;
  }

  .learning-grid,
  .review-grid,
  .suggestion-list {
    grid-template-columns: 1fr;
  }

  .work-card {
    grid-column: auto;
  }

  .trend-chart {
    gap: 8px;
    height: 210px;
    padding-inline: 4px;
  }

  .bar-track {
    width: min(30px, 72%);
  }

  .report-meta {
    align-items: flex-start;
  }
}

@media (max-width: 420px) {
  .metric-grid {
    grid-template-columns: 1fr;
  }

  .review-card {
    padding: 18px;
  }

  .month-column time {
    font-size: 9px;
  }
}
</style>
