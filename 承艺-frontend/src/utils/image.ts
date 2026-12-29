/**
 * 为后端文件地址追加等比缩略图宽度参数。
 * 外链、data URI 与非 /api/files 地址原样返回，避免破坏 AI 生图等外部资源。
 */
export function fileThumb(url: string | null | undefined, width: number) {
  if (!url) return ''
  // 静态封面已有 640px 缩略版：列表场景直接用小图，详情场景保留原图
  if (url.startsWith('/covers/') && !url.includes('/thumbs/')) {
    return width <= 800 ? url.replace('/covers/', '/covers/thumbs/') : url
  }
  const marker = '/api/files/'
  const index = url.indexOf(marker)
  if (index === -1) return url
  const prefix = url.slice(0, index + marker.length)
  const rest = url.slice(index + marker.length)
  const [fileId, query = ''] = rest.split('?')
  const params = new URLSearchParams(query)
  params.set('w', String(width))
  return `${prefix}${fileId}?${params.toString()}`
}
