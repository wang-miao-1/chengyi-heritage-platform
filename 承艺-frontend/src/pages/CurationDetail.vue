<script setup lang="ts">
import axios from 'axios'
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { fetchPublicCuration, type PublicCurationDetail } from '@/api/curation'
import PageHero from '@/components/PageHero.vue'
import { fileThumb } from '@/utils/image'

const route = useRoute()
const curation = ref<PublicCurationDetail | null>(null)
const loading = ref(true)
const error = ref('')
const notFound = ref(false)
const coverBroken = ref(false)
const brokenWorks = ref<Set<number>>(new Set())
const curationId = computed(() => Number(route.params.id))

function resolveError(cause: unknown) {
  if (!axios.isAxiosError(cause)) return '专题加载失败，请稍后重试'
  if (!cause.response) return '无法连接服务器，请确认后端已启动'
  return cause.response.data?.message ?? '专题加载失败，请稍后重试'
}

async function load() {
  loading.value = true
  error.value = ''
  notFound.value = false
  curation.value = null
  coverBroken.value = false
  brokenWorks.value = new Set()
  if (!Number.isInteger(curationId.value) || curationId.value <= 0) {
    error.value = '该策展不存在、已转为草稿或尚未公开'
    notFound.value = true
    loading.value = false
    return
  }
  try {
    curation.value = await fetchPublicCuration(curationId.value)
  } catch (cause) {
    notFound.value = axios.isAxiosError(cause) && cause.response?.status === 404
    error.value = notFound.value ? '该策展不存在、已转为草稿或尚未公开' : resolveError(cause)
  } finally {
    loading.value = false
  }
}

function markWorkBroken(id: number) {
  brokenWorks.value = new Set(brokenWorks.value).add(id)
}

function formatDate(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : date.toLocaleDateString('zh-CN')
}

watch(curationId, () => { void load() }, { immediate: true })
</script>

<template>
  <div class="detail-page">
    <PageHero
      eyebrow="公开专题 / PUBLIC CURATION"
      :title="curation?.title || (loading ? '正在打开专题' : '专题策展')"
      description="作品依策展人编排的顺序展出；每一件作品的注解，都是理解主题的一条线索。"
    >
      <div v-if="curation" class="hero-meta">
        <span>策展人 · {{ curation.ownerNickname || '承艺用户' }}</span>
        <span>{{ curation.itemCount }} 件公开作品</span>
        <time v-if="formatDate(curation.publishedAt)" :datetime="curation.publishedAt">
          {{ formatDate(curation.publishedAt) }} 发布
        </time>
      </div>
    </PageHero>

    <main class="cy-container detail-body">
      <nav class="breadcrumb" aria-label="专题导航">
        <RouterLink to="/curations">← 返回公开专题</RouterLink>
      </nav>

      <div v-if="loading" class="loading-state" aria-busy="true">
        <div class="loading-cover" />
        <div class="loading-line" />
        <p>正在读取专题与作品…</p>
      </div>

      <section v-else-if="error" class="state" role="alert">
        <p class="state-mark">{{ notFound ? '未公开' : '!' }}</p>
        <h1>{{ notFound ? '无法查看这个专题' : '专题加载失败' }}</h1>
        <p>{{ error }}</p>
        <div class="state-actions">
          <button v-if="!notFound" type="button" class="cy-btn" @click="load">重新加载</button>
          <RouterLink to="/curations" class="cy-btn">浏览其他公开专题</RouterLink>
        </div>
      </section>

      <template v-else-if="curation">
        <section class="introduction" aria-labelledby="introduction-title">
          <div v-if="curation.coverUrl" class="detail-cover">
            <img
              v-if="!coverBroken"
              :src="fileThumb(curation.coverUrl, 1440)"
              :alt="`${curation.title}封面`"
              decoding="async"
              @error="coverBroken = true"
            />
            <div v-else class="cover-fallback">封面图片暂不可见</div>
          </div>
          <div class="intro-copy">
            <p class="eyebrow">策展语 / FOREWORD</p>
            <h2 id="introduction-title">关于这个专题</h2>
            <p v-if="curation.description" class="description">{{ curation.description }}</p>
            <p v-else class="description muted">策展人尚未填写专题介绍，可沿下方顺序直接观看作品。</p>
          </div>
        </section>

        <section class="works-section" aria-labelledby="works-title">
          <header class="works-heading">
            <div>
              <p class="eyebrow">展陈顺序 / SEQUENCE</p>
              <h2 id="works-title">专题作品</h2>
            </div>
            <span>{{ curation.itemCount }} 件</span>
          </header>

          <div v-if="curation.items.length === 0" class="empty-works">
            <h3>暂时没有可公开观看的作品</h3>
            <p>原收录作品可能正在重新审核或已下架，请稍后再来。</p>
          </div>

          <ol v-else class="work-list">
            <li v-for="(item, index) in curation.items" :key="item.id" class="work-entry">
              <span class="sequence" aria-hidden="true">{{ String(index + 1).padStart(2, '0') }}</span>
              <article class="work-card">
                <RouterLink :to="`/gallery/${item.id}`" class="work-link">
                  <div class="work-image">
                    <img
                      v-if="item.imageUrl && !brokenWorks.has(item.id)"
                      :src="fileThumb(item.imageUrl, 720)"
                      :alt="item.title"
                      loading="lazy"
                      decoding="async"
                      @error="markWorkBroken(item.id)"
                    />
                    <div v-else class="image-fallback">作品图片暂不可见</div>
                  </div>
                  <div class="work-copy">
                    <p class="author">作品作者 · {{ item.ownerNickname || '承艺作者' }}</p>
                    <h3>{{ item.title }}</h3>
                    <span class="view-work">查看作品详情 →</span>
                  </div>
                </RouterLink>
                <blockquote v-if="item.note" class="curator-note">
                  <span>策展人注</span>
                  <p>{{ item.note }}</p>
                </blockquote>
              </article>
            </li>
          </ol>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.hero-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 26px;
  margin-top: 24px;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.detail-body {
  padding-block: 28px clamp(64px, 8vw, 104px);
}

