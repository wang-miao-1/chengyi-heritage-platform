<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchPlacements, type OperationPlacement } from '@/api/operation'
import { fetchArchives, type Archive } from '@/api/archive'
import { fetchGallery, type Work } from '@/api/work'
import { fetchMasters, type MasterCard } from '@/api/master'
import { fetchCourses, fetchDashboard, type Course, type LearningDashboard } from '@/api/course'
import { fetchPosts, type Post } from '@/api/community'
import { fileThumb } from '@/utils/image'
import { useAuthStore } from '@/stores/auth'

const quickExplore = [
  { title: '非遗地图', to: '/heritage-map' },
  { title: '专题策展', to: '/curations' },
  { title: '文化日历', to: '/heritage-calendar' },
  { title: '每日知识', to: '/daily-knowledge' },
  { title: '答题闯关', to: '/heritage-quiz' },
  { title: '排行榜', to: '/leaderboard' },
  { title: '每日签到', to: '/checkin' },
  { title: '问答社区', to: '/questions' },
]

const studioAbilities = [
  {
    tab: 'recognize',
    num: '01',
    name: '识艺',
    title: '一眼识别门类与工序阶段',
    model: 'GLM-4.6V-Flash',
    image: '/covers/works/work-01.jpg',
    imageAlt: '苏绣牡丹团扇作品',
    desc: '上传作品或器物照片，自动判定工艺门类、核心纹样与所处工序阶段，并即时关联馆藏档案里的用料、工具与历史脉络。',
    steps: ['上传作品实拍', '视觉识别与档案对照', '生成门类解读'],
  },
  {
    tab: 'breakdown',
    num: '02',
    name: '拆招',
    title: '把复杂手法拆成可练步骤',
    model: 'GLM-4.6V-Flash + 免费朗读',
    image: '/covers/works/work-02.jpg',
    imageAlt: '蔚县阴刻赤龙剪纸',
    desc: '面向示范视频自动抽帧解析关键动作，将只可意会的刀法、针法拆解为清晰步骤与要点提示，支持浏览器免费语音朗读。',
    steps: ['上传操作视频', '关键帧动作解析', '分步练习指南'],
  },
  {
    tab: 'review',
    num: '03',
    name: '点评',
    title: '四维量化评分与传承人校准',
    model: 'GLM-4.6V-Flash',
    image: '/covers/works/work-04.jpg',
    imageAlt: '蜀绣锦鲤戏荷圆屏',
    desc: '对照非遗档案标准，从构图、线条刀法、工艺特征与完成度四个维度给出问题定位与改进建议，并支持版本对比与传承人校准。',
    steps: ['选定档案标准', '四维评分与图像标注', '传承人人工校准'],
  },
  {
    tab: 'generate',
    num: '04',
    name: '生纹',
    title: '从传统意象生发当代新纹',
    model: 'CogView-3-Flash',
    image: '/covers/works/work-06.jpg',
    imageAlt: '素心白莲平绣作品',
    desc: '输入文字构想或上传参考图，自动提取构图与纹样特征并生成可供临摹与再创作的高清纹样草图，一键下载归档。',
    steps: ['输入意象或参考图', '特征提取与纹样生成', '下载或入展发布'],
  },
] as const

const activeAbilityIndex = ref(2)
const activeAbility = computed(() => studioAbilities[activeAbilityIndex.value] ?? studioAbilities[0])

const workTagLabels = {
  MASTER_ORIGINAL: '传承人原作',
  AI_INNOVATION: 'AI 创新',
  LEARNER_PRACTICE: '学员习作',
} as const

function stepBanner(delta: number) {
  if (banners.value.length <= 1) return
  activeBanner.value = (activeBanner.value + delta + banners.value.length) % banners.value.length
}

const difficultyNames = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '精通' } as const

