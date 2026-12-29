import type { Directive } from 'vue'

type RevealElement = HTMLElement & { __revealObserver?: IntersectionObserver }

function prefersReducedMotion() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

/**
 * 滚动入场指令：元素进入视口后淡入上移，只执行一次。
 * 用法：v-reveal 或 v-reveal="120"（延迟毫秒，用于列表交错）。
 */
export const vReveal: Directive<HTMLElement, number | undefined> = {
  mounted(el, binding) {
    el.classList.add('reveal')
    const delay = Number(binding.value ?? 0)
    if (delay > 0) {
      el.style.setProperty('--reveal-delay', `${delay}ms`)
    }
    if (prefersReducedMotion() || !('IntersectionObserver' in window)) {
      el.classList.add('is-visible')
      return
    }
    const observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          el.classList.add('is-visible')
          observer.unobserve(el)
        }
      },
      { threshold: 0.08, rootMargin: '0px 0px -32px 0px' },
    )
    observer.observe(el)
    ;(el as RevealElement).__revealObserver = observer
  },
  unmounted(el) {
    ;(el as RevealElement).__revealObserver?.disconnect()
  },
}
