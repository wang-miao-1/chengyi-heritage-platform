<script setup lang="ts">
import { ref, watch } from 'vue'
import { fetchPublicMasterReviews, type MasterWorkReview } from '@/api/master-review'

const props = defineProps<{ workId: number }>()
const reviews = ref<MasterWorkReview[]>([])
const loading = ref(true)
const error = ref('')
function dimensions(item: MasterWorkReview) {
  return [
    { label: '工艺规范', value: item.craftsmanshipScore },
    { label: '文化表达', value: item.culturalExpressionScore },
    { label: '创意表现', value: item.creativityScore },
    { label: '完成度', value: item.completenessScore },
  ]
}
async function load() {
  loading.value = true
  error.value = ''
  try { reviews.value = await fetchPublicMasterReviews(props.workId) } catch { error.value = '传承人复核暂时无法读取。' } finally { loading.value = false }
}
watch(() => props.workId, () => { void load() }, { immediate: true })
</script>

<template>
  <section class="cy-card master-review-panel" aria-labelledby="master-review-title">
    <div class="panel-head"><div><p class="eyebrow">人工校准</p><h2 id="master-review-title">传承人复核</h2></div><span>{{ reviews.length }} 份</span></div>
    <p class="explain">从工艺规范、文化表达、创意表现与完成度进行独立人工评价，与 AI 点评相互参考。</p>
    <p v-if="loading" class="state">正在读取复核…</p>
    <p v-else-if="error" class="state error">{{ error }} <button @click="load">重试</button></p>
    <p v-else-if="!reviews.length" class="state">暂无传承人复核记录。</p>
    <div v-else class="review-list">
      <article v-for="item in reviews" :key="item.id" class="review-item">
        <header><div><strong>{{ item.masterNickname }}</strong><time>{{ new Date(item.updatedAt).toLocaleDateString('zh-CN') }}</time></div><span class="total"><b>{{ item.totalScore }}</b> / 100</span></header>
        <div class="scores"><div v-for="dim in dimensions(item)" :key="dim.label"><span>{{ dim.label }}</span><div class="track"><i :style="{ width: `${dim.value}%` }" /></div><b>{{ dim.value }}</b></div></div>
        <p class="comment">{{ item.comment }}</p>
      </article>
    </div>
  </section>
</template>

<style scoped>
.master-review-panel { padding: 22px 24px; }.panel-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }.eyebrow { margin: 0 0 4px; color: var(--cinnabar); font-size: 11px; letter-spacing: .12em; }h2 { margin: 0; font-family: var(--serif); font-size: 19px; }.panel-head>span { color: var(--dai-soft); font-size: 12px; }.explain { color: var(--dai-soft); font-size: 12px; line-height: 1.7; }.state { padding: 16px 0 4px; color: var(--dai-soft); font-size: 13px; }.error { color: var(--cinnabar); }.state button { border: 0; background: none; color: inherit; text-decoration: underline; cursor: pointer; }.review-list { display: grid; gap: 14px; margin-top: 16px; }.review-item { padding-top: 16px; border-top: 1px solid var(--line-soft); }.review-item header { display: flex; justify-content: space-between; gap: 12px; }.review-item header>div { display: flex; flex-direction: column; gap: 4px; }.review-item time { color: var(--dai-soft); font-size: 11px; }.total { color: var(--dai-soft); font-size: 11px; }.total b { color: var(--cinnabar); font-family: var(--serif); font-size: 26px; }.scores { display: grid; grid-template-columns: 1fr 1fr; gap: 9px 18px; margin: 14px 0; }.scores>div { display: grid; grid-template-columns: 58px 1fr 24px; align-items: center; gap: 7px; font-size: 11px; }.track { height: 4px; background: var(--line-soft); }.track i { display: block; height: 100%; background: var(--dai); }.scores b { text-align: right; }.comment { margin: 0; color: var(--ink-2); font-size: 13px; line-height: 1.8; white-space: pre-wrap; }@media(max-width:560px){.master-review-panel{padding:18px}.scores{grid-template-columns:1fr}}
</style>
