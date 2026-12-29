/**
 * 翻页后把视口滚回列表顶部，保留顶栏高度作为留白。
 * 尊重系统的减少动效偏好：需要时改为瞬时跳转。
 */
export function scrollToList(el: HTMLElement | null, offset = 88) {
  if (!el) return
  const top = el.getBoundingClientRect().top + window.scrollY - offset
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top, behavior: reduceMotion ? 'auto' : 'smooth' })
}
