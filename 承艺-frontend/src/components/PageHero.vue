<script setup lang="ts">
/** 深墨页头：统一各内容页的编辑式开场，标题使用衬线大字。 */
defineProps<{
  eyebrow?: string
  title: string
  description?: string
}>()
</script>

<template>
  <section class="page-hero cy-grain">
    <div class="cy-container inner">
      <p v-if="eyebrow" class="eyebrow">{{ eyebrow }}</p>
      <h1>{{ title }}</h1>
      <p v-if="description" class="desc">{{ description }}</p>
      <div class="rule" aria-hidden="true" />
      <slot />
    </div>
  </section>
</template>

<style scoped>
.page-hero {
  position: relative;
  overflow: hidden;
  background: var(--ink-deep);
  color: var(--cream);
}

.page-hero::before {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(90% 70% at 82% 0%, rgba(176, 141, 87, 0.18), transparent 62%),
    radial-gradient(60% 60% at 0% 100%, rgba(166, 75, 60, 0.1), transparent 70%);
  content: '';
  pointer-events: none;
}

.inner {
  position: relative;
  z-index: 2;
  padding-block: clamp(48px, 7vw, 86px) clamp(40px, 5vw, 64px);
}

.eyebrow {
  margin: 0 0 20px;
  color: var(--gold);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.3em;
}

h1 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(34px, 5vw, 58px);
  font-weight: 600;
  line-height: 1.1;
  letter-spacing: 0.01em;
}

.desc {
  max-width: 560px;
  margin: 20px 0 0;
  color: var(--cream-dim);
  font-size: 15px;
  line-height: 1.9;
}

.rule {
  height: 1px;
  margin-top: clamp(28px, 4vw, 44px);
  background: rgba(248, 243, 231, 0.16);
}

@media (max-width: 640px) {
  .inner {
    padding-block: 44px 36px;
  }

  .eyebrow {
    margin-bottom: 14px;
  }
}
</style>