const banners = ref<OperationPlacement[]>([])
const recommendations = ref<OperationPlacement[]>([])
const archives = ref<Archive[]>([])
const galleryWorks = ref<Work[]>([])
const masters = ref<MasterCard[]>([])
const courses = ref<Course[]>([])
const posts = ref<Post[]>([])
const learning = ref<LearningDashboard | null>(null)
const auth = useAuthStore()
const continueCourse = computed(() => learning.value?.courses?.[0] ?? null)
const archiveTotal = ref(0)
const workTotal = ref(0)
const allArchiveCraftCount = ref(0)
const loading = ref(true)
const highlightsLoading = ref(true)
const notice = ref('')
const activeBanner = ref(0)
const brokenImages = ref<Set<string>>(new Set())

const currentBanner = computed(() => banners.value[activeBanner.value] ?? null)

/** 精选优先覆盖不同工艺门类且封面不重复，避免首页精选清一色同一类工艺。 */
function pickDistinct(records: Archive[]) {
  const seenCovers = new Set<string>()
  const seenCrafts = new Set<string>()
  const picked: Archive[] = []
  // 第一轮：优先每种工艺门类各挑 1 条代表作
  for (const item of records) {
    const coverKey = item.coverUrl || `id-${item.id}`
    if (seenCovers.has(coverKey) || seenCrafts.has(item.craftType)) continue
    seenCovers.add(coverKey)
    seenCrafts.add(item.craftType)
    picked.push(item)
    if (picked.length === 3) return picked
  }
  // 第二轮：补足封面不重复的其余档案
  for (const item of records) {
    const coverKey = item.coverUrl || `id-${item.id}`
    if (picked.includes(item) || seenCovers.has(coverKey)) continue
    seenCovers.add(coverKey)
    picked.push(item)
    if (picked.length === 3) return picked
  }
  for (const item of records) {
    if (!picked.includes(item)) picked.push(item)
    if (picked.length === 3) break
  }
  return picked
}

/** 数据条第四项：基于全量已拉取档案统计的工艺门类数。 */
const craftTotal = computed(() => allArchiveCraftCount.value)

async function loadHome() {
  loading.value = true
  notice.value = ''
  const [bannerResult, recommendResult, archiveResult, galleryResult] = await Promise.allSettled([
    fetchPlacements('HOME_BANNER'),
    fetchPlacements('HOME_RECOMMEND'),
    fetchArchives({ page: 1, size: 20, sort: 'hot' }),
    fetchGallery({ page: 1, size: 6 }),
  ])

  banners.value = bannerResult.status === 'fulfilled' ? bannerResult.value : []
  recommendations.value = recommendResult.status === 'fulfilled' ? recommendResult.value : []
  if (archiveResult.status === 'fulfilled') {
    const records = archiveResult.value.records
    allArchiveCraftCount.value = new Set(records.map((item) => item.craftType).filter(Boolean)).size
    archives.value = pickDistinct(records)
    archiveTotal.value = archiveResult.value.total
  } else {
    allArchiveCraftCount.value = 0
    archives.value = []
    archiveTotal.value = 0
  }
  if (galleryResult.status === 'fulfilled') {
    galleryWorks.value = galleryResult.value.records.slice(0, 3)
    workTotal.value = galleryResult.value.total
  } else {
    galleryWorks.value = []
    workTotal.value = 0
  }
  activeBanner.value = 0
  loading.value = false

  if (bannerResult.status === 'rejected' && recommendResult.status === 'rejected') {
    notice.value = '运营内容暂时无法加载，已为你展示站内精选。'
  }
}

/** 内容段落与首页主数据并行请求，任一失败只隐藏对应段落，不影响页面渲染。 */
async function loadHighlights() {
  highlightsLoading.value = true
  const [masterResult, courseResult, postResult] = await Promise.allSettled([
    fetchMasters(),
    fetchCourses({ page: 1, size: 3 }),
    fetchPosts({ page: 1, size: 3 }),
  ])

  if (masterResult.status === 'fulfilled') {
    masters.value = masterResult.value.filter((item) => item.realName).slice(0, 3)
  } else {
    masters.value = []
    console.warn('[home] 传承人数据加载失败，已隐藏该区块', masterResult.reason)
  }

  if (courseResult.status === 'fulfilled') {
    courses.value = courseResult.value.records.slice(0, 3)
  } else {
    courses.value = []
    console.warn('[home] 课程数据加载失败，已隐藏该区块', courseResult.reason)
  }

  if (postResult.status === 'fulfilled') {
    posts.value = postResult.value.records.slice(0, 3)
  } else {
    posts.value = []
    console.warn('[home] 社区动态加载失败，已隐藏该区块', postResult.reason)
  }

  highlightsLoading.value = false
}

