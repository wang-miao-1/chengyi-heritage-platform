import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface RegionStat {
  region: string
  archiveCount: number
}

export interface RegionArchive {
  id: number
  name: string
  craftType: string | null
  heritageLevel: string | null
  coverUrl: string | null
  intro: string | null
}

export async function fetchRegionStats() {
  const { data } = await http.get<ApiResult<RegionStat[]>>('/heritage-map/regions')
  return data.data
}

export async function fetchRegionArchives(region: string) {
  const { data } = await http.get<ApiResult<RegionArchive[]>>('/heritage-map/region', {
    params: { region },
  })
  return data.data
}
