<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import axios from 'axios'
import { fetchWork, type Work, type WorkTag } from '@/api/work'
import { fetchInteractionStatus, toggleFavorite, toggleLike } from '@/api/interaction'
import { rewardWork, fetchRewardTotalByWork, type Reward } from '@/api/reward'
import { fetchPointsOverview } from '@/api/points'
import { fileThumb } from '@/utils/image'
import { useAuthStore } from '@/stores/auth'
import CommentThread from '@/components/CommentThread.vue'
import ImageLightbox from '@/components/ImageLightbox.vue'
import ShareCard from '@/components/ShareCard.vue'
import ReportDialog from '@/components/ReportDialog.vue'
import MasterReviewList from '@/components/MasterReviewList.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const error = ref('')
const work = ref<Work | null>(null)
const imageBroken = ref(false)
const authorAvatarBroken = ref(false)
const liked = ref(false)
const favorited = ref(false)
const shareOpen = ref(false)
const reportOpen = ref(false)
const interacting = ref<'like' | 'favorite' | null>(null)
const interactionError = ref('')
const rewardOpen = ref(false)
const rewardAmount = ref(50)
const rewardMessage = ref('')
const rewardTotal = ref(0)
const myPoints = ref(0)
const rewarding = ref(false)
const tagLabels: Record<WorkTag, string> = {
  MASTER_ORIGINAL: '大师原作',
  AI_INNOVATION: 'AI 创新',
  LEARNER_PRACTICE: '学员练习',
}

const statusText = computed(() => ({ APPROVED: '已通过审核', REJECTED: '未通过审核', PENDING: '待审核' }[work.value?.status ?? 'PENDING']))
const workImage = computed(() => fileThumb(work.value?.imageUrl || work.value?.coverUrl, 1400))
const aiScore = computed(() => work.value?.aiScore ?? null)
const scorePercent = computed(() => Math.min(100, Math.max(0, aiScore.value ?? 0)))
// 纯 CSS 环形进度：用 conic-gradient 表达得分占满分 100 的比例
const ringStyle = computed(() => ({
  background: `conic-gradient(var(--cinnabar) ${scorePercent.value}%, var(--line) 0)`,
}))
// AI 点评的四维评分标准（满分构成），与 Studio 的评分维度保持一致
const scoreDimensions = [
  { label: '构图', max: 25 },
  { label: '线条 / 刀法', max: 25 },
  { label: '工艺特征', max: 30 },
  { label: '完成度', max: 20 },
]

// 图片查看器：只收录可公网/站内直接访问的图片，加载失败的占位不参与
const viewerIndex = ref<number | null>(null)
const isZoomableUrl = (value: string) => /^https?:\/\//i.test(value) || value.startsWith('/')
const viewerImages = computed(() => {
  const src = workImage.value
  if (!src || !isZoomableUrl(src)) return []
  return [{ src, alt: `${work.value?.title ?? '作品'} 作品图` }]
})

function openViewer() {
  if (imageBroken.value || !viewerImages.value.length) return
  viewerIndex.value = 0
}

async function loadInteraction(id: number) {
  liked.value = false
  favorited.value = false
  interactionError.value = ''
  if (!auth.isLoggedIn) return
  try {
    const status = await fetchInteractionStatus('WORK', [id])
    liked.value = Boolean(status[id]?.liked)
    favorited.value = Boolean(status[id]?.favorited)
  } catch {
    interactionError.value = '互动状态暂时无法读取。'
  }
}

