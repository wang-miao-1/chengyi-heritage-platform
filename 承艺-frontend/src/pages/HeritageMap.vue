<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import { fetchRegionStats, fetchRegionArchives, type RegionStat, type RegionArchive } from '@/api/heritageMap'
import { fileThumb } from '@/utils/image'

const regions = ref<RegionStat[]>([])
const archives = ref<RegionArchive[]>([])
const activeRegion = ref<string | null>(null)
const loading = ref(true)
const detailLoading = ref(false)
const error = ref('')

async function loadRegions() {
  loading.value = true
  error.value = ''
  try {
    regions.value = await fetchRegionStats()
    if (regions.value.length) {
      await selectRegion(regions.value[0].region)
    }
  } catch {
    error.value = '非遗地图加载失败'
  } finally {
    loading.value = false
  }
}

async function selectRegion(region: string) {
  activeRegion.value = region
  detailLoading.value = true
  try {
    archives.value = await fetchRegionArchives(region)
  } catch {
    archives.value = []
  } finally {
    detailLoading.value = false
  }
}

onMounted(loadRegions)
</script>

<template>
  <PageHero title="非遗地图" subtitle="按地区探索散落各地的非遗技艺" />
  <section class="cy-container map-page">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="!regions.length" class="empty">暂无地区数据</div>

    <div v-else class="map-layout">
      <aside class="region-list">
        <h3>地区分布</h3>
        <ul>
          <li
            v-for="r in regions"
            :key="r.region"
            :class="{ active: r.region === activeRegion }"
            @click="selectRegion(r.region)"
          >
            <span class="region-name">{{ r.region }}</span>
            <span class="region-count">{{ r.archiveCount }}</span>
          </li>
        </ul>
      </aside>

      <div class="archive-panel">
        <h3>{{ activeRegion }} · 非遗档案</h3>
        <div v-if="detailLoading" class="empty">加载中…</div>
        <div v-else-if="!archives.length" class="empty">该地区暂无档案</div>
        <div v-else class="archive-grid">
          <RouterLink
            v-for="a in archives"
            :key="a.id"
            :to="`/archives/${a.id}`"
            class="archive-card"
          >
            <div class="archive-thumb">
              <img v-if="a.coverUrl" :src="fileThumb(a.coverUrl, 400)" :alt="a.name" loading="lazy" />
              <span v-else class="thumb-placeholder">{{ a.name?.charAt(0) }}</span>
            </div>
            <div class="archive-body">
              <h4>{{ a.name }}</h4>
              <div class="archive-tags">
                <span v-if="a.craftType">{{ a.craftType }}</span>
                <span v-if="a.heritageLevel" class="level">{{ a.heritageLevel }}</span>
              </div>
              <p v-if="a.intro">{{ a.intro.length > 50 ? a.intro.slice(0, 50) + '…' : a.intro }}</p>
            </div>
          </RouterLink>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.map-page { padding: 32px 0 64px; }
.map-layout { display: grid; grid-template-columns: 260px 1fr; gap: 24px; }
.region-list { border: 1px solid var(--line); border-radius: 14px; background: var(--paper); overflow: hidden; }
.region-list h3 { margin: 0; padding: 14px 18px; border-bottom: 1px solid var(--line-soft); font-size: 15px; }
.region-list ul { list-style: none; margin: 0; padding: 0; max-height: 560px; overflow-y: auto; }
.region-list li {
  display: flex; justify-content: space-between; align-items: center;
  padding: 12px 18px;
  border-bottom: 1px solid var(--line-soft);
  cursor: pointer;
  font-size: 14px;
}
.region-list li:hover { background: var(--paper-2); }
.region-list li.active { background: rgba(196, 78, 58, 0.08); color: var(--cinnabar); font-weight: 600; }
.region-count { font-size: 12px; padding: 1px 10px; border-radius: 10px; background: var(--paper-2); color: var(--dai); }
.archive-panel h3 { margin: 0 0 16px; font-size: 16px; }
.archive-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 16px; }
.archive-card {
  border: 1px solid var(--line);
  border-radius: 12px;
  overflow: hidden;
  background: var(--paper);
  color: inherit;
  text-decoration: none;
  transition: transform var(--dur) ease, border-color var(--dur) ease;
}
.archive-card:hover { transform: translateY(-3px); border-color: var(--cinnabar); }
.archive-thumb { aspect-ratio: 4 / 3; background: var(--paper-2); display: grid; place-items: center; overflow: hidden; }
.archive-thumb img { width: 100%; height: 100%; object-fit: cover; }
.thumb-placeholder { font-size: 32px; color: var(--dai-soft); }
.archive-body { padding: 14px; }
.archive-body h4 { margin: 0 0 8px; font-size: 15px; }
.archive-tags { display: flex; gap: 8px; margin-bottom: 8px; flex-wrap: wrap; }
.archive-tags span { font-size: 11px; padding: 2px 8px; border-radius: 8px; background: var(--paper-2); color: var(--dai); }
.archive-tags .level { color: var(--cinnabar); background: rgba(196, 78, 58, 0.08); }
.archive-body p { margin: 0; font-size: 12px; color: var(--dai-soft); line-height: 1.5; }
.empty { padding: 48px; text-align: center; color: var(--dai-soft); }
@media (max-width: 768px) {
  .map-layout { grid-template-columns: 1fr; }
}
</style>
