/** 后台各板块共用的分页与展示格式化工具，保持与原 Admin.vue 一致的行为。 */
export const PAGE_SIZE = 10

export function formatDate(value?: string | null) {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

export function totalPages(total: number) {
  return Math.max(1, Math.ceil(total / PAGE_SIZE))
}
