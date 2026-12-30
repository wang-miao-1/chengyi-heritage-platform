<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import axios from 'axios'
import { fetchArchive, fetchRelatedArchives, type Archive } from '@/api/archive'
import { useAuthStore } from '@/stores/auth'
import { fetchInteractionStatus, toggleFavorite } from '@/api/interaction'
import { fileThumb } from '@/utils/image'
import ImageLightbox from '@/components/ImageLightbox.vue'
import ReportDialog from '@/components/ReportDialog.vue'
import { useToast } from '@/composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { toast } = useToast()
const loading = ref(true)
const error = ref('')
const archive = ref<Archive | null>(null)
const related = ref<Archive[]>([])
const relatedLoading = ref(false)
const relatedError = ref('')
const coverBroken = ref(false)
const brokenGallery = ref<Set<number>>(new Set())
const masterAvatarBroken = ref(false)
const brokenRelated = ref<Set<number>>(new Set())
const faved = ref(false)
const favLoading = ref(false)
const favoriteStatusError = ref('')
const reportOpen = ref(false)

const allowedTags = new Set(['P', 'BR', 'H2', 'H3', 'H4', 'UL', 'OL', 'LI', 'STRONG', 'EM', 'B', 'I', 'U', 'S', 'BLOCKQUOTE', 'PRE', 'CODE', 'A', 'IMG', 'FIGURE', 'FIGCAPTION', 'TABLE', 'THEAD', 'TBODY', 'TR', 'TH', 'TD'])
const droppedTags = new Set(['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'LINK', 'META', 'BASE', 'FORM', 'INPUT', 'BUTTON', 'TEXTAREA', 'SELECT', 'OPTION', 'SVG', 'MATH'])

function safeUrl(value: string, allowAnchor = false) {
  const url = value.trim()
  if ((url.startsWith('/') && !url.startsWith('//')) || /^https?:\/\//i.test(url) || (allowAnchor && url.startsWith('#'))) return url
  return null
}

function sanitizeRichText(html: string) {
  const document = new DOMParser().parseFromString(`<div>${html}</div>`, 'text/html')
  const root = document.body.firstElementChild
  if (!root) return ''
  Array.from(root.querySelectorAll('*')).forEach((element) => {
    if (droppedTags.has(element.tagName)) {
      element.remove()
      return
    }
    if (!allowedTags.has(element.tagName)) {
      element.replaceWith(...Array.from(element.childNodes))
      return
    }
    Array.from(element.attributes).forEach((attribute) => {
      const keep = (element.tagName === 'A' && attribute.name === 'href')
        || (element.tagName === 'IMG' && ['src', 'alt'].includes(attribute.name))
        || (['TH', 'TD'].includes(element.tagName) && ['colspan', 'rowspan'].includes(attribute.name) && /^\d+$/.test(attribute.value))
      if (!keep) element.removeAttribute(attribute.name)
    })
    if (element.tagName === 'A') {
      const href = safeUrl(element.getAttribute('href') ?? '', true)
      if (href) {
        element.setAttribute('href', href)
        element.setAttribute('rel', 'noopener noreferrer nofollow')
      } else {
        element.removeAttribute('href')
      }
    }
    if (element.tagName === 'IMG') {
      const src = safeUrl(element.getAttribute('src') ?? '')
      if (src) {
        element.setAttribute('src', src)
        element.setAttribute('loading', 'lazy')
      } else {
        element.remove()
      }
    }
  })
  return root.innerHTML
}

const safeRichContent = computed(() => archive.value?.richContent ? sanitizeRichText(archive.value.richContent) : '')

async function loadRelated(id: string) {
  relatedLoading.value = true
  relatedError.value = ''
  related.value = []
  brokenRelated.value = new Set()
  try {
    related.value = await fetchRelatedArchives(id)
  } catch {
    relatedError.value = '相关推荐加载失败。'
  } finally {
    relatedLoading.value = false
  }
}

async function loadFavoriteStatus(id: number) {
  faved.value = false
  favoriteStatusError.value = ''
  if (!auth.isLoggedIn) return
  try {
    const status = await fetchInteractionStatus('ARCHIVE', [id])
    faved.value = Boolean(status[id]?.favorited)
  } catch {
    favoriteStatusError.value = '收藏状态暂时无法读取，点击收藏时可重试。'
  }
}

async function load() {
  const id = String(route.params.id ?? '')
  if (!id) return
  loading.value = true
  error.value = ''
  archive.value = null
  coverBroken.value = false
  brokenGallery.value = new Set()
  masterAvatarBroken.value = false
  brokenRelated.value = new Set()
  viewerIndex.value = null
  try {
    archive.value = await fetchArchive(id)
    void loadRelated(id)
    void loadFavoriteStatus(archive.value.id)
  } catch (cause) {
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? (cause.response?.status === 404 ? '档案不存在或已下架' : '档案加载失败，请稍后重试')
      : '档案加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function ensureLogin() {
  if (auth.isLoggedIn) return true
  void router.push({ name: 'login', query: { redirect: route.fullPath } })
  return false
}

function openReport() {
  if (ensureLogin()) reportOpen.value = true
}

async function handleFavorite() {
  if (!archive.value || !ensureLogin() || favLoading.value) return
  favLoading.value = true
  const previous = faved.value
  faved.value = !previous
  try {
    const result = await toggleFavorite('ARCHIVE', archive.value.id)
    faved.value = result.favorited
    favoriteStatusError.value = ''
  } catch (cause) {
    faved.value = previous
    toast(axios.isAxiosError(cause) ? cause.response?.data?.message ?? '收藏操作失败' : '收藏操作失败', 'error')
  } finally {
    favLoading.value = false
  }
}

function markGalleryBroken(index: number) {
  brokenGallery.value = new Set(brokenGallery.value).add(index)
}

// 相关推荐封面加载失败时退回纹样占位，避免出现破图
function markRelatedBroken(id: number) {
  brokenRelated.value = new Set(brokenRelated.value).add(id)
}

function formatRange(start?: number | null, end?: number | null) {
  if (start == null && end == null) return ''
  return `${start ?? 0} 秒${end != null ? ` – ${end} 秒` : '起'}`
}

// 图片查看器：封面（无视频时）与图集合并为同一组，可左右连续切换
const viewerIndex = ref<number | null>(null)
const isZoomableUrl = (value: string) => /^https?:\/\//i.test(value) || value.startsWith('/')

const viewerImages = computed(() => {
  const data = archive.value
  if (!data) return []
  const list: { src: string; alt: string; key: string }[] = []
  const coverSrc = fileThumb(data.coverUrl, 1200)
  if (!data.coverVideoUrl && coverSrc && !coverBroken.value && isZoomableUrl(coverSrc)) {
    list.push({ src: coverSrc, alt: `${data.name} 工艺封面`, key: 'cover' })
  }
  data.galleryUrls.forEach((url, index) => {
    if (brokenGallery.value.has(index) || !isZoomableUrl(url)) return
    list.push({ src: url, alt: `${data.name} 图集第 ${index + 1} 幅`, key: `gallery-${index}` })
  })
  return list
})

const coverZoomable = computed(() => viewerImages.value.some((item) => item.key === 'cover'))

function openViewer(key: string) {
  const index = viewerImages.value.findIndex((item) => item.key === key)
  if (index >= 0) viewerIndex.value = index
}

watch(() => route.params.id, () => void load(), { immediate: true })
</script>

<template>
  <div class="cy-page">
    <div class="cy-container">
      <!-- 加载骨架：保持与正文一致的双栏节奏，避免布局跳动 -->
      <div v-if="loading" class="hero-skeleton" aria-busy="true" aria-label="档案详情加载中">
        <div class="cy-skeleton sk-cover" />
        <div class="cy-card sk-info">
          <div class="cy-skeleton sk-line lg" />
          <div class="cy-skeleton sk-line" />
          <div class="cy-skeleton sk-line short" />
          <div class="cy-skeleton sk-block" />
        </div>
      </div>

      <div v-else-if="error" class="cy-card state-panel" role="alert">
        <p class="state-kicker">档案读取中断</p>
        <h2>{{ error }}</h2>
        <p class="state-note">可以重新加载，或回到档案列表继续浏览。</p>
        <div class="state-actions">
          <button type="button" class="cy-btn-solid" @click="load">重新加载</button>
          <RouterLink to="/archives" class="cy-btn">返回档案列表</RouterLink>
        </div>
      </div>

      <template v-else-if="archive">
        <nav class="crumb" aria-label="面包屑">
          <RouterLink to="/archives">非遗档案</RouterLink><span>/</span>
          <span>{{ archive.categoryName || archive.craftType }}</span><span>/</span>
          <span class="now">{{ archive.name }}</span>
        </nav>

        <!-- 顶部：大图 + 信息卡 -->
        <header class="hero">
          <figure class="hero-figure">
            <div class="figure-media">
              <video v-if="archive.coverVideoUrl" class="hero-video" :src="archive.coverVideoUrl" controls preload="metadata">
                您的浏览器不支持视频播放。
              </video>
              <template v-else-if="archive.coverUrl && !coverBroken">
                <img
                  :src="fileThumb(archive.coverUrl, 1200)"
                  :alt="`${archive.name} 工艺封面`"
                  loading="eager"
                  decoding="async"
                  fetchpriority="high"
                  @error="coverBroken = true"
                />
                <button
                  v-if="coverZoomable"
                  type="button"
                  class="media-zoom"
                  :aria-label="`放大查看「${archive.name}」工艺封面`"
                  @click="openViewer('cover')"
                />
              </template>
              <div v-else class="cover-pattern" role="img" :aria-label="`${archive.name} 封面纹样占位`">
                <span class="pattern-seal" aria-hidden="true">艺</span>
                <span class="pattern-text">{{ archive.craftType }}</span>
              </div>
            </div>
            <figcaption class="figure-meta">
              <span>图版 · {{ archive.craftType }}</span>
              <span>NO. {{ String(archive.id).padStart(3, '0') }}</span>
            </figcaption>
          </figure>

          <aside class="hero-info cy-card">
            <p class="eyebrow">非遗档案 · ARCHIVE</p>
            <h1>{{ archive.name }}</h1>
            <p class="intro">{{ archive.intro || '暂无简介' }}</p>

            <dl class="meta">
              <div class="meta-item">
                <dt>工艺类别</dt>
                <dd>{{ archive.categoryName || archive.craftType }}</dd>
              </div>
              <div class="meta-item">
                <dt>所属地区</dt>
                <dd>{{ archive.region || '待考' }}</dd>
              </div>
              <div class="meta-item">
                <dt>保护级别</dt>
                <dd>{{ archive.heritageLevel || '未定级' }}</dd>
              </div>
              <div class="meta-item">
                <dt>档案浏览</dt>
                <dd>{{ archive.viewCount }} 次</dd>
              </div>
            </dl>

            <div v-if="archive.tags.length" class="tag-row">
              <span class="tag-label">关键词</span>
              <div class="tags">
                <span v-for="item in archive.tags" :key="item" class="tag">#{{ item }}</span>
              </div>
            </div>

            <div v-if="archive.master" class="master">
              <img
                v-if="archive.master.avatarUrl && !masterAvatarBroken"
                :src="fileThumb(archive.master.avatarUrl, 160)"
                :alt="`${archive.master.nickname} 头像`"
                loading="lazy"
                decoding="async"
                @error="masterAvatarBroken = true"
              />
              <span v-else class="master-avatar" aria-hidden="true">{{ archive.master.nickname.slice(0, 1) }}</span>
              <div class="master-text">
                <span class="master-label">关联传承人</span>
                <strong>{{ archive.master.nickname }}</strong>
                <p v-if="archive.master.bio">{{ archive.master.bio }}</p>
              </div>
            </div>

            <div class="hero-actions">
              <RouterLink :to="{ path: '/studio', query: { archiveId: archive.id } }" class="cy-btn-solid cta">用 AI 点评我的作品</RouterLink>
              <button
                type="button"
                class="fav-btn"
                :class="{ on: faved }"
                :disabled="favLoading"
                :aria-pressed="faved"
                @click="handleFavorite"
              >
                <span class="fav-mark" aria-hidden="true">{{ faved ? '★' : '☆' }}</span>
                {{ favLoading ? '处理中' : faved ? '已收藏' : '收藏' }}
              </button>
              <button type="button" class="fav-btn" @click="openReport">举报</button>
            </div>
            <p v-if="favoriteStatusError" class="inline-error" role="alert">{{ favoriteStatusError }}</p>
          </aside>
        </header>

        <section v-if="safeRichContent" class="block">
          <div class="cy-section-head">
            <h2>技艺档案</h2>
            <span>档案整理者录入的图文资料</span>
          </div>
          <div class="rich-text" v-html="safeRichContent" />
        </section>

        <section v-if="archive.history" class="block">
          <div class="cy-section-head">
            <h2>历史脉络</h2>
            <span>技艺流变与地域记忆</span>
          </div>
          <p class="prose">{{ archive.history }}</p>
        </section>

        <section v-if="archive.toolsMaterial" class="block">
          <div class="cy-section-head">
            <h2>工具与材料</h2>
            <span>工序所用器具与原料</span>
          </div>
          <p class="prose">{{ archive.toolsMaterial }}</p>
        </section>

        <section class="block">
          <div class="cy-section-head">
            <h2>图集</h2>
            <span>{{ archive.galleryUrls.length }} 幅</span>
          </div>
          <div v-if="archive.galleryUrls.length" class="gallery-grid">
            <template v-for="(url, index) in archive.galleryUrls" :key="url">
              <button
                v-if="!brokenGallery.has(index) && isZoomableUrl(url)"
                type="button"
                class="gallery-item"
                :aria-label="`放大查看「${archive.name}」图集第 ${index + 1} 幅`"
                @click="openViewer(`gallery-${index}`)"
              >
                <img
                  :src="url"
                  :alt="`${archive.name} 图集第 ${index + 1} 幅`"
                  loading="lazy"
                  decoding="async"
                  @error="markGalleryBroken(index)"
                />
              </button>
              <img
                v-else-if="!brokenGallery.has(index)"
                :src="url"
                :alt="`${archive.name} 图集第 ${index + 1} 幅`"
                loading="lazy"
                decoding="async"
                @error="markGalleryBroken(index)"
              />
              <div v-else class="media-fallback" role="img" :aria-label="`${archive.name} 图集第 ${index + 1} 幅暂时无法显示`">图片暂时无法显示</div>
            </template>
          </div>
          <p v-else class="empty-line">该档案暂未录入图集。</p>
        </section>

        <section class="block">
          <div class="cy-section-head">
            <h2>影像记录</h2>
            <span>{{ archive.videoClips.length }} 段</span>
          </div>
          <div v-if="archive.videoClips.length" class="video-grid">
            <figure v-for="clip in archive.videoClips" :key="`${clip.url}-${clip.sort}`">
              <video :src="clip.url" controls preload="metadata">您的浏览器不支持视频播放。</video>
              <figcaption>
                <strong>{{ clip.title }}</strong>
                <span v-if="formatRange(clip.startSeconds, clip.endSeconds)">{{ formatRange(clip.startSeconds, clip.endSeconds) }}</span>
              </figcaption>
            </figure>
          </div>
          <p v-else class="empty-line">该档案暂未录入视频。</p>
        </section>

        <section class="block">
          <div class="cy-section-head">
            <h2>工序步骤</h2>
            <span>{{ archive.steps?.length ?? 0 }} 道工序</span>
          </div>
          <ol v-if="archive.steps?.length" class="timeline">
            <li v-for="step in archive.steps" :key="step.seq" class="timeline-item">
              <div class="timeline-rail">
                <span class="step-seal">{{ String(step.seq).padStart(2, '0') }}</span>
              </div>
              <article class="step-card">
                <div class="step-head">
                  <span class="step-kicker">工序 {{ String(step.seq).padStart(2, '0') }}</span>
                  <h3>{{ step.title }}</h3>
                </div>
                <p class="step-desc">{{ step.content || '暂无文字说明' }}</p>
                <span v-if="formatRange(step.startSeconds, step.endSeconds)" class="time-chip">
                  影像 {{ formatRange(step.startSeconds, step.endSeconds) }}
                </span>
                <video v-if="step.mediaUrl" class="step-video" :src="step.mediaUrl" controls preload="metadata">
                  您的浏览器不支持工序媒体播放。
                </video>
              </article>
            </li>
          </ol>
          <p v-else class="empty-line">该档案暂未录入工序步骤。</p>
        </section>

        <section class="block">
          <div class="cy-section-head">
            <h2>相关推荐</h2>
            <span>同一谱系的档案</span>
          </div>
          <div v-if="relatedLoading" class="related-grid" aria-busy="true" aria-label="相关推荐加载中">
            <div v-for="index in 3" :key="index" class="cy-card related-skeleton cy-skeleton" />
          </div>
          <p v-else-if="relatedError" class="inline-error" role="alert">
            {{ relatedError }}
            <button type="button" @click="loadRelated(String(route.params.id))">重试</button>
          </p>
          <p v-else-if="related.length === 0" class="empty-line">暂无相关公开档案。</p>
          <div v-else class="related-grid">
            <RouterLink
              v-for="item in related"
              :key="item.id"
              :to="`/archives/${item.id}`"
              class="related-card cy-card cy-card--hover"
            >
              <div class="related-media">
                <img
                  v-if="item.coverUrl && !brokenRelated.has(item.id)"
                  :src="fileThumb(item.coverUrl, 480)"
                  :alt="`${item.name} 封面`"
                  loading="lazy"
                  decoding="async"
                  @error="markRelatedBroken(item.id)"
                />
                <div v-else class="related-fallback" role="img" :aria-label="`${item.name} 封面纹样占位`">{{ item.craftType }}</div>
              </div>
              <div class="related-body">
                <span class="related-kicker">{{ item.categoryName || item.craftType }}</span>
                <h3>{{ item.name }}</h3>
                <p>{{ item.region || '地区暂未录入' }}</p>
              </div>
            </RouterLink>
          </div>
        </section>
      </template>
    </div>
    <ImageLightbox v-model="viewerIndex" :images="viewerImages" />
    <ReportDialog v-if="archive" :open="reportOpen" target-type="ARCHIVE" :target-id="archive.id" :target-title="archive.name" @close="reportOpen = false" />
  </div>
</template>

<style scoped>
/* 面包屑 */
.crumb { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 20px; color: var(--dai-soft); font-size: 13px; }
.crumb a { color: var(--dai); }
.crumb a:hover { color: var(--cinnabar); }
.crumb .now { color: var(--ink); }

/* 顶部大图 + 信息卡 */
.hero { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(320px, 1fr); gap: 32px; align-items: stretch; margin-bottom: 48px; }
.hero-figure { display: flex; flex-direction: column; margin: 0; overflow: hidden; border: 1px solid var(--line); background: var(--paper); }
.figure-media { position: relative; flex: 1; min-height: 320px; aspect-ratio: 4 / 3; overflow: hidden; background: var(--bg-deep); }
.figure-media img,
.figure-media video { position: absolute; inset: 0; display: block; width: 100%; height: 100%; }
.figure-media img { object-fit: cover; transition: transform 240ms var(--ease-out); }
.figure-media video { background: #1d1a16; object-fit: contain; }
.hero-figure:hover .figure-media img { transform: scale(1.025); }
.media-zoom { position: absolute; inset: 0; z-index: 1; width: 100%; height: 100%; padding: 0; border: 0; background: transparent; cursor: zoom-in; }
.media-zoom:focus-visible { outline: 2px solid var(--cinnabar); outline-offset: -4px; }
.figure-meta { display: flex; justify-content: space-between; gap: 12px; padding: 10px 16px; border-top: 1px solid var(--line-soft); color: var(--dai-soft); font-size: 12px; letter-spacing: .08em; }
.cover-pattern {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  background-color: var(--bg-deep);
  background-image:
    repeating-linear-gradient(45deg, rgba(63, 85, 96, .07) 0 1px, transparent 1px 14px),
    repeating-linear-gradient(-45deg, rgba(166, 75, 60, .05) 0 1px, transparent 1px 14px);
}
.pattern-seal { display: grid; place-items: center; width: 66px; height: 66px; border: 2px solid var(--cinnabar); background: rgba(252, 250, 245, .55); color: var(--cinnabar); font-family: var(--serif); font-size: 30px; transform: rotate(-3deg); }
.pattern-text { color: var(--dai); font-family: var(--serif); font-size: 17px; letter-spacing: .28em; }

.hero-info { display: flex; flex-direction: column; padding: 28px 30px 26px; border-top: 2px solid var(--cinnabar); box-shadow: var(--shadow-card); }
.hero-info .eyebrow { margin-bottom: 10px; }
.hero-info h1 { margin: 0 0 12px; font-family: var(--serif); font-size: clamp(26px, 2.4vw, 36px); font-weight: 600; line-height: 1.35; letter-spacing: .04em; }
.intro { margin: 0 0 18px; color: var(--dai-soft); font-size: 14px; line-height: 1.9; overflow-wrap: anywhere; }

.meta { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 20px; margin: 0 0 18px; }
.meta-item { padding: 10px 0; border-top: 1px solid var(--line-soft); }
.meta-item dt { color: var(--dai-soft); font-size: 11px; letter-spacing: .12em; }
.meta-item dd { margin: 3px 0 0; color: var(--ink); font-size: 14px; overflow-wrap: anywhere; }

.tag-row { display: flex; gap: 10px; align-items: flex-start; margin-bottom: 18px; }
.tag-label { flex: 0 0 auto; padding-top: 4px; color: var(--dai-soft); font-size: 11px; letter-spacing: .12em; }
.tags { display: flex; flex-wrap: wrap; gap: 6px; }
.tag { padding: 2px 9px; border: 1px solid var(--line); background: var(--paper-2); color: var(--dai); font-size: 12px; }

.master { display: flex; gap: 12px; align-items: flex-start; margin-bottom: 18px; padding: 14px; border: 1px solid var(--line-soft); background: var(--paper-2); }
.master img, .master-avatar { flex: 0 0 auto; width: 44px; height: 44px; border-radius: 50%; object-fit: cover; }
.master-avatar { display: grid; place-items: center; background: var(--dai); color: var(--paper); font-family: var(--serif); font-size: 18px; }
.master-label { display: block; color: var(--dai-soft); font-size: 11px; letter-spacing: .12em; }
.master-text { min-width: 0; }
.master-text strong { display: block; margin-top: 2px; font-family: var(--serif); font-size: 15px; font-weight: 600; }
.master-text p { margin: 4px 0 0; color: var(--dai-soft); font-size: 12px; line-height: 1.7; }

.hero-actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: auto; padding-top: 4px; }
.cta { flex: 1 1 190px; }
.fav-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  min-height: 40px;
  padding: 0 18px;
  border: 1px solid var(--line);
  background: var(--paper);
  color: var(--dai);
  font-size: 14px;
  cursor: pointer;
  transition: transform var(--dur) var(--ease-out), opacity var(--dur) ease;
}
.fav-btn:hover:not(:disabled) { transform: translateY(-1px); }
.fav-btn.on { border-color: var(--gold); background: #fdf6e8; color: #97702f; }
.fav-mark { font-size: 14px; }
.inline-error { margin: 10px 0 0; color: var(--cinnabar); font-size: 13px; }
.inline-error button { margin-left: 6px; border: 0; background: none; color: inherit; font-size: 13px; text-decoration: underline; cursor: pointer; }

/* 正文区块 */
.block { margin-bottom: 44px; }
.block .cy-section-head { margin-bottom: 18px; }
.empty-line { margin: 0; padding: 16px 0; color: var(--dai-soft); font-size: 14px; }

.prose { margin: 0; color: var(--ink-2); font-size: 15px; line-height: 2.05; white-space: pre-wrap; overflow-wrap: anywhere; }

/* 富文本排版：只调整版式，不改消毒逻辑 */
.rich-text { color: var(--ink-2); font-size: 15px; line-height: 1.95; overflow-wrap: anywhere; overflow-x: auto; }
.rich-text :deep(p) { margin: 0 0 1.1em; }
.rich-text :deep(h2),
.rich-text :deep(h3),
.rich-text :deep(h4) { margin: 1.8em 0 .7em; font-family: var(--serif); font-weight: 600; line-height: 1.5; color: var(--ink); }
.rich-text :deep(h2) { padding-left: 12px; border-left: 3px solid var(--cinnabar); font-size: 21px; }
.rich-text :deep(h3) { font-size: 18px; }
.rich-text :deep(h4) { font-size: 16px; }
.rich-text :deep(ul),
.rich-text :deep(ol) { margin: 0 0 1.1em; padding-left: 1.4em; }
.rich-text :deep(li) { margin: .35em 0; }
.rich-text :deep(a) { color: var(--cinnabar); text-decoration: underline; text-underline-offset: 3px; }
.rich-text :deep(img) { display: block; max-width: 100%; height: auto; margin: 24px auto; border: 1px solid var(--line-soft); border-radius: var(--radius-sm); }
.rich-text :deep(figure) { margin: 24px 0; }
.rich-text :deep(figcaption) { margin-top: 8px; color: var(--dai-soft); font-size: 12px; text-align: center; }
.rich-text :deep(blockquote) { margin: 1.4em 0; padding: 12px 18px; border-left: 3px solid var(--cinnabar-soft); background: var(--paper-2); color: var(--ink-2); }
.rich-text :deep(table) { width: 100%; margin: 1.4em 0; border-collapse: collapse; font-size: 14px; }
.rich-text :deep(th),
.rich-text :deep(td) { padding: 10px 14px; border: 1px solid var(--line); text-align: left; vertical-align: top; }
.rich-text :deep(th) { background: var(--paper-2); font-weight: 600; color: var(--ink); }
.rich-text :deep(tbody tr:nth-child(even) td) { background: rgba(249, 245, 236, .6); }
.rich-text :deep(pre) { margin: 1.4em 0; padding: 14px 16px; border: 1px solid var(--line-soft); background: var(--paper-2); overflow-x: auto; white-space: pre-wrap; }
.rich-text :deep(code) { padding: 1px 5px; background: rgba(63, 85, 96, .07); font-size: .92em; }

/* 图集 */
.gallery-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.gallery-grid img,
.media-fallback { display: block; width: 100%; aspect-ratio: 4 / 3; border: 1px solid var(--line); background: var(--paper-2); }
.gallery-grid img { object-fit: cover; transition: transform var(--dur) var(--ease-out); }
.gallery-grid img:hover { transform: translateY(-3px); }
.gallery-item { display: block; width: 100%; padding: 0; border: 0; background: none; cursor: zoom-in; }
.gallery-item:focus-visible { outline: 2px solid var(--cinnabar); outline-offset: 3px; }
.gallery-item img { width: 100%; }
.media-fallback { display: grid; place-items: center; color: var(--dai-soft); font-size: 13px; }

/* 影像记录 */
.video-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18px; }
.video-grid figure { margin: 0; padding-bottom: 12px; overflow: hidden; border: 1px solid var(--line); background: var(--paper); }
.video-grid video { display: block; width: 100%; aspect-ratio: 16 / 9; background: #1d1a16; object-fit: contain; }
.video-grid figcaption { display: flex; justify-content: space-between; gap: 12px; padding: 10px 14px 0; font-size: 13px; }
.video-grid figcaption span { color: var(--dai-soft); }

/* 工序时间轴：序号印章 + 竖线 + 悬停高亮 */
.timeline { position: relative; margin: 0; padding: 0; list-style: none; }
.timeline::before { content: ''; position: absolute; top: 16px; bottom: 16px; left: 27px; width: 1px; background: linear-gradient(var(--line), transparent); }
.timeline-item { position: relative; display: grid; grid-template-columns: 56px minmax(0, 1fr); gap: 20px; padding-bottom: 18px; }
.timeline-rail { position: relative; z-index: 1; }
.step-seal {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  margin: 4px auto 0;
  border: 1px solid var(--cinnabar-soft);
  border-radius: var(--radius-xs);
  background: var(--paper);
  box-shadow: 0 0 0 4px var(--paper);
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 15px;
  letter-spacing: .06em;
  transform: rotate(-2deg);
  transition: transform var(--dur) var(--ease-out);
}
.timeline-item:hover .step-seal { transform: rotate(0deg) scale(1.05); }
.step-card { min-width: 0; padding: 18px 20px; border: 1px solid var(--line); background: var(--paper); transition: transform var(--dur) var(--ease-out); }
.timeline-item:hover .step-card { border-color: var(--cinnabar-soft); transform: translateX(4px); }
.step-kicker { color: var(--cinnabar); font-size: 11px; letter-spacing: .16em; }
.step-head h3 { margin: 4px 0 0; font-family: var(--serif); font-size: 18px; font-weight: 600; line-height: 1.5; }
.step-desc { margin: 8px 0 0; color: var(--dai-soft); font-size: 14px; line-height: 1.95; white-space: pre-wrap; overflow-wrap: anywhere; }
.time-chip { display: inline-block; margin-top: 10px; padding: 2px 8px; border: 1px solid var(--line-soft); background: var(--paper-2); color: var(--cinnabar); font-size: 12px; letter-spacing: .04em; }
.step-video { display: block; width: min(100%, 640px); margin-top: 14px; aspect-ratio: 16 / 9; background: #1d1a16; object-fit: contain; }

/* 相关推荐 */
.related-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.related-card { display: flex; flex-direction: column; min-width: 0; overflow: hidden; color: inherit; }
.related-media { position: relative; aspect-ratio: 4 / 3; overflow: hidden; background: var(--bg-deep); }
.related-media img { position: absolute; inset: 0; display: block; width: 100%; height: 100%; object-fit: cover; transition: transform 240ms var(--ease-out); }
.related-card:hover .related-media img { transform: scale(1.035); }
.related-fallback {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: repeating-linear-gradient(45deg, #f1ebdf 0 8px, #eae2d2 8px 16px);
  color: var(--dai);
  font-family: var(--serif);
  font-size: 16px;
  letter-spacing: .2em;
}
.related-body { padding: 12px 14px 14px; }
.related-kicker { color: var(--cinnabar); font-size: 11px; letter-spacing: .12em; }
.related-body h3 { margin: 5px 0 4px; font-family: var(--serif); font-size: 16px; font-weight: 600; line-height: 1.5; overflow-wrap: anywhere; }
.related-body p { margin: 0; color: var(--dai-soft); font-size: 12px; }
.related-skeleton { height: 220px; }

/* 加载与错误态 */
.hero-skeleton { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(320px, 1fr); gap: 32px; }
.sk-cover { aspect-ratio: 4 / 3; border: 1px solid var(--line); }
.sk-info { display: flex; flex-direction: column; gap: 14px; padding: 28px; }
.sk-line { height: 14px; }
.sk-line.lg { width: 70%; height: 30px; }
.sk-line.short { width: 45%; }
.sk-block { height: 120px; margin-top: 8px; }
.state-panel { display: flex; flex-direction: column; align-items: flex-start; gap: 10px; padding: 40px; }
.state-kicker { margin: 0; color: var(--cinnabar); font-size: 12px; letter-spacing: .2em; }
.state-panel h2 { margin: 0; font-family: var(--serif); font-size: 22px; }
.state-note { margin: 0; color: var(--dai-soft); font-size: 14px; }
.state-actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 8px; }

@media (max-width: 900px) {
  .hero,
  .hero-skeleton { grid-template-columns: minmax(0, 1fr); gap: 20px; }
  .figure-media { aspect-ratio: 16 / 10; }
  .hero-info { padding: 22px; }
  .related-grid,
  .gallery-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 640px) {
  .figure-media { min-height: 0; aspect-ratio: 16 / 10; }
  .hero-info h1 { font-size: 25px; }
  .timeline::before { left: 21px; }
  .timeline-item { grid-template-columns: 44px minmax(0, 1fr); gap: 12px; }
  .step-seal { width: 36px; height: 36px; font-size: 13px; }
  .step-card { padding: 14px; }
  .gallery-grid,
  .video-grid,
  .related-grid { grid-template-columns: minmax(0, 1fr); }
  .hero-actions { flex-direction: column; }
  .cta,
  .fav-btn { width: 100%; }
}
</style>
