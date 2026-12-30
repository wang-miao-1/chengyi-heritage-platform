<script setup lang="ts">
import { computed } from 'vue'

/** 深墨页头：统一各内容页的编辑式开场，标题使用衬线大字。兼容 description / subtitle 两种写法。 */
const props = defineProps<{
  eyebrow?: string
  title: string
  description?: string
  subtitle?: string
}>()

const bodyText = computed(() => props.description || props.subtitle || '')
</script>

<template>
  <section class="page-hero cy-grain">
    <div class="hero-pattern" aria-hidden="true" />
    <div class="cy-container inner">
      <p v-if="eyebrow" class="eyebrow">
        <span class="eyebrow-line" aria-hidden="true" />
        {{ eyebrow }}
      </p>
      <h1>{{ title }}</h1>
      <p v-if="bodyText" class="desc">{{ bodyText }}</p>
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
    radial-gradient(90% 75% at 82% 0%, rgba(183, 137, 69, 0.2), transparent 62%),
    radial-gradient(60% 65% at 0% 100%, rgba(166, 75, 60, 0.12), transparent 70%);
  content: '';
  pointer-events: none;
}

.hero-pattern {
  position: absolute;
  inset: 0;
  opacity: 0.055;
  background-image:
    linear-gradient(rgba(248, 243, 231, 0.6) 1px, transparent 1px),
    linear-gradient(90deg, rgba(248, 243, 231, 0.6) 1px, transparent 1px);
  background-size: 64px 64px;
  mask-image: radial-gradient(70% 100% at 88% 20%, #000 0%, transparent 75%);
  pointer-events: none;
}

.inner {
  position: relative;
  z-index: 2;
  padding-block: clamp(46px, 6.5vw, 80px) clamp(36px, 4.5vw, 56px);
}

.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  margin: 0 0 18px;
  color: var(--gold);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.3em;
  text-transform: uppercase;
}

.eyebrow-line {
  display: inline-block;
  width: 24px;
  height: 1px;
  background: var(--gold);
  opacity: 0.7;
}

h1 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(32px, 4.8vw, 54px);
  font-weight: 600;
  line-height: 1.12;
  letter-spacing: 0.02em;
}

.desc {
  max-width: 600px;
  margin: 18px 0 0;
  color: var(--cream-dim);
  font-size: 15px;
  line-height: 1.85;
}

.rule {
  height: 1px;
  margin-top: clamp(26px, 3.8vw, 40px);
  background: linear-gradient(90deg, rgba(248, 243, 231, 0.28), rgba(248, 243, 231, 0.06));
}

@media (max-width: 640px) {
  .inner {
    padding-block: 40px 32px;
  }

  .eyebrow {
    margin-bottom: 14px;
  }
}
</style>
