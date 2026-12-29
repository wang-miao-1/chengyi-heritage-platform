<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

interface LightboxImage {
  src: string
  alt?: string
}

const props = defineProps<{
  images: LightboxImage[]
  modelValue: number | null
}>()

const emit = defineEmits<{ 'update:modelValue': [value: number | null] }>()

const root = ref<HTMLElement | null>(null)
const closeButton = ref<HTMLButtonElement | null>(null)

const isOpen = computed(() => props.modelValue !== null && props.images.length > 0)
const currentIndex = computed(() => {
  const max = Math.max(0, props.images.length - 1)
  return Math.min(Math.max(0, props.modelValue ?? 0), max)
})
const current = computed<LightboxImage | null>(() => props.images[currentIndex.value] ?? null)
const hasMultiple = computed(() => props.images.length > 1)

let triggerElement: HTMLElement | null = null
let scrollLocked = false
let previousOverflow = ''
let previousPaddingRight = ''
let swallowClick = false
let swallowTimer: number | null = null
let touchStartX = 0
let touchStartY = 0

function close() {
  emit('update:modelValue', null)
}

function go(step: number) {
  if (!hasMultiple.value) return
  const total = props.images.length
  emit('update:modelValue', (currentIndex.value + step + total) % total)
}

function lockScroll() {
  const body = document.body
  previousOverflow = body.style.overflow
  previousPaddingRight = body.style.paddingRight
  const scrollbar = window.innerWidth - document.documentElement.clientWidth
  body.style.overflow = 'hidden'
  if (scrollbar > 0) {
    const padding = Number.parseFloat(window.getComputedStyle(body).paddingRight) || 0
    body.style.paddingRight = `${padding + scrollbar}px`
  }
}

function unlockScroll() {
  const body = document.body
  body.style.overflow = previousOverflow
  body.style.paddingRight = previousPaddingRight
}

function focusables() {
  const container = root.value
  if (!container) return []
  return Array.from(
    container.querySelectorAll<HTMLElement>('button:not([disabled]), [href], [tabindex]:not([tabindex="-1"])'),
  )
}

function trapFocus(event: KeyboardEvent) {
  const nodes = focusables()
  if (!nodes.length) {
    event.preventDefault()
    return
  }
  const first = nodes[0]
  const last = nodes[nodes.length - 1]
  const active = document.activeElement
  if (!root.value?.contains(active)) {
    event.preventDefault()
    first.focus()
    return
  }
  if (event.shiftKey && active === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && active === last) {
    event.preventDefault()
    first.focus()
  }
}

function onKeydown(event: KeyboardEvent) {
  if (!isOpen.value) return
  if (event.key === 'Escape') {
    event.preventDefault()
    close()
    return
  }
  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    go(-1)
    return
  }
  if (event.key === 'ArrowRight') {
    event.preventDefault()
    go(1)
    return
  }
  if (event.key === 'Tab') trapFocus(event)
}

function onTouchStart(event: TouchEvent) {
  const touch = event.changedTouches[0]
  if (!touch) return
  touchStartX = touch.clientX
  touchStartY = touch.clientY
}

function onTouchEnd(event: TouchEvent) {
  const touch = event.changedTouches[0]
  if (!touch) return
  const dx = touch.clientX - touchStartX
  const dy = touch.clientY - touchStartY
  if (Math.abs(dx) < 40 || Math.abs(dx) < Math.abs(dy)) return
  // 滑动结束后浏览器仍可能补发 click，短暂忽略，避免误触遮罩关闭
  swallowClick = true
  if (swallowTimer !== null) window.clearTimeout(swallowTimer)
  swallowTimer = window.setTimeout(() => {
    swallowClick = false
    swallowTimer = null
  }, 320)
  go(dx > 0 ? -1 : 1)
}

function onOverlayClick(event: MouseEvent) {
  if (event.target !== event.currentTarget) return
  if (swallowClick) {
    swallowClick = false
    return
  }
  close()
}

watch(
  isOpen,
  async (open) => {
    if (open) {
      triggerElement = document.activeElement instanceof HTMLElement ? document.activeElement : null
      if (!scrollLocked) {
        lockScroll()
        scrollLocked = true
      }
      window.addEventListener('keydown', onKeydown)
      await nextTick()
      closeButton.value?.focus()
      return
    }
    window.removeEventListener('keydown', onKeydown)
    if (scrollLocked) {
      unlockScroll()
      scrollLocked = false
    }
    if (triggerElement && document.contains(triggerElement)) triggerElement.focus()
    triggerElement = null
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  if (scrollLocked) unlockScroll()
  if (swallowTimer !== null) window.clearTimeout(swallowTimer)
})
</script>

