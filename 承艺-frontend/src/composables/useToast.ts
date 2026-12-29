import { readonly, ref } from 'vue'

export type ToastType = 'success' | 'error' | 'info'

export interface ToastItem {
  id: number
  message: string
  type: ToastType
}

const items = ref<ToastItem[]>([])
let seed = 0

function dismiss(id: number) {
  items.value = items.value.filter((item) => item.id !== id)
}

/** 全局轻量提示：不依赖第三方组件库，统一操作反馈。 */
function toast(message: string, type: ToastType = 'info', duration = 3200) {
  const text = message.trim()
  if (!text) return
  const id = ++seed
  items.value = [...items.value, { id, message: text, type }]
  window.setTimeout(() => dismiss(id), duration)
}

export function useToast() {
  return { items: readonly(items), toast, dismiss }
}
