<script setup lang="ts">
import type { MasterApplication } from '@/api/master-application'
import { formatDate } from './shared'

defineProps<{ applications: MasterApplication[] }>()

const emit = defineEmits<{
  (e: 'open-audit', kind: 'master', id: number, title: string, approved: boolean): void
}>()
</script>

<template>
  <div v-if="!applications.length" class="cy-card state">当前没有待审核的传承人申请。</div>
  <div v-else class="record-list">
    <article v-for="item in applications" :key="item.id" class="cy-card record">
      <div class="record-main"><h3>{{ item.realName }} <span>{{ item.craftType }}</span></h3><p>申请 ID {{ item.id }} · {{ formatDate(item.createdAt) }}</p><p v-if="item.workUrls" class="clamp">代表作品：{{ item.workUrls }}</p></div>
      <div class="actions"><button class="cy-btn-solid" @click="emit('open-audit', 'master', item.id, item.realName, true)">通过</button><button class="cy-btn danger" @click="emit('open-audit', 'master', item.id, item.realName, false)">驳回</button></div>
    </article>
  </div>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.record-list { display: flex; flex-direction: column; gap: 10px; }
.record { display: flex; align-items: center; gap: 14px; padding: 13px 15px; }
.record-main { flex: 1; min-width: 160px; }
.record-main h3 { margin: 0 0 5px; font-size: 15px; }
.record-main h3 span { margin-left: 8px; color: var(--dai-soft); font-size: 12px; font-weight: 400; }
.record-main p { margin: 2px 0; color: var(--dai-soft); font-size: 12px; line-height: 1.6; overflow-wrap: anywhere; }
.actions { display: flex; gap: 7px; align-items: center; flex-wrap: wrap; }
.actions .cy-btn, .actions .cy-btn-solid { min-height: 32px; padding: 5px 11px; font-size: 12px; cursor: pointer; }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.clamp { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
@media (max-width: 1100px) {
  .record { align-items: flex-start; flex-wrap: wrap; }
  .record-main { min-width: 240px; }
}
</style>