<template>
  <Teleport to="body">
    <Transition name="lb-fade">
      <div
        v-if="isOpen && current"
        ref="root"
        class="lightbox"
        role="dialog"
        aria-modal="true"
        aria-label="图片查看"
        @click="onOverlayClick"
        @touchstart.passive="onTouchStart"
        @touchend.passive="onTouchEnd"
      >
        <div class="lightbox-grain" aria-hidden="true" />

        <button ref="closeButton" type="button" class="lb-btn lb-close" aria-label="关闭图片查看" @click="close">
          <span aria-hidden="true">×</span>
        </button>

        <template v-if="hasMultiple">
          <button type="button" class="lb-btn lb-prev" aria-label="上一张" @click="go(-1)">
            <span aria-hidden="true">‹</span>
          </button>
          <button type="button" class="lb-btn lb-next" aria-label="下一张" @click="go(1)">
            <span aria-hidden="true">›</span>
          </button>
        </template>

        <figure class="lb-figure">
          <img class="lb-image" :src="current.src" :alt="current.alt ?? ''" decoding="async" draggable="false" />
          <figcaption v-if="current.alt" class="lb-caption">{{ current.alt }}</figcaption>
        </figure>

        <p class="lb-counter" aria-live="polite">
          <span>{{ currentIndex + 1 }}</span>
          <span class="lb-sep" aria-hidden="true">/</span>
          <span>{{ images.length }}</span>
        </p>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.lightbox {
  position: fixed;
  inset: 0;
  z-index: var(--z-modal, 1000);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: clamp(64px, 10vh, 96px) clamp(16px, 8vw, 104px) clamp(72px, 12vh, 104px);
  background: rgba(12, 11, 9, 0.94);
  overscroll-behavior: contain;
}

/* 极轻的颗粒质感，不干扰图像本身 */
.lightbox-grain {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.06;
  background-image: repeating-radial-gradient(circle at 0 0, rgba(248, 243, 231, 0.9) 0 1px, transparent 1px 3px);
  background-size: 4px 4px;
}

.lb-figure {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  max-width: 90vw;
  margin: 0;
  transition: transform 280ms var(--ease-out);
}

.lb-image {
  display: block;
  max-width: 90vw;
  max-height: 84vh;
  object-fit: contain;
  border-radius: 2px;
  background: rgba(29, 26, 21, 0.9);
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.45);
  cursor: default;
  user-select: none;
  -webkit-user-drag: none;
}

.lb-caption {
  max-width: min(90vw, 760px);
  overflow: hidden;
  color: var(--cream-dim);
  font-size: 13px;
  letter-spacing: 0.04em;
  line-height: 1.6;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lb-btn {
  position: absolute;
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  padding: 0;
  border: 1px solid rgba(248, 243, 231, 0.22);
  border-radius: 50%;
  background: rgba(29, 26, 21, 0.55);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 24px;
  line-height: 1;
  cursor: pointer;
  transition: background-color var(--dur) ease, border-color var(--dur) ease, color var(--dur) ease;
}

.lb-btn:hover {
  border-color: rgba(248, 243, 231, 0.5);
  background: rgba(166, 75, 60, 0.9);
  color: #fdf9f1;
}

.lb-btn:focus-visible {
  outline: 2px solid var(--cream);
  outline-offset: 3px;
}

.lb-close {
  top: clamp(14px, 3vh, 28px);
  right: clamp(14px, 3vw, 28px);
  font-family: var(--sans);
  font-size: 27px;
}

.lb-prev,
.lb-next {
  top: 50%;
  transform: translateY(-50%);
}

.lb-prev {
  left: clamp(10px, 2.4vw, 32px);
}

.lb-next {
  right: clamp(10px, 2.4vw, 32px);
}

.lb-counter {
  position: absolute;
  bottom: clamp(20px, 4vh, 34px);
  left: 50%;
  display: inline-flex;
  align-items: baseline;
  gap: 7px;
  margin: 0;
  padding: 6px 14px;
  border: 1px solid rgba(248, 243, 231, 0.16);
  color: var(--cream);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.12em;
  transform: translateX(-50%);
  pointer-events: none;
}

.lb-sep {
  color: rgba(248, 243, 231, 0.45);
}

/* 过渡：遮罩淡入淡出，图片轻微缩放 */
.lb-fade-enter-active,
.lb-fade-leave-active {
  transition: opacity 220ms var(--ease-out);
}

.lb-fade-enter-from,
.lb-fade-leave-to {
  opacity: 0;
}

.lb-fade-enter-from .lb-figure {
  transform: scale(0.985);
}

.lb-fade-leave-active .lb-figure {
  transition-duration: 160ms;
}

.lb-fade-leave-to .lb-figure {
  transform: scale(0.99);
}

@media (max-width: 640px) {
  .lightbox {
    padding: 56px 12px 64px;
  }

  .lb-btn {
    width: 44px;
    height: 44px;
  }

  .lb-prev {
    left: 6px;
  }

  .lb-next {
    right: 6px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .lb-fade-enter-active,
  .lb-fade-leave-active,
  .lb-fade-leave-active .lb-figure,
  .lb-figure {
    transition: none;
  }

  .lb-fade-enter-from .lb-figure,
  .lb-fade-leave-to .lb-figure {
    transform: none;
  }
}
</style>
