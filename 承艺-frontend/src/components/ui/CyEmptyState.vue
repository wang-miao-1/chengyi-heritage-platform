<script setup lang="ts">
withDefaults(
  defineProps<{
    seal?: string
    title?: string
    description?: string
    variant?: 'default' | 'error' | 'compact'
  }>(),
  {
    seal: '承',
    title: '暂无内容',
    description: '',
    variant: 'default',
  },
)
</script>

<template>
  <div class="cy-empty" :class="`cy-empty--${variant}`" role="status">
    <span class="empty-seal" aria-hidden="true">{{ variant === 'error' ? '!' : seal }}</span>
    <h3 class="empty-title">{{ title }}</h3>
    <p v-if="description" class="empty-desc">{{ description }}</p>
    <div v-if="$slots.default" class="empty-actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.cy-empty {
  display: flex;
  min-height: 220px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 40px 24px;
  border: 1px dashed var(--border-strong);
  border-radius: var(--radius-xs);
  background: rgba(252, 250, 245, 0.72);
  text-align: center;
}

.cy-empty--compact {
  min-height: 140px;
  padding: 28px 20px;
}

.cy-empty--error {
  border-style: solid;
  border-color: rgba(166, 75, 60, 0.25);
  background: var(--cinnabar-tint);
}

.empty-seal {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border: 1px solid var(--border-strong);
  background: var(--paper);
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 18px;
  line-height: 1;
  transform: rotate(-3deg);
}

.cy-empty--error .empty-seal {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
  color: var(--cream);
  font-family: var(--sans);
  font-weight: 600;
}

.empty-title {
  margin: 4px 0 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.empty-desc {
  max-width: 460px;
  margin: 0;
  color: var(--ink-3);
  font-size: var(--fs-sm);
  line-height: 1.75;
}

.empty-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;
}
</style>