function postThumb(post: Post) {
  const url = post.imageUrls?.[0]
  if (!url || brokenImages.value.has(`post-${post.id}`)) return ''
  return fileThumb(url, 192)
}

function formatPostTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

function placementUrl(item: OperationPlacement) {
  if (item.targetType === 'EXTERNAL') return item.linkUrl
  if (!item.targetId) return null
  const paths = { ARCHIVE: '/archives', WORK: '/gallery', COURSE: '/courses' } as const
  if (item.targetType === 'POST') return '/posts'
  const base = paths[item.targetType as keyof typeof paths]
  return base ? `${base}/${item.targetId}` : null
}

function archiveLink(archive: Archive) {
  return `/archives/${archive.id}`
}

function markBroken(key: string) {
  brokenImages.value = new Set(brokenImages.value).add(key)
}

function isCutoutCover(url?: string | null) {
  return Boolean(url && !url.includes('/works/'))
}

async function loadLearning() {
  if (!auth.isLoggedIn) return
  try {
    learning.value = await fetchDashboard()
  } catch {
    learning.value = null
  }
}

onMounted(() => {
  void loadHome()
  void loadHighlights()
  void loadLearning()
})
</script>

<template>
  <div class="home">
    <!-- 主视觉：有运营 Banner 时展示运营内容，没有时展示站内默认主视觉 -->
    <section class="hero cy-grain" aria-label="首页主视觉">
      <div v-if="loading" class="hero-shell">
        <div class="wrap">
          <div class="hero-skeleton cy-skeleton" aria-label="首页加载中" />
        </div>
      </div>

      <template v-else-if="currentBanner">
        <div class="hero-shell hero-shell--banner">
          <div class="hero-media" aria-hidden="true">
            <img
              v-if="currentBanner.imageUrl && !brokenImages.has(`banner-${currentBanner.id}`)"
              :src="fileThumb(currentBanner.imageUrl, 1600)"
              :alt="currentBanner.title"
              loading="eager"
              fetchpriority="high"
              decoding="async"
              @error="markBroken(`banner-${currentBanner.id}`)"
            />
          </div>
          <div class="wrap hero-inner">
            <div class="hero-grid">
              <div class="hero-copy">
                <p class="hero-eyebrow">国家级非物质文化遗产 · 数字档案</p>
                <h1 class="hero-title">{{ currentBanner.title }}</h1>
                <p v-if="currentBanner.subtitle" class="hero-lead">{{ currentBanner.subtitle }}</p>
                <div class="hero-actions">
                  <a v-if="placementUrl(currentBanner)" class="cta cta--solid" :href="placementUrl(currentBanner) || undefined">
                    查看详情<span aria-hidden="true">→</span>
                  </a>
                  <RouterLink to="/archives" class="cta cta--ghost">浏览非遗档案</RouterLink>
                </div>
                <div v-if="banners.length > 1" class="banner-controls" aria-label="切换 Banner">
                  <button type="button" class="banner-nav" aria-label="上一张" @click="stepBanner(-1)">‹</button>
                  <div class="banner-dots">
                    <button
                      v-for="(item, index) in banners"
                      :key="item.id"
                      type="button"
                      :class="{ on: activeBanner === index }"
                      :aria-label="`显示 ${item.title}`"
                      @click="activeBanner = index"
                    />
                  </div>
                  <button type="button" class="banner-nav" aria-label="下一张" @click="stepBanner(1)">›</button>
                </div>
                <dl class="hero-stats">
                  <div>
                    <dt>非遗档案</dt>
                    <dd>{{ archiveTotal || '—' }}<small v-if="archiveTotal">项</small></dd>
                  </div>
                  <div>
                    <dt>公开作品</dt>
                    <dd>{{ workTotal || '—' }}<small v-if="workTotal">件</small></dd>
                  </div>
                  <div><dt>点评维度</dt><dd>4<small>维</small></dd></div>
                  <div>
                    <dt>工艺门类</dt>
                    <dd>{{ craftTotal || '—' }}<small v-if="craftTotal">类</small></dd>
                  </div>
                </dl>
              </div>
            </div>
          </div>
        </div>
      </template>

      <div v-else class="hero-shell">
        <div class="hero-media">
          <img
            src="/covers/hero-ink.jpg"
            alt="博物馆射灯下的刺绣作品，丝线与针脚在暗部中显出光泽"
            loading="eager"
            fetchpriority="high"
            decoding="async"
          />
        </div>
        <div class="wrap hero-inner">
          <div class="hero-grid">
            <div class="hero-copy">
              <p class="hero-eyebrow">国家级非物质文化遗产 · 数字档案</p>
              <h1 class="hero-title">让手艺<br /><em>在数字里</em>继续生长</h1>
              <p class="hero-lead">
                非遗档案、学习练习与 AI 点评放在同一条路径上。上传一张作品，得到可执行的改进建议，再由传承人校准。
              </p>
              <div class="hero-actions">
                <RouterLink to="/studio" class="cta cta--solid">开始 AI 点评<span aria-hidden="true">→</span></RouterLink>
                <RouterLink to="/gallery" class="cta cta--ghost">逛逛数字展厅</RouterLink>
              </div>
              <dl class="hero-stats">
                <div>
                  <dt>非遗档案</dt>
                  <dd>{{ archiveTotal || '—' }}<small v-if="archiveTotal">项</small></dd>
                </div>
                <div>
                  <dt>公开作品</dt>
                  <dd>{{ workTotal || '—' }}<small v-if="workTotal">件</small></dd>
                </div>
                <div><dt>点评维度</dt><dd>4<small>维</small></dd></div>
                <div>
                  <dt>工艺门类</dt>
                  <dd>{{ craftTotal || '—' }}<small v-if="craftTotal">类</small></dd>
                </div>
              </dl>
            </div>
          </div>
        </div>
        <a href="#studio-showcase" class="hero-scroll" aria-label="向下浏览">
          <span>SCROLL</span>
          <i aria-hidden="true" />
        </a>
      </div>
    </section>

    <!-- 快捷探索缎带：保留全部延伸功能入口，告别干巴巴文字方框 -->
    <div class="explore-ribbon">
      <nav class="wrap explore-strip" aria-label="游艺与探索快捷入口">
        <span class="explore-label">展馆索引</span>
        <div class="explore-links">
          <RouterLink v-for="item in quickExplore" :key="item.to" :to="item.to">
            {{ item.title }}
          </RouterLink>
        </div>
      </nav>
    </div>

    <p v-if="notice" class="wrap notice" role="status">{{ notice }}</p>

    <!-- 继续学习：登录学员直接回到上次章节 -->
    <section v-if="continueCourse" class="wrap continue-section" aria-label="继续学习">
      <RouterLink :to="`/courses/${continueCourse.course.id}`" class="continue-card">
        <span class="continue-eyebrow">继续学习 / CONTINUE</span>
        <strong>{{ continueCourse.course.title }}</strong>
        <span class="continue-meta">
          已完成 {{ continueCourse.completedChapters }} / {{ continueCourse.totalChapters }} 章
          <template v-if="continueCourse.lastLearnedAt"> · 最近学习 {{ new Date(continueCourse.lastLearnedAt).toLocaleDateString('zh-CN') }}</template>
        </span>
        <span class="continue-progress" aria-hidden="true">
          <i :style="{ width: `${continueCourse.totalChapters ? (continueCourse.completedChapters / continueCourse.totalChapters) * 100 : 0}%` }" />
        </span>
        <span class="continue-go">回到课程 →</span>
      </RouterLink>
    </section>

    <!-- 01 · AI 工坊交互展台：突出“非遗档案 → AI 智评 → 传承人校准”核心闭环 -->
    <section id="studio-showcase" class="wrap section showcase-section" aria-labelledby="studio-showcase-title">
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">01 <span>/</span> 工坊</p>
          <h2 id="studio-showcase-title" class="sec-title">AI 工坊 · 四维智评与传承闭环</h2>
        </div>
        <RouterLink to="/studio" class="sec-link">进入完整工坊 →</RouterLink>
      </header>

      <div class="studio-showcase">
        <div class="showcase-tabs" role="tablist" aria-label="AI 工坊能力切换">
          <button
            v-for="(item, index) in studioAbilities"
            :key="item.tab"
            type="button"
            role="tab"
            class="showcase-tab"
            :class="{ active: activeAbilityIndex === index }"
            :aria-selected="activeAbilityIndex === index"
            @click="activeAbilityIndex = index"
          >
            <span class="tab-num">{{ item.num }}</span>
            <span class="tab-copy">
              <strong>{{ item.name }}</strong>
              <small>{{ item.title }}</small>
            </span>
            <span class="tab-arrow" aria-hidden="true">→</span>
          </button>
        </div>

        <article class="showcase-stage cy-grain">
          <figure class="stage-media">
            <img :src="activeAbility.image" :alt="activeAbility.imageAlt" loading="lazy" decoding="async" />
          </figure>
          <div class="stage-body">
            <div class="stage-top">
              <span class="stage-model">{{ activeAbility.model }}</span>
              <span class="stage-idx">{{ activeAbility.num }} / 04</span>
            </div>
            <h3>AI {{ activeAbility.name }} · {{ activeAbility.title }}</h3>
            <p class="stage-desc">{{ activeAbility.desc }}</p>
            <ol class="stage-steps">
              <li v-for="(step, idx) in activeAbility.steps" :key="step">
                <span>0{{ idx + 1 }}</span>{{ step }}
              </li>
            </ol>
            <div class="stage-actions">
              <RouterLink :to="{ path: '/studio', query: { tab: activeAbility.tab } }" class="cta cta--solid">
                体验 AI {{ activeAbility.name }}<span aria-hidden="true">→</span>
              </RouterLink>
              <RouterLink to="/archives" class="cta cta--ghost">查看对照档案</RouterLink>
            </div>
          </div>
        </article>
      </div>
    </section>

    <!-- 02 · 数字展厅精选：真实公开作品与 AI 评分 -->
    <section
      v-if="loading || galleryWorks.length > 0"
      class="wrap section gallery-section"
      aria-labelledby="gallery-title"
    >
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">02 <span>/</span> 展厅</p>
          <h2 id="gallery-title" class="sec-title">数字展厅精选</h2>
        </div>
        <RouterLink to="/gallery" class="sec-link">逛逛全部作品 →</RouterLink>
      </header>

      <div v-if="loading" class="three-col" aria-hidden="true">
        <div v-for="n in 3" :key="n" class="card-skeleton">
          <div class="skeleton-cover cy-skeleton" />
          <div class="skeleton-line cy-skeleton" />
          <div class="skeleton-line skeleton-line--short cy-skeleton" />
        </div>
      </div>

      <div v-else class="three-col">
        <RouterLink
          v-for="(item, index) in galleryWorks"
          :key="item.id"
          v-reveal="index * 60"
          :to="`/gallery/${item.id}`"
          class="work-card"
        >
          <figure class="work-media">
            <img
              v-if="(item.coverUrl || item.imageUrl) && !brokenImages.has(`work-${item.id}`)"
              :src="fileThumb(item.coverUrl || item.imageUrl, 720)"
              :alt="item.title"
              loading="lazy"
              decoding="async"
              @error="markBroken(`work-${item.id}`)"
            />
            <span v-else class="media-fallback">{{ item.title.slice(0, 1) }}</span>
            <span v-if="item.aiScore != null" class="work-score">{{ item.aiScore }}<small>分</small></span>
          </figure>
          <div class="work-meta-line">
            <span class="craft">{{ item.tag ? workTagLabels[item.tag] : '展厅作品' }}</span>
            <span v-if="item.archiveName" class="work-archive">{{ item.archiveName }}</span>
          </div>
          <h3>{{ item.title }}</h3>
          <p>{{ item.description || item.craftStory || '进入展厅查看工艺说明与 AI 四维评分详情。' }}</p>
        </RouterLink>
      </div>
    </section>

    <!-- 03 · 档案精选：跨门类不重复代表作 -->
    <section class="wrap section featured" aria-labelledby="featured-title">
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">03 <span>/</span> 档案</p>
          <h2 id="featured-title" class="sec-title">非遗档案精选</h2>
        </div>
        <RouterLink to="/archives" class="sec-link">查看全部档案 →</RouterLink>
      </header>

      <div v-if="loading" class="featured-grid">
        <div class="skeleton-lead cy-skeleton" aria-hidden="true" />
        <div class="featured-side" aria-hidden="true">
          <div class="skeleton-row cy-skeleton" />
          <div class="skeleton-row cy-skeleton" />
        </div>
      </div>

      <div v-else-if="archives.length === 0" class="cy-state">
        <h3>档案正在整理中</h3>
        <p>可先前往数字展厅浏览已公开作品，或进入 AI 工坊练习。</p>
        <RouterLink to="/gallery" class="cy-btn">前往数字展厅</RouterLink>
      </div>

      <div v-else class="featured-grid">
        <RouterLink
          v-if="archives[0]"
          v-reveal
          :to="archiveLink(archives[0])"
          class="feature-lead"
        >
          <figure class="feature-lead-media">
            <img
              v-if="archives[0].coverUrl && !brokenImages.has(`archive-${archives[0].id}`)"
              :class="{ 'is-cutout': isCutoutCover(archives[0].coverUrl) }"
              :src="fileThumb(archives[0].coverUrl, 900)"
              :alt="archives[0].name"
              loading="lazy"
              decoding="async"
              @error="markBroken(`archive-${archives[0].id}`)"
            />
            <span v-else class="media-fallback">{{ archives[0].name.slice(0, 1) }}</span>
          </figure>
          <div class="feature-lead-body">
            <span class="craft">{{ archives[0].craftType }}</span>
            <h3>{{ archives[0].name }}</h3>
            <p class="feature-intro">{{ archives[0].intro || '查看工序、工具与历史脉络。' }}</p>
            <span class="feature-meta">
              {{ archives[0].region || archives[0].heritageLevel || '国家级非遗' }}
              <span class="feature-arrow" aria-hidden="true">→</span>
            </span>
          </div>
        </RouterLink>

        <div class="featured-side">
          <RouterLink
            v-for="(item, index) in archives.slice(1)"
            :key="item.id"
            v-reveal="index * 60 + 60"
            :to="archiveLink(item)"
            class="feature-row"
          >
            <figure class="feature-row-media">
              <img
                v-if="item.coverUrl && !brokenImages.has(`archive-${item.id}`)"
                :class="{ 'is-cutout': isCutoutCover(item.coverUrl) }"
                :src="fileThumb(item.coverUrl, 480)"
                :alt="item.name"
                loading="lazy"
                decoding="async"
                @error="markBroken(`archive-${item.id}`)"
              />
              <span v-else class="media-fallback">{{ item.name.slice(0, 1) }}</span>
            </figure>
            <div class="feature-row-body">
              <span class="craft">{{ item.craftType }}</span>
              <h3>{{ item.name }}</h3>
              <span class="feature-meta">
                {{ item.region || item.heritageLevel || '国家级非遗' }}
                <span class="feature-arrow" aria-hidden="true">→</span>
              </span>
            </div>
          </RouterLink>
        </div>
      </div>
    </section>

    <!-- 04 · 传承人 -->
    <section
      v-if="highlightsLoading || masters.length > 0"
      class="wrap section masters"
      aria-labelledby="masters-title"
    >
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">04 <span>/</span> 传承人</p>
          <h2 id="masters-title" class="sec-title">手艺背后的人</h2>
        </div>
        <span class="sec-note">经平台审核认证</span>
      </header>

      <div v-if="highlightsLoading" class="three-col" aria-hidden="true">
        <div v-for="n in 3" :key="n" class="card-skeleton">
          <div class="skeleton-portrait cy-skeleton" />
          <div class="skeleton-line cy-skeleton" />
          <div class="skeleton-line skeleton-line--short cy-skeleton" />
        </div>
      </div>

      <div v-else class="three-col">
        <RouterLink
          v-for="(item, index) in masters"
          :key="item.userId"
          v-reveal="index * 60"
          :to="`/masters/${item.userId}`"
          class="person"
        >
          <figure class="person-media">
            <img
              v-if="item.avatarUrl && !brokenImages.has(`master-${item.userId}`)"
              :src="fileThumb(item.avatarUrl, 480)"
              :alt="item.realName"
              loading="lazy"
              decoding="async"
              @error="markBroken(`master-${item.userId}`)"
            />
            <span v-else class="media-fallback">{{ item.realName.slice(0, 1) }}</span>
          </figure>
          <h3>{{ item.realName }}</h3>
          <span class="craft">{{ item.craftType }} · 认证传承人</span>
          <p>{{ item.bio || '在档案与练习之间，带学生一步步走近这门手艺。' }}</p>
        </RouterLink>

        <RouterLink
          v-if="!highlightsLoading && masters.length < 3"
          v-reveal="masters.length * 60"
          to="/apply-master"
          class="person person--invite"
        >
          <div class="invite-seal" aria-hidden="true">承</div>
          <h3>成为下一位传承人</h3>
          <span class="craft">提交资料 · 平台审核</span>
          <p>把手上的技艺写进档案，让更多人跟着你学。</p>
        </RouterLink>
      </div>
    </section>

    <!-- 05 · 课程 -->
    <section
      v-if="highlightsLoading || courses.length > 0"
      class="wrap section courses"
      aria-labelledby="courses-title"
    >
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">05 <span>/</span> 课程</p>
          <h2 id="courses-title" class="sec-title">跟着工序学一门手艺</h2>
        </div>
        <RouterLink to="/courses" class="sec-link">查看全部课程 →</RouterLink>
      </header>

      <div v-if="highlightsLoading" class="three-col" aria-hidden="true">
        <div v-for="n in 3" :key="n" class="card-skeleton">
          <div class="skeleton-cover cy-skeleton" />
          <div class="skeleton-line cy-skeleton" />
          <div class="skeleton-line skeleton-line--short cy-skeleton" />
        </div>
      </div>

      <div v-else class="three-col">
        <RouterLink
          v-for="(item, index) in courses"
          :key="item.id"
          v-reveal="index * 60"
          :to="`/courses/${item.id}`"
          class="course-card"
        >
          <figure class="course-media">
            <img
              v-if="item.coverUrl && !brokenImages.has(`course-${item.id}`)"
              :src="fileThumb(item.coverUrl, 640)"
              :alt="item.title"
              loading="lazy"
              decoding="async"
              @error="markBroken(`course-${item.id}`)"
            />
            <span v-else class="media-fallback">{{ item.craftType.slice(0, 1) }}</span>
          </figure>
          <span class="craft">
            {{ difficultyNames[item.difficulty]
            }}<template v-if="item.chapterCount"> · {{ item.chapterCount }} 课时</template>
          </span>
          <h3>{{ item.title }}</h3>
          <p>{{ item.teacherName || item.intro || '进入课程查看章节与练习安排。' }}</p>
        </RouterLink>
      </div>
    </section>

    <!-- 06 · 社区 -->
    <section
      v-if="highlightsLoading || posts.length > 0"
      class="wrap section community"
      aria-labelledby="community-title"
    >
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">06 <span>/</span> 社区</p>
          <h2 id="community-title" class="sec-title">正在发生的交流</h2>
        </div>
        <RouterLink to="/posts" class="sec-link">进入社区 →</RouterLink>
      </header>

      <div v-if="highlightsLoading" class="post-list" aria-hidden="true">
        <div v-for="n in 3" :key="n" class="post-skeleton">
          <div class="skeleton-line cy-skeleton" />
          <div class="skeleton-line skeleton-line--short cy-skeleton" />
        </div>
      </div>

      <div v-else class="post-list">
        <RouterLink
          v-for="(item, index) in posts"
          :key="item.id"
          v-reveal="index * 60"
          to="/posts"
          class="post-row"
          :class="{ 'post-row--noimg': !postThumb(item) }"
        >
          <div class="post-main">
            <div class="post-head">
              <h3>{{ item.author?.nickname ?? '承艺用户' }}</h3>
              <span class="craft">#{{ item.topic }}</span>
              <time>{{ formatPostTime(item.createdAt) }}</time>
            </div>
            <p>{{ item.content }}</p>
          </div>
          <figure v-if="postThumb(item)" class="post-thumb">
            <img
              :src="postThumb(item)"
              alt="动态配图"
              loading="lazy"
              decoding="async"
              @error="markBroken(`post-${item.id}`)"
            />
          </figure>
        </RouterLink>
      </div>
    </section>

    <!-- 07 · 运营推荐：有配置时才展示，避免空区块 -->
    <section
      v-if="!loading && recommendations.length > 0"
      class="wrap section recommend"
      aria-labelledby="recommend-title"
    >
      <header class="sec-head">
        <div class="sec-heading">
          <p class="sec-eyebrow">07 <span>/</span> 推荐</p>
          <h2 id="recommend-title" class="sec-title">首页推荐</h2>
        </div>
        <span class="sec-note">由内容运营配置实时发布</span>
      </header>
      <div class="rec-grid">
        <component
          :is="placementUrl(item) ? 'a' : 'article'"
          v-for="(item, index) in recommendations"
          :key="item.id"
          v-reveal="index * 60"
          :href="placementUrl(item) || undefined"
          class="rec-card"
          :class="placementUrl(item) ? 'rec-card--link' : 'rec-card--static'"
        >
          <figure class="rec-media">
            <img
              v-if="item.imageUrl && !brokenImages.has(`recommend-${item.id}`)"
              :src="fileThumb(item.imageUrl, 720)"
              :alt="item.title"
              loading="lazy"
              decoding="async"
              @error="markBroken(`recommend-${item.id}`)"
            />
            <span v-else class="media-fallback">{{ item.title.slice(0, 1) }}</span>
          </figure>
          <div class="rec-body">
            <span class="craft">{{ item.targetType === 'NONE' ? '站内推荐' : '精选内容' }}</span>
            <h3>{{ item.title }}</h3>
            <p>{{ item.subtitle || '查看公开内容详情。' }}</p>
            <span v-if="placementUrl(item)" class="rec-link">查看详情 →</span>
          </div>
        </component>
      </div>
    </section>

    <!-- 引言带：深色墨面 + 印章署名 -->
    <section class="quote-band cy-grain" aria-label="传承寄语">
      <div class="wrap quote-inner">
        <blockquote class="quote-text">手艺不是过去，是<em>还在生长</em>的时间。</blockquote>
        <div class="quote-sign">
          <span class="quote-seal" aria-hidden="true">承</span>
          <div>
            <p class="quote-name">承艺 · 非遗数字档案</p>
            <p class="quote-en">CHENGYI ARCHIVE</p>
          </div>
        </div>
      </div>
    </section>

    <!-- 08 · 收尾引导 -->
    <section v-reveal class="closing" aria-labelledby="closing-title">
      <div class="wrap closing-inner">
        <p class="sec-eyebrow">08 <span>/</span> 开始</p>
        <h2 id="closing-title" class="closing-title">把手艺，<br />交给下一位传承人。</h2>
        <p class="closing-lead">
          上传第一件练习，四维评分、问题定位与改进建议全程留痕；再由传承人校准，让一次练习成为可以回看的手艺档案。
        </p>
        <div class="closing-actions">
          <RouterLink to="/studio" class="cta cta--solid">进入 AI 工坊<span aria-hidden="true">→</span></RouterLink>
          <RouterLink to="/apply-master" class="cta cta--line">申请成为传承人</RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped src="../styles/home/hero.css"></style>
<style scoped src="../styles/home/sections.css"></style>
<style scoped src="../styles/home/closing.css"></style>
