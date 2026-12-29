<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { fetchPortfolio, fetchPortfolioWorks, type Portfolio, type PortfolioBadge } from '@/api/portfolio'
import { fileThumb } from '@/utils/image'
import { useAuthStore } from '@/stores/auth'
import PageHero from '@/components/PageHero.vue'
import type { Work } from '@/api/work'

const route = useRoute()
const auth = useAuthStore()
const profile = ref<Portfolio | null>(null)
const works = ref<Work[]>([])
const loading = ref(true)
const loadingMore = ref(false)
const errorMsg = ref('')
const page = ref(1)
const pageSize = 12
const roleLabels: Record<string, string> = { LEARNER: '学习者', MASTER: '传承人', ADMIN: '平台管理员' }
const tagLabels: Record<string, string> = { MASTER_ORIGINAL: '大师原作', AI_INNOVATION: 'AI 创新', LEARNER_PRACTICE: '学员练习' }
const userId = computed(() => Number(route.params.id))
const isSelf = computed(() => auth.user?.id === userId.value)
const earnedCount = computed(() => profile.value?.badges.filter((badge) => badge.earned).length ?? 0)
const hasMore = computed(() => profile.value ? works.value.length < profile.value.works.total : false)

async function load() {
  loading.value = true
  errorMsg.value = ''
  works.value = []
  page.value = 1
  try {
    const data = await fetchPortfolio(userId.value, 1, pageSize)
    profile.value = data
    works.value = data.works.records
  } catch (cause) {
    profile.value = null
    errorMsg.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? '成长档案加载失败'
      : '成长档案加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (!profile.value || loadingMore.value) return
  loadingMore.value = true
  try {
    const next = await fetchPortfolioWorks(userId.value, page.value + 1, pageSize)
    works.value = [...works.value, ...next.records]
    page.value = next.page
  } catch {
    errorMsg.value = '更多作品加载失败'
  } finally {
    loadingMore.value = false
  }
}

function badgeMark(badge: PortfolioBadge) {
  return badge.earned ? '✓' : badge.title.slice(0, 1)
}

function joinedText(value?: string) {
  if (!value) return ''
  return new Date(value).toLocaleDateString('zh-CN')
}

watch(() => route.params.id, load)
onMounted(load)
</script>

<template>
  <div class="portfolio-page">
    <PageHero
      eyebrow="成长档案 / PORTFOLIO"
      :title="profile?.user.nickname || '成长档案'"
      :description="profile?.user.bio || '把学习、练习与作品留成一条可以被看见的成长轨迹。'"
    >
      <div v-if="profile" class="hero-profile">
        <div class="hero-avatar">
          <img v-if="profile.user.avatarUrl" :src="fileThumb(profile.user.avatarUrl, 240)" :alt="profile.user.nickname" />
          <span v-else>{{ profile.user.nickname.slice(0, 1) }}</span>
        </div>
        <div class="hero-meta">
          <p class="hero-role">{{ roleLabels[profile.user.role] || profile.user.role }}<template v-if="profile.joinedAt"> · {{ joinedText(profile.joinedAt) }} 加入</template></p>
          <div class="hero-stats" aria-label="成长数据">
            <div><strong>{{ profile.stats.approvedWorks }}</strong><span>公开作品</span></div>
            <div><strong>{{ profile.stats.totalLikes }}</strong><span>获赞</span></div>
            <div><strong>{{ profile.stats.avgAiScore || '—' }}</strong><span>AI 均分</span></div>
            <div><strong>{{ profile.stats.completedCourses }}</strong><span>完成课程</span></div>
          </div>
          <div class="hero-links">
            <RouterLink v-if="profile.user.role === 'MASTER'" :to="`/masters/${profile.user.id}`" class="hero-link">查看传承人主页 →</RouterLink>
            <RouterLink v-if="isSelf" to="/me" class="hero-link">返回个人中心 →</RouterLink>
          </div>
        </div>
      </div>
    </PageHero>

    <div class="cy-container portfolio-body">
      <div v-if="loading" class="state cy-skeleton" aria-label="成长档案加载中" />
      <div v-else-if="!profile" class="state error-state">
        <p>{{ errorMsg || '该用户的成长档案不存在或已关闭。' }}</p>
        <RouterLink to="/gallery" class="cy-btn">去数字展厅看看</RouterLink>
      </div>

      <template v-else>
        <section class="badge-section" aria-labelledby="badge-title">
          <header class="section-head">
            <div>
              <p class="eyebrow">徽章 / BADGES</p>
              <h2 id="badge-title">成长徽章</h2>
            </div>
            <span class="section-count">{{ earnedCount }} / {{ profile.badges.length }} 已点亮</span>
          </header>
          <div class="badge-grid">
            <article
              v-for="badge in profile.badges"
              :key="badge.key"
              class="badge-card"
              :class="{ earned: badge.earned }"
            >
              <span class="seal" aria-hidden="true">{{ badgeMark(badge) }}</span>
              <strong>{{ badge.title }}</strong>
              <p>{{ badge.description }}</p>
              <span v-if="!badge.earned" class="badge-progress">{{ badge.current }} / {{ badge.target }}</span>
              <span v-else class="badge-earned">已点亮</span>
            </article>
          </div>
        </section>

        <section class="works-section" aria-labelledby="works-title">
          <header class="section-head">
            <div>
              <p class="eyebrow">作品 / WORKS</p>
              <h2 id="works-title">公开作品</h2>
            </div>
            <span class="section-count">{{ profile.stats.approvedWorks }} 件</span>
          </header>

          <div v-if="works.length" class="work-grid">
            <RouterLink v-for="work in works" :key="work.id" :to="`/gallery/${work.id}`" class="work-card">
              <span class="work-cover">
                <img :src="fileThumb(work.imageUrl, 480)" :alt="work.title" loading="lazy" decoding="async" />
                <span v-if="work.aiScore != null" class="score-chip">AI {{ work.aiScore }}</span>
              </span>
              <strong>{{ work.title }}</strong>
              <span class="work-meta">
                {{ tagLabels[work.tag ?? ''] || '作品' }}
                <template v-if="work.courseTitle"> · {{ work.courseTitle }}</template>
              </span>
            </RouterLink>
          </div>
          <div v-else class="empty">
            <p>还没有公开展出的作品。</p>
            <RouterLink v-if="isSelf" to="/courses" class="cy-btn-solid">去课程完成第一次练习</RouterLink>
            <RouterLink v-else to="/gallery" class="cy-btn">去数字展厅看看</RouterLink>
          </div>

          <div v-if="hasMore" class="more-row">
            <button type="button" class="cy-btn" :disabled="loadingMore" @click="loadMore">
              {{ loadingMore ? '加载中…' : '加载更多作品' }}
            </button>
          </div>
          <p v-if="errorMsg && profile" class="inline-error" role="alert">{{ errorMsg }}</p>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.portfolio-page { background: transparent; }

.hero-profile {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: clamp(20px, 3vw, 34px);
  margin-top: clamp(22px, 3vw, 30px);
}

.hero-avatar {
  display: grid;
  width: clamp(78px, 8vw, 104px);
  aspect-ratio: 1;
  flex: 0 0 auto;
  place-items: center;
  overflow: hidden;
  border: 1px solid var(--gold);
  border-radius: 50%;
  background: rgba(248, 243, 231, 0.06);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 34px;
}

.hero-avatar img { width: 100%; height: 100%; object-fit: cover; }

.hero-role {
  margin: 0 0 12px;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.12em;
}

.hero-stats { display: flex; flex-wrap: wrap; gap: clamp(18px, 2.4vw, 32px); }
.hero-stats div { display: flex; flex-direction: column; gap: 5px; min-width: 58px; }
.hero-stats strong { color: var(--cream); font-family: var(--serif); font-size: clamp(24px, 2.4vw, 30px); font-weight: 600; line-height: 1; }
.hero-stats span { color: var(--cream-dim); font-size: 11px; letter-spacing: 0.14em; }
.hero-link { display: inline-block; margin-top: 14px; padding-bottom: 3px; border-bottom: 1px solid rgba(248, 243, 231, 0.35); color: var(--cream); font-size: 12px; letter-spacing: 0.1em; transition: color var(--dur) ease, border-color var(--dur) ease; }
.hero-link:hover { border-bottom-color: var(--gold); color: var(--gold); }
.hero-links { display: flex; flex-wrap: wrap; gap: 8px 20px; }

.portfolio-body { padding-block: clamp(44px, 5vw, 64px) clamp(64px, 8vw, 96px); }
.state { min-height: 240px; }
.error-state { display: grid; place-content: center; justify-items: start; gap: 16px; color: var(--ink-3); }

.badge-section, .works-section { margin-bottom: clamp(44px, 5vw, 64px); }

.section-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; margin-bottom: 20px; padding-bottom: 12px; border-bottom: 1px solid var(--hair); }
.eyebrow { margin: 0 0 6px; color: var(--gold-deep); font-family: "Cormorant Garamond", var(--sans); font-size: 10px; font-weight: 600; letter-spacing: 0.22em; }
.section-head h2 { margin: 0; color: var(--ink); font-family: var(--serif); font-size: clamp(22px, 2.4vw, 27px); font-weight: 600; letter-spacing: 0.02em; }
.section-count { color: var(--ink-3); font-size: 12px; letter-spacing: 0.08em; }

