<script setup lang="ts">
withDefaults(
  defineProps<{
    variant?: 'cards' | 'list' | 'detail' | 'rows'
    count?: number
  }>(),
  {
    variant: 'cards',
    count: 6,
  },
)
</script>

<template>
  <div class="sk-wrap" :class="`sk--${variant}`" aria-busy="true" aria-label="内容加载中">
    <template v-if="variant === 'cards'">
      <div v-for="n in count" :key="n" class="sk-card">
        <div class="cy-skeleton sk-media" />
        <div class="sk-body">
          <div class="cy-skeleton sk-line sk-w-40" />
          <div class="cy-skeleton sk-line sk-lg sk-w-80" />
          <div class="cy-skeleton sk-line sk-w-60" />
        </div>
      </div>
    </template>

    <template v-else-if="variant === 'list'">
      <div v-for="n in count" :key="n" class="sk-list-item">
        <div class="cy-skeleton sk-avatar" />
        <div class="sk-col">
          <div class="cy-skeleton sk-line sk-lg sk-w-60" />
          <div class="cy-skeleton sk-line sk-w-90" />
        </div>
      </div>
    </template>

    <template v-else-if="variant === 'rows'">
      <div v-for="n in count" :key="n" class="sk-row">
        <div class="cy-skeleton sk-line sk-w-70" />
        <div class="cy-skeleton sk-line sk-w-20" />
      </div>
    </template>

    <template v-else>
      <div class="cy-skeleton sk-hero" />
      <div class="sk-detail-lines">
        <div class="cy-skeleton sk-line sk-lg sk-w-50" />
        <div class="cy-skeleton sk-line sk-w-90" />
        <div class="cy-skeleton sk-line sk-w-80" />
        <div class="cy-skeleton sk-line sk-w-60" />
      </div>
    </template>
  </div>
</template>

<style scoped>
.sk--cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 20px;
}

.sk-card {
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
  overflow: hidden;
}

.sk-media {
  aspect-ratio: 4 / 3;
}

.sk-body {
  display: grid;
  gap: 10px;
  padding: 16px;
}

.sk--list {
  display: grid;
  gap: 12px;
}

.sk-list-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
}

.sk-avatar {
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 2px;
}

.sk-col {
  display: grid;
  flex: 1;
  gap: 10px;
}

.sk--rows {
  display: grid;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
}

.sk-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
  border-top: 1px solid var(--line-soft);
}

.sk-row:first-child {
  border-top: 0;
}

.sk--detail {
  display: grid;
  gap: 20px;
}

.sk-hero {
  height: 220px;
  border-radius: var(--radius-xs);
}

.sk-detail-lines {
  display: grid;
  gap: 12px;
  padding: 24px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--paper);
}

.sk-line {
  height: 12px;
  border-radius: 2px;
}

.sk-lg {
  height: 16px;
}

.sk-w-20 { width: 20%; }
.sk-w-40 { width: 40%; }
.sk-w-50 { width: 50%; }
.sk-w-60 { width: 60%; }
.sk-w-70 { width: 70%; }
.sk-w-80 { width: 80%; }
.sk-w-90 { width: 90%; }
</style>
