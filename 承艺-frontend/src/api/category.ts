import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Category {
  id: number
  parentId: number | null
  name: string
  level: number
  sort: number
  enabled: boolean
  children: Category[]
}

export async function fetchCategoryTree() {
  const { data } = await http.get<ApiResult<Category[]>>('/categories/tree')
  return data.data
}

let craftTypeCache: string[] | null = null

/**
 * 全站统一的「技艺类型」选项：取公开分类树里可选的分类名（有子级则取叶子节点）。
 * 分类由管理后台维护，前端不再写死工艺清单；结果带缓存，避免每个页面重复请求。
 */
export async function fetchCraftTypes(): Promise<string[]> {
  if (craftTypeCache) return craftTypeCache
  const tree = await fetchCategoryTree()
  const names: string[] = []
  const walk = (nodes: Category[]) => {
    for (const node of nodes) {
      if (!node.enabled) continue
      if (node.children?.length) walk(node.children)
      else if (!names.includes(node.name)) names.push(node.name)
    }
  }
  walk(tree)
  craftTypeCache = names
  return names
}