.badge-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: clamp(12px, 1.6vw, 20px); }
.badge-card { display: grid; justify-items: center; gap: 8px; padding: 20px 12px 18px; border: 1px solid var(--hair); background: rgba(255, 255, 255, 0.35); text-align: center; transition: border-color var(--dur) ease, transform var(--dur) var(--ease-out); }
.badge-card:hover { transform: translateY(-2px); }
.badge-card.earned { border-color: rgba(190, 155, 90, 0.55); background: rgba(190, 155, 90, 0.06); }
.seal { display: grid; width: 48px; height: 48px; place-items: center; border: 1px solid var(--hair); border-radius: 50%; color: var(--ink-3); font-family: var(--serif); font-size: 18px; transition: color var(--dur) ease, border-color var(--dur) ease; }
.badge-card.earned .seal { border-color: var(--gold); color: var(--gold-deep); box-shadow: inset 0 0 0 3px rgba(190, 155, 90, 0.12); }
.badge-card strong { color: var(--ink); font-family: var(--serif); font-size: 15px; font-weight: 600; }
.badge-card p { margin: 0; color: var(--ink-3); font-size: 11px; line-height: 1.6; }
.badge-progress { color: var(--ink-3); font-size: 10px; letter-spacing: 0.08em; }
.badge-earned { color: var(--gold-deep); font-size: 10px; letter-spacing: 0.1em; }

