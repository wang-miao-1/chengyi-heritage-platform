import { reactive } from 'vue'

export interface ConfirmOptions {
  title?: string
  message: string
  confirmText?: string
  cancelText?: string
  danger?: boolean
}

interface ConfirmState {
  open: boolean
  title: string
  message: string
  confirmText: string
  cancelText: string
  danger: boolean
  resolve: ((value: boolean) => void) | null
}

export const confirmState = reactive<ConfirmState>({
  open: false,
  title: '确认操作',
  message: '',
  confirmText: '确认',
  cancelText: '取消',
  danger: true,
  resolve: null,
})

/**
 * 品牌化确认弹层。用法：
 * const ok = await confirmDialog({ message: '确定删除吗？', confirmText: '删除' })
 */
export function confirmDialog(options: ConfirmOptions | string): Promise<boolean> {
  const opts = typeof options === 'string' ? { message: options } : options
  // 若已有弹层未关闭，先按取消结算，避免 Promise 悬空
  confirmState.resolve?.(false)

  return new Promise<boolean>((resolve) => {
    confirmState.title = opts.title ?? '确认操作'
    confirmState.message = opts.message
    confirmState.confirmText = opts.confirmText ?? '确认'
    confirmState.cancelText = opts.cancelText ?? '取消'
    confirmState.danger = opts.danger ?? true
    confirmState.resolve = resolve
    confirmState.open = true
  })
}

export function resolveConfirm(value: boolean) {
  const resolve = confirmState.resolve
  confirmState.open = false
  confirmState.resolve = null
  resolve?.(value)
}