.breadcrumb {
  margin-bottom: 32px;
}

.breadcrumb a {
  color: var(--ink-3);
  font-size: 12px;
  text-decoration: none;
}

.breadcrumb a:hover { color: var(--cinnabar); }

.introduction {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(280px, 0.85fr);
  align-items: center;
  gap: clamp(30px, 5vw, 72px);
  padding-bottom: clamp(48px, 6vw, 76px);
  border-bottom: 1px solid var(--hair);
}

.introduction:not(:has(.detail-cover)) {
  grid-template-columns: 1fr;
}

.detail-cover {
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: var(--bg-deep);
}

.detail-cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-fallback, .image-fallback {
  display: grid;
  width: 100%;
  height: 100%;
  place-items: center;
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #e8dfcf 8px, #e8dfcf 16px);
  color: var(--ink-3);
  font-size: 13px;
}

.eyebrow {
  margin: 0 0 12px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.2em;
}

.intro-copy h2, .works-heading h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(27px, 3.2vw, 38px);
  font-weight: 600;
}

.description {
  margin: 22px 0 0;
  color: var(--ink-2);
  font-size: 15px;
  line-height: 2;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.description.muted { color: var(--ink-3); }

.works-section { padding-top: clamp(44px, 6vw, 72px); }

.works-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 30px;
}

.works-heading > span {
  margin-bottom: 5px;
  color: var(--ink-3);
  font-size: 12px;
}

.work-list {
  display: grid;
  gap: clamp(36px, 5vw, 64px);
  margin: 0;
  padding: 0;
  list-style: none;
}

.work-entry {
  display: grid;
  grid-template-columns: 52px minmax(0, 1fr);
  gap: clamp(16px, 2.4vw, 30px);
}

.sequence {
  padding-top: 4px;
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 24px;
}

.work-card {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(260px, 0.7fr);
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.work-link {
  display: grid;
  grid-template-columns: minmax(220px, 1fr) minmax(180px, 0.75fr);
  grid-column: 1 / -1;
  color: inherit;
  text-decoration: none;
}

.work-image {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--bg-deep);
}

.work-image img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 350ms var(--ease-out);
}

.work-link:hover .work-image img { transform: scale(1.025); }

.work-copy {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: clamp(24px, 4vw, 48px);
}

.author {
  margin: 0 0 10px;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.work-copy h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(24px, 3vw, 34px);
  font-weight: 600;
  line-height: 1.35;
}

.view-work {
  margin-top: 26px;
  color: var(--ink-3);
  font-size: 12px;
}

.work-link:hover .view-work { color: var(--cinnabar); }

.curator-note {
  display: grid;
  grid-template-columns: 90px minmax(0, 1fr);
  grid-column: 1 / -1;
  gap: 20px;
  margin: 0;
  padding: 22px clamp(20px, 3vw, 34px);
  border-top: 1px solid var(--hair);
  background: rgba(176, 141, 87, 0.055);
}

.curator-note span {
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.12em;
}

.curator-note p {
  margin: 0;
  color: var(--ink-2);
  font-family: var(--serif);
  font-size: 16px;
  line-height: 1.9;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.empty-works, .state {
  padding: 56px 24px;
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
  text-align: center;
}

.empty-works h3, .state h1 {
  margin: 0;
  font-family: var(--serif);
  font-size: 24px;
  font-weight: 600;
}

.empty-works p, .state > p:not(.state-mark) {
  margin: 12px 0 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.8;
}

.state-mark {
  width: fit-content;
  margin: 0 auto 18px;
  padding: 6px 12px;
  border: 1px solid var(--gold);
  color: var(--gold-deep);
  font-size: 12px;
}

.state-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
  margin-top: 24px;
}

.state-actions button { cursor: pointer; }

.loading-state { padding-block: 20px; text-align: center; }
.loading-cover { aspect-ratio: 16 / 6; background: #e9e0d1; }
.loading-line { width: 45%; height: 20px; margin: 28px auto; background: #eee6d8; }
.loading-state p { color: var(--ink-3); font-size: 13px; }

@media (max-width: 900px) {
  .introduction { grid-template-columns: 1fr; }
  .work-link { grid-template-columns: minmax(0, 1.1fr) minmax(200px, 0.9fr); }
}

@media (max-width: 640px) {
  .work-entry { grid-template-columns: 34px minmax(0, 1fr); gap: 10px; }
  .sequence { font-size: 19px; }
  .work-link { grid-template-columns: 1fr; }
  .work-copy { padding: 22px; }
  .view-work { margin-top: 16px; }
  .curator-note { grid-template-columns: 1fr; gap: 8px; }
  .introduction { gap: 28px; }
  .hero-meta { gap: 8px 16px; }
}
</style>
