import { isRef, nextTick, onBeforeUnmount, ref, watch, type Ref } from 'vue'

type OpenSource = Ref<boolean> | (() => boolean)

export interface UseDialogOptions {
  /** 控制弹层显隐的响应式状态 */
  open: OpenSource
  /** ESC 关闭时调用，由调用方决定如何收尾 */
  onClose: () => void
  /** 打开后优先聚焦的元素，缺省时聚焦容器内第一个可聚焦元素 */
  initialFocus?: Ref<HTMLElement | null>
}

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'area[href]',
  'button:not([disabled])',
  'input:not([disabled]):not([type="hidden"])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  'iframe',
  'object',
  'embed',
  '[tabindex]:not([tabindex="-1"])',
  '[contenteditable="true"]',
].join(',')

/** 仅栈顶弹层响应 ESC / Tab，避免嵌套弹层重复处理 */
const openDialogs: symbol[] = []

let scrollLockCount = 0
let savedOverflow = ''
let savedPaddingRight = ''

function lockBodyScroll() {
  if (scrollLockCount === 0) {
    const body = document.body
    savedOverflow = body.style.overflow
    savedPaddingRight = body.style.paddingRight
    const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth
    body.style.overflow = 'hidden'
    if (scrollbarWidth > 0) {
      const currentPadding = Number.parseFloat(window.getComputedStyle(body).paddingRight) || 0
      body.style.paddingRight = `${currentPadding + scrollbarWidth}px`
    }
  }
  scrollLockCount += 1
}

function unlockBodyScroll() {
  scrollLockCount = Math.max(0, scrollLockCount - 1)
  if (scrollLockCount === 0) {
    document.body.style.overflow = savedOverflow
    document.body.style.paddingRight = savedPaddingRight
  }
}

function focusableElements(container: HTMLElement): HTMLElement[] {
  return Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)).filter((element) => {
    if (element.getAttribute('tabindex') === '-1') return false
    if (element.getAttribute('aria-hidden') === 'true') return false
    return element.getClientRects().length > 0
  })
}

/**
 * 弹层通用行为：滚动锁定、ESC 关闭、焦点陷阱与关闭后焦点归还。
 * 用法：把返回的 containerRef 绑定到弹层根节点，弹层根节点建议带 tabindex="-1"。
 */
export function useDialog(options: UseDialogOptions) {
  const containerRef = ref<HTMLElement | null>(null)
  const isOpen = () => (isRef(options.open) ? options.open.value : options.open())

  let token: symbol | null = null
  let previouslyFocused: HTMLElement | null = null

  function isTopmost() {
    return token !== null && openDialogs[openDialogs.length - 1] === token
  }

  function focusInitial() {
    const container = containerRef.value
    if (!container) return
    const preferred = options.initialFocus?.value
    if (preferred && preferred.isConnected && container.contains(preferred)) {
      preferred.focus({ preventScroll: true })
      return
    }
    const items = focusableElements(container)
    if (items.length) items[0].focus({ preventScroll: true })
    else container.focus({ preventScroll: true })
  }

  function handleKeydown(event: KeyboardEvent) {
    if (!isTopmost()) return

    if (event.key === 'Escape') {
      event.preventDefault()
      event.stopPropagation()
      options.onClose()
      return
    }

    if (event.key !== 'Tab') return
    const container = containerRef.value
    if (!container) {
      event.preventDefault()
      return
    }

    const items = focusableElements(container)
    if (!items.length) {
      event.preventDefault()
      container.focus({ preventScroll: true })
      return
    }

    const first = items[0]
    const last = items[items.length - 1]
    const active = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const inside = active !== null && container.contains(active)

    if (event.shiftKey) {
      if (!inside || active === first) {
        event.preventDefault()
        last.focus({ preventScroll: true })
      }
    } else if (!inside || active === last) {
      event.preventDefault()
      first.focus({ preventScroll: true })
    }
  }

  function activate() {
    if (token) return
    previouslyFocused = document.activeElement instanceof HTMLElement ? document.activeElement : null
    token = Symbol('dialog')
    openDialogs.push(token)
    lockBodyScroll()
    document.addEventListener('keydown', handleKeydown, true)
    void nextTick(() => {
      if (token) focusInitial()
    })
  }

  function deactivate(restoreFocus: boolean) {
    if (!token) return
    document.removeEventListener('keydown', handleKeydown, true)
    const index = openDialogs.lastIndexOf(token)
    if (index !== -1) openDialogs.splice(index, 1)
    token = null
    unlockBodyScroll()

    const target = previouslyFocused
    previouslyFocused = null
    if (restoreFocus && target && target.isConnected) target.focus({ preventScroll: true })
  }

  watch(
    isOpen,
    (open) => {
      if (open) activate()
      else deactivate(true)
    },
    { immediate: true, flush: 'post' },
  )

  onBeforeUnmount(() => deactivate(true))

  return { containerRef }
}