async function load() {
  const id = String(route.params.id ?? '')
  if (!id) return
  loading.value = true
  error.value = ''
  work.value = null
  imageBroken.value = false
  authorAvatarBroken.value = false
  viewerIndex.value = null
  try {
    work.value = await fetchWork(id)
    void loadInteraction(idAsNumber(id))
    try { rewardTotal.value = await fetchRewardTotalByWork(idAsNumber(id)) } catch { /* ignore */ }
    if (auth.isLoggedIn) {
      try { myPoints.value = (await fetchPointsOverview()).points } catch { /* ignore */ }
    }
  } catch (cause) {
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? (cause.response?.status === 404 ? '作品不存在或尚未公开' : '作品加载失败，请稍后重试')
      : '作品加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function idAsNumber(id: string) {
  return Number(id)
}

function ensureLogin() {
  if (auth.isLoggedIn) return true
  void router.push({ name: 'login', query: { redirect: route.fullPath } })
  return false
}

function openReport() {
  if (ensureLogin()) reportOpen.value = true
}

const rewardOptions = [10, 20, 50, 100, 200, 500]

function openReward() {
  if (!ensureLogin()) return
  rewardOpen.value = true
}

async function onReward() {
  if (!work.value || rewarding.value) return
  rewarding.value = true
  interactionError.value = ''
  try {
    await rewardWork(work.value.id, rewardAmount.value, rewardMessage.value.trim() || undefined)
    rewardTotal.value += rewardAmount.value
    myPoints.value = Math.max(0, myPoints.value - rewardAmount.value)
    rewardOpen.value = false
    rewardMessage.value = ''
  } catch (cause) {
    interactionError.value = axios.isAxiosError(cause) ? cause.response?.data?.message ?? '打赏失败' : '打赏失败'
  } finally {
    rewarding.value = false
  }
}

async function handleLike() {
  if (!work.value || !ensureLogin() || interacting.value) return
  interacting.value = 'like'
  interactionError.value = ''
  const previous = liked.value
  const previousCount = work.value.likeCount
  liked.value = !previous
  work.value.likeCount = Math.max(0, previousCount + (previous ? -1 : 1))
  try {
    const result = await toggleLike('WORK', work.value.id)
    liked.value = result.liked
    work.value.likeCount = result.count
  } catch (cause) {
    liked.value = previous
    work.value.likeCount = previousCount
    interactionError.value = axios.isAxiosError(cause) ? cause.response?.data?.message ?? '点赞失败' : '点赞失败'
  } finally {
    interacting.value = null
  }
}

async function handleFavorite() {
  if (!work.value || !ensureLogin() || interacting.value) return
  interacting.value = 'favorite'
  interactionError.value = ''
  const previous = favorited.value
  favorited.value = !previous
  try {
    const result = await toggleFavorite('WORK', work.value.id)
    favorited.value = result.favorited
  } catch (cause) {
    favorited.value = previous
    interactionError.value = axios.isAxiosError(cause) ? cause.response?.data?.message ?? '收藏失败' : '收藏失败'
  } finally {
    interacting.value = null
  }
}

watch(() => route.params.id, () => void load(), { immediate: true })
</script>

<template>
  <div class="cy-page">
    <div class="cy-container">
      <!-- 加载骨架：主图 + 信息卡双栏 -->
      <div v-if="loading" class="work-skeleton" aria-busy="true" aria-label="作品详情加载中">
        <div class="cy-skeleton sk-stage" />
        <div class="cy-card sk-info">
          <div class="cy-skeleton sk-line lg" />
          <div class="cy-skeleton sk-line" />
          <div class="cy-skeleton sk-line short" />
          <div class="cy-skeleton sk-block" />
        </div>
      </div>

      <div v-else-if="error" class="cy-card state-panel" role="alert">
        <p class="state-kicker">作品读取中断</p>
        <h2>{{ error }}</h2>
        <p class="state-note">可以重新加载，或回到数字展厅继续浏览。</p>
        <div class="state-actions">
          <button type="button" class="cy-btn-solid" @click="load">重新加载</button>
          <RouterLink to="/gallery" class="cy-btn">返回展厅</RouterLink>
        </div>
      </div>

      <template v-else-if="work">
        <nav class="crumb" aria-label="面包屑">
          <RouterLink to="/gallery">数字展厅</RouterLink><span>/</span><span class="now">{{ work.title }}</span>
        </nav>

        <div class="work-layout">
          <!-- 主图区 -->
          <figure class="stage">
            <div class="stage-media">
              <button
                v-if="workImage && !imageBroken"
                type="button"
                class="stage-zoom"
                :aria-label="`放大查看「${work.title}」作品图`"
                @click="openViewer"
              >
                <img
                  :src="workImage"
                  :alt="`${work.title} 作品图`"
                  loading="eager"
                  decoding="async"
                  fetchpriority="high"
                  @error="imageBroken = true"
                />
              </button>
              <div v-else class="image-fallback" role="img" :aria-label="`${work.title} 图片占位`">
                <span class="fallback-seal" aria-hidden="true">{{ work.title.slice(0, 1) }}</span>
                <p>作品图片暂时无法显示</p>
              </div>
            </div>
            <figcaption class="stage-caption">
              <span>作品图版</span>
              <span v-if="work.tag">{{ tagLabels[work.tag] }}</span>
            </figcaption>
          </figure>

          <!-- 右侧信息卡：桌面吸附 -->
          <aside class="info-panel cy-card">
            <p class="eyebrow">数字展厅 · WORK</p>
            <h1>{{ work.title }}</h1>

            <div class="chips">
              <span class="chip" :class="work.status.toLowerCase()">
                <span class="dot" aria-hidden="true" />{{ statusText }}
              </span>
              <span v-if="work.tag" class="chip ghost">{{ tagLabels[work.tag] }}</span>
              <span v-if="work.archiveName" class="chip ghost">{{ work.archiveName }}</span>
            </div>

            <RouterLink v-if="work.courseId" class="source-course" :to="`/courses/${work.courseId}`">
              来自课程《{{ work.courseTitle || '课程' }}》<template v-if="work.chapterTitle"> · {{ work.chapterTitle }}</template>
              <span aria-hidden="true">→</span>
            </RouterLink>

            <section v-if="work.author" class="author">
              <img
                v-if="work.author.avatarUrl && !authorAvatarBroken"
                :src="fileThumb(work.author.avatarUrl, 160)"
                :alt="`${work.author.nickname} 头像`"
                loading="lazy"
                decoding="async"
                @error="authorAvatarBroken = true"
              />
              <span v-else class="avatar-fallback" aria-hidden="true">{{ work.author.nickname.slice(0, 1) }}</span>
              <div>
                <span class="author-label">作者</span>
                <h2><RouterLink :to="`/portfolio/${work.author.id}`">{{ work.author.nickname }}</RouterLink></h2>
                <p v-if="work.author.bio">{{ work.author.bio }}</p>
              </div>
            </section>
            <p v-else class="muted">作者公开资料暂不可用。</p>

            <!-- AI 评分：环形进度 + 四维满分构成（纯 CSS，不引入图表库） -->
            <section v-if="aiScore != null" class="score-panel" aria-label="AI 评分">
              <div class="score-head">
                <strong>AI 点评</strong>
                <span>满分 100</span>
              </div>
              <div class="score-main">
                <div class="score-ring" :style="ringStyle" role="img" :aria-label="`AI 评分 ${aiScore} 分，满分 100 分`">
                  <div class="ring-core">
                    <strong>{{ aiScore }}</strong>
                    <span>/ 100</span>
                  </div>
                </div>
                <div class="score-bars">
                  <div class="bar-head"><span>综合得分</span><span>{{ aiScore }} / 100</span></div>
                  <div class="bar-track">
                    <i class="bar-fill" :style="{ width: `${scorePercent}%` }" />
                    <span class="bar-mark" style="left: 60%" aria-hidden="true" />
                    <span class="bar-mark" style="left: 80%" aria-hidden="true" />
                  </div>
                  <div class="bar-scale"><span>0</span><span>满分 100</span></div>

                  <p class="dims-title"><span>评分维度</span><span>满分构成</span></p>
                  <ul class="dims">
                    <li v-for="dim in scoreDimensions" :key="dim.label">
                      <span class="dim-label">{{ dim.label }}</span>
                      <span class="dim-track"><i :style="{ width: `${dim.max}%` }" /></span>
                      <span class="dim-value">{{ dim.max }}</span>
                    </li>
                  </ul>
                </div>
              </div>
            </section>
            <p v-else class="score-empty">本作品暂未生成 AI 评分。</p>

            <div v-if="work.status === 'APPROVED'" class="interactions">
              <button type="button" :class="{ on: liked }" :aria-pressed="liked" :disabled="interacting !== null" @click="handleLike">
                <span aria-hidden="true">{{ liked ? '♥' : '♡' }}</span>
                {{ interacting === 'like' ? '处理中' : '点赞' }} · {{ work.likeCount }}
              </button>
              <button type="button" class="fav-btn" :class="{ on: favorited }" :aria-pressed="favorited" :disabled="interacting !== null" @click="handleFavorite">
                <span aria-hidden="true">{{ favorited ? '★' : '☆' }}</span>
                {{ interacting === 'favorite' ? '处理中' : favorited ? '已收藏' : '收藏' }}
              </button>
              <button type="button" class="reward-btn" @click="openReward">
                <span aria-hidden="true">🎁</span> 打赏 · {{ rewardTotal }}
              </button>
              <a class="bar-link" href="#comments">评论</a>
              <button type="button" class="share-btn" @click="shareOpen = true">分享卡</button>
              <button type="button" class="report-btn" @click="openReport">举报</button>
              <span class="views">{{ work.viewCount }} 次浏览</span>
            </div>
            <p v-if="interactionError" class="error-text" role="alert">{{ interactionError }}</p>

            <div class="actions">
              <RouterLink v-if="work.archiveId" :to="`/archives/${work.archiveId}`" class="cy-btn">查看关联档案</RouterLink>
              <RouterLink :to="{ path: '/studio', query: { archiveId: work.archiveId ?? undefined } }" class="cy-btn">再创作一件</RouterLink>
            </div>
          </aside>

          <!-- 作品叙述 -->
          <div class="story">
            <section v-if="work.description" class="cy-card story-block">
              <h2>作品说明</h2>
              <p>{{ work.description }}</p>
            </section>
            <section v-if="work.craftStory" class="cy-card story-block">
              <h2>工艺故事</h2>
              <p>{{ work.craftStory }}</p>
            </section>
            <section v-if="work.archiveHistory" class="cy-card story-block">
              <h2>所属技艺的历史脉络</h2>
              <p>{{ work.archiveHistory }}</p>
            </section>
            <p v-if="!work.description && !work.craftStory && !work.archiveHistory" class="muted story-empty">作者暂未补充作品故事。</p>

            <section v-if="work.aiAdvice" class="cy-card story-block">
              <h2>AI 建议</h2>
              <p>{{ work.aiAdvice }}</p>
            </section>
            <MasterReviewList v-if="work.status === 'APPROVED'" :work-id="work.id" />
            <section v-if="work.auditRemark" class="cy-card story-block">
              <h2>审核意见</h2>
              <p>{{ work.auditRemark }}</p>
            </section>
            <div v-if="work.status === 'PENDING'" class="notice">作品已提交，等待管理员审核；通过后会出现在数字展厅。</div>
          </div>

          <!-- 评论与互动 -->
          <div id="comments" class="comments">
            <CommentThread v-if="work.status === 'APPROVED'" target-type="WORK" :target-id="work.id" />
            <p v-else class="comments-pending">作品审核公开后开放评论。</p>
          </div>
        </div>
      </template>
    </div>
    <ImageLightbox v-model="viewerIndex" :images="viewerImages" />
    <ShareCard v-if="work" v-model:open="shareOpen" :work="work" />
    <ReportDialog v-if="work" :open="reportOpen" target-type="WORK" :target-id="work.id" :target-title="work.title" @close="reportOpen = false" />

    <!-- 打赏弹窗 -->
    <Transition name="fade">
      <div v-if="rewardOpen" class="reward-modal" @click.self="rewardOpen = false">
        <div class="reward-dialog">
          <h3>打赏作者</h3>
          <p class="reward-hint">使用平台积分打赏，表达对作者的认可（当前积分：{{ myPoints }}）</p>
          <div class="reward-amounts">
            <button
              v-for="amt in rewardOptions"
              :key="amt"
              :class="{ active: rewardAmount === amt }"
              @click="rewardAmount = amt"
            >{{ amt }}</button>
          </div>
          <textarea v-model="rewardMessage" rows="2" maxlength="200" placeholder="留言鼓励（可选）" />
          <p v-if="rewardAmount > myPoints" class="reward-warn">积分不足，请先通过活跃行为获取积分</p>
          <div class="reward-actions">
            <button class="cy-btn" @click="rewardOpen = false">取消</button>
            <button class="cy-btn-solid" :disabled="rewarding || rewardAmount > myPoints" @click="onReward">
              {{ rewarding ? '打赏中' : `打赏 ${rewardAmount} 积分` }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
/* 面包屑 */
.crumb { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 20px; color: var(--dai-soft); font-size: 13px; }
.crumb a { color: var(--dai); }
.crumb a:hover { color: var(--cinnabar); }
.crumb .now { color: var(--ink); }

/* 双栏：主图 / 信息卡 / 叙述 / 评论 */
.work-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(300px, .9fr);
  grid-template-areas:
    "stage info"
    "story info"
    "comments comments";
  gap: 22px 32px;
  align-items: start;
}

/* 主图区 */
.stage { grid-area: stage; display: flex; flex-direction: column; margin: 0; overflow: hidden; border: 1px solid var(--line); background: var(--paper); }
.stage-media { position: relative; display: grid; place-items: center; min-height: 420px; padding: 18px; overflow: hidden; background: var(--bg-deep); }
.stage-zoom { display: block; width: 100%; padding: 0; border: 0; background: none; cursor: zoom-in; }
.stage-zoom:focus-visible { outline: 2px solid var(--cinnabar); outline-offset: 4px; }
.stage-media img { display: block; width: 100%; height: auto; max-height: 620px; object-fit: contain; transition: transform 240ms var(--ease-out), filter 240ms var(--ease-out); }
.stage:hover .stage-media img { transform: scale(1.012); }
.stage-zoom:hover img { filter: brightness(1.04); }
.stage-caption { display: flex; justify-content: space-between; gap: 12px; padding: 10px 16px; border-top: 1px solid var(--line-soft); color: var(--dai-soft); font-size: 12px; letter-spacing: .08em; }
.image-fallback {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  width: 100%;
  min-height: 360px;
  background-image:
    repeating-linear-gradient(45deg, rgba(63, 85, 96, .07) 0 1px, transparent 1px 14px),
    repeating-linear-gradient(-45deg, rgba(166, 75, 60, .05) 0 1px, transparent 1px 14px);
  color: var(--dai-soft);
}
.fallback-seal { display: grid; place-items: center; width: 60px; height: 60px; border: 2px solid var(--cinnabar); background: rgba(252, 250, 245, .55); color: var(--cinnabar); font-family: var(--serif); font-size: 28px; transform: rotate(-3deg); }
.image-fallback p { margin: 0; font-size: 13px; }

/* 右侧信息卡 */
.info-panel {
  grid-area: info;
  position: sticky;
  top: calc(var(--header-h) + 20px);
  align-self: start;
  max-height: calc(100vh - var(--header-h) - 40px);
  padding: 24px 24px 22px;
  overflow-y: auto;
  box-shadow: var(--shadow-card);
}
.info-panel .eyebrow { margin: 0 0 8px; }
.info-panel h1 { margin: 0 0 12px; font-family: var(--serif); font-size: clamp(24px, 2.2vw, 31px); font-weight: 600; line-height: 1.4; letter-spacing: .03em; overflow-wrap: anywhere; }

.chips { display: flex; flex-wrap: wrap; gap: 7px; margin-bottom: 16px; }
.chip { display: inline-flex; align-items: center; gap: 6px; padding: 3px 9px; border: 1px solid var(--line); background: var(--paper-2); color: var(--dai); font-size: 11.5px; letter-spacing: .04em; }
.chip .dot { width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.chip.approved { border-color: rgba(63, 85, 96, .45); background: rgba(63, 85, 96, .06); color: var(--dai); }
.chip.rejected { border-color: var(--cinnabar-soft); background: rgba(166, 75, 60, .06); color: var(--cinnabar); }
.chip.pending { border-color: #d8c19a; background: #fbf5e9; color: #8a6a34; }
.source-course { display: inline-flex; align-items: center; gap: 6px; margin: -4px 0 16px; padding-bottom: 2px; border-bottom: 1px solid var(--line-soft); color: var(--dai-soft); font-size: 12px; line-height: 1.8; transition: color .2s ease, border-color .2s ease; }
.source-course:hover { border-color: var(--cinnabar); color: var(--cinnabar); }

.author { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; padding: 14px 0; border-top: 1px solid var(--line-soft); border-bottom: 1px solid var(--line-soft); }
.author img,
.avatar-fallback { flex: 0 0 auto; width: 44px; height: 44px; border-radius: 50%; object-fit: cover; }
.avatar-fallback { display: grid; place-items: center; background: var(--dai); color: var(--paper); font-family: var(--serif); font-size: 18px; }
.author-label { display: block; color: var(--dai-soft); font-size: 11px; letter-spacing: .12em; }
.author h2 { margin: 2px 0 0; font-family: var(--serif); font-size: 16px; font-weight: 600; }
.author h2 a { color: inherit; text-decoration: none; transition: color var(--dur) ease; }
.author h2 a:hover { color: var(--cinnabar); }
.author p { margin: 3px 0 0; color: var(--dai-soft); font-size: 12px; line-height: 1.6; }

/* AI 评分面板 */
.score-panel { margin-bottom: 16px; padding: 16px 16px 14px; border: 1px solid var(--line-soft); background: var(--paper-2); }
.score-head { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; margin-bottom: 12px; }
.score-head strong { font-family: var(--serif); font-size: 14px; font-weight: 600; letter-spacing: .08em; }
.score-head span { color: var(--dai-soft); font-size: 11px; }
.score-main { display: flex; align-items: center; gap: 16px; }
.score-ring { position: relative; flex: 0 0 auto; display: grid; place-items: center; width: 104px; aspect-ratio: 1; border-radius: 50%; }
.score-ring::before { content: ''; position: absolute; inset: 7px; border-radius: 50%; background: var(--paper-2); }
.ring-core { position: relative; text-align: center; line-height: 1.1; }
.ring-core strong { display: block; color: var(--cinnabar); font-family: var(--serif); font-size: 30px; font-weight: 600; font-variant-numeric: tabular-nums; }
.ring-core span { color: var(--dai-soft); font-size: 11px; letter-spacing: .04em; }
.score-bars { flex: 1; min-width: 0; }
.bar-head { display: flex; justify-content: space-between; gap: 8px; color: var(--dai-soft); font-size: 11px; letter-spacing: .04em; }
.bar-head span:last-child { color: var(--ink); font-variant-numeric: tabular-nums; }
.bar-track { position: relative; height: 6px; margin: 6px 0 4px; overflow: hidden; background: var(--line-soft); }
.bar-fill { position: absolute; inset: 0 auto 0 0; background: linear-gradient(90deg, var(--cinnabar-soft), var(--cinnabar)); }
.bar-mark { position: absolute; top: 0; bottom: 0; width: 1px; background: rgba(38, 34, 28, .16); }
.bar-scale { display: flex; justify-content: space-between; color: var(--dai-soft); font-size: 10px; }
.dims-title { display: flex; justify-content: space-between; margin: 14px 0 6px; color: var(--dai-soft); font-size: 11px; letter-spacing: .06em; }
.dims { display: grid; gap: 7px; margin: 0; padding: 0; list-style: none; }
.dims li { display: grid; grid-template-columns: 62px minmax(0, 1fr) 24px; gap: 8px; align-items: center; font-size: 11.5px; }
.dim-label { overflow: hidden; color: var(--ink-2); text-overflow: ellipsis; white-space: nowrap; }
.dim-track { display: block; height: 4px; overflow: hidden; background: var(--line-soft); }
.dim-track i { display: block; height: 100%; background: var(--dai-soft); }
.dims li:nth-child(3) .dim-track i { background: var(--cinnabar-soft); }
.dim-value { color: var(--dai-soft); text-align: right; font-variant-numeric: tabular-nums; }
.score-empty { margin: 0 0 16px; padding: 12px 14px; border: 1px dashed var(--line); color: var(--dai-soft); font-size: 12.5px; }

/* 互动入口 */
.interactions { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin: 0 0 14px; padding-top: 14px; border-top: 1px solid var(--line-soft); }
.interactions button,
.interactions .bar-link { display: inline-flex; align-items: center; gap: 5px; padding: 7px 12px; border: 1px solid var(--line); background: var(--paper); color: var(--dai); font-size: 13px; text-decoration: none; cursor: pointer; transition: transform var(--dur) var(--ease-out), opacity var(--dur) ease; }
.interactions button:hover:not(:disabled),
.interactions .bar-link:hover { transform: translateY(-1px); }
.interactions button.on { border-color: var(--cinnabar); background: rgba(166, 75, 60, .05); color: var(--cinnabar); }
.interactions .views { margin-left: auto; color: var(--dai-soft); font-size: 11.5px; }
.error-text { margin: 0 0 12px; color: var(--cinnabar); font-size: 13px; }
.muted { margin: 0 0 16px; color: var(--dai-soft); font-size: 13px; }

.actions { display: flex; flex-wrap: wrap; gap: 8px; }
.actions a { flex: 1 1 auto; text-decoration: none; }

/* 作品叙述 */
.story { grid-area: story; display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.story-block { padding: 22px 24px; }
.story-block h2 { margin: 0 0 10px; padding-left: 10px; border-left: 3px solid var(--cinnabar); font-family: var(--serif); font-size: 18px; font-weight: 600; }
.story-block p { margin: 0; color: var(--ink-2); font-size: 14.5px; line-height: 2; white-space: pre-wrap; overflow-wrap: anywhere; }
.story-empty { padding: 18px 20px; border: 1px dashed var(--line); }
.notice { padding: 14px 16px; border-left: 3px solid var(--dai); background: #f1f4f5; color: var(--dai); font-size: 13px; line-height: 1.8; }

/* 评论 */
.comments { grid-area: comments; min-width: 0; margin-top: 6px; }
.comments-pending { margin: 0; padding: 18px 20px; border: 1px dashed var(--line); color: var(--dai-soft); font-size: 13px; }

/* 加载与错误态 */
.work-skeleton { display: grid; grid-template-columns: minmax(0, 1.5fr) minmax(300px, .9fr); gap: 32px; }
.sk-stage { aspect-ratio: 4 / 3; border: 1px solid var(--line); }
.sk-info { display: flex; flex-direction: column; gap: 14px; padding: 24px; }
.sk-line { height: 14px; }
.sk-line.lg { width: 75%; height: 30px; }
.sk-line.short { width: 45%; }
.sk-block { height: 220px; margin-top: 8px; }
.state-panel { display: flex; flex-direction: column; align-items: flex-start; gap: 10px; padding: 40px; }
.state-kicker { margin: 0; color: var(--cinnabar); font-size: 12px; letter-spacing: .2em; }
.state-panel h2 { margin: 0; font-family: var(--serif); font-size: 22px; }
.state-note { margin: 0; color: var(--dai-soft); font-size: 14px; }
.state-actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 8px; }

@media (max-width: 900px) {
  .work-layout,
  .work-skeleton { grid-template-columns: minmax(0, 1fr); gap: 18px; }
  .work-layout { grid-template-areas: "stage" "info" "story" "comments"; }
  .info-panel { position: static; max-height: none; padding: 22px; overflow: visible; }
  .stage-media { min-height: 280px; padding: 10px; }
  .stage-media img { max-height: 520px; }
}

@media (max-width: 640px) {
  .info-panel { padding: 18px; }
  .score-main { gap: 14px; }
  .score-ring { width: 88px; }
  .ring-core strong { font-size: 26px; }
  .story-block { padding: 16px; }
  .interactions .views { width: 100%; margin-left: 0; }
  .stage-caption { font-size: 11px; }
  .work-layout { gap: 14px; }
}

/* 打赏弹窗 */
.reward-modal {
  position: fixed; inset: 0; z-index: 100;
  display: grid; place-items: center;
  background: rgba(38, 34, 28, 0.5);
  backdrop-filter: blur(3px);
  padding: 20px;
}
.reward-dialog {
  width: min(420px, 100%);
  border: 1px solid var(--border-strong);
  background: var(--surface-elevated);
  border-radius: var(--radius-xs);
  padding: 24px;
  box-shadow: var(--shadow-lift);
}
.reward-dialog h3 { margin: 0 0 8px; font-family: var(--serif); font-size: 19px; }
.reward-hint { margin: 0 0 16px; font-size: 13px; color: var(--dai-soft); }
.reward-amounts { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 14px; }
.reward-amounts button {
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: all var(--dur) ease;
}
.reward-amounts button.active {
  border-color: var(--cinnabar);
  background: var(--cinnabar-tint);
  color: var(--cinnabar);
}
.reward-dialog textarea {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  font-family: inherit;
  font-size: 14px;
  resize: vertical;
  margin-bottom: 10px;
}
.reward-warn { margin: 0 0 10px; color: var(--cinnabar); font-size: 13px; }
.reward-actions { display: flex; justify-content: flex-end; gap: 10px; }
.fade-enter-active, .fade-leave-active { transition: opacity var(--dur) ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