.work-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: clamp(24px, 3vw, 38px) clamp(16px, 2vw, 24px); }
.work-card { display: block; color: inherit; text-decoration: none; }
.work-cover { position: relative; display: block; aspect-ratio: 4 / 3; overflow: hidden; border-radius: 2px; background: var(--bg-deep); }
.work-cover img { width: 100%; height: 100%; object-fit: cover; transition: transform var(--dur) var(--ease-out); }
.work-card:hover .work-cover img { transform: scale(1.03); }
.score-chip { position: absolute; right: 10px; bottom: 10px; padding: 3px 8px; border: 1px solid rgba(248, 243, 231, 0.4); background: rgba(20, 18, 15, 0.72); color: var(--cream); font-size: 11px; letter-spacing: 0.08em; }
.work-card > strong { display: block; padding-top: 12px; font-family: var(--serif); font-size: 18px; font-weight: 600; line-height: 1.4; transition: color var(--dur) ease; }
.work-card:hover > strong { color: var(--cinnabar); }
.work-meta { display: block; padding-top: 5px; color: var(--ink-3); font-size: 11px; letter-spacing: 0.04em; }

.empty { display: grid; justify-items: start; gap: 14px; padding: 32px 0; color: var(--ink-3); }
.empty p { margin: 0; }
.more-row { display: flex; justify-content: center; margin-top: 32px; }
.inline-error { margin: 14px 0 0; color: var(--cinnabar); font-size: 12px; }

@media (max-width: 960px) {
  .badge-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}

@media (max-width: 720px) {
  .work-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .badge-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
