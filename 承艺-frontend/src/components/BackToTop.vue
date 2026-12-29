<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'

const visible = ref(false)
let ticking = false

function update() {
  visible.value = window.scrollY > 600
  ticking = false
}

function onScroll() {
  if (ticking) return
  ticking = true
  requestAnimationFrame(update)
}

function toTop() {
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' })
}

onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  update()
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <Transition name="totop">
    <button v-if="visible" class="back-top" type="button" aria-label="回到顶部" @click="toTop">
      <span class="arrow" aria-hidden="true">↑</span>
      <span class="label" aria-hidden="true">TOP</span>
    </button>
  </Transition>
</template>

<style scoped>
.back-top {
  position: fixed;
  right: 28px;
  bottom: 28px;
  z-index: 40;
  display: flex;
  width: 48px;
  height: 48px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  border: 1px solid var(--hair);
  border-radius: 50%;
  background: color-mix(in srgb, var(--paper) 86%, transparent);
  color: var(--ink);
  cursor: pointer;
  backdrop-filter: blur(8px);
  transition:
    border-color var(--dur) ease,
    color var(--dur) ease,
    transform var(--dur) var(--ease-out);
}

.back-top:hover {
  border-color: var(--gold);
  color: var(--gold-deep);
}

.back-top:active {
  transform: translateY(1px);
}

.back-top:focus-visible {
  outline: 2px solid var(--gold);
  outline-offset: 3px;
}

.arrow {
  font-size: 15px;
  line-height: 1;
}

.label {
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.18em;
}

.totop-enter-active,
.totop-leave-active {
  transition:
    opacity 240ms ease,
    transform 240ms var(--ease-out);
}

.totop-enter-from,
.totop-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (max-width: 640px) {
  .back-top {
    right: 16px;
    bottom: 20px;
    width: 44px;
    height: 44px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .totop-enter-active,
  .totop-leave-active {
    transition: none;
  }
}
</style>
