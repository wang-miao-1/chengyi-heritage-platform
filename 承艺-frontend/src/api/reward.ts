import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Reward {
  id: number
  senderId: number
  senderNickname: string
  senderAvatar: string | null
  receiverId: number
  workId: number | null
  workTitle: string | null
  amount: number
  message: string | null
  createdAt: string
}

export async function rewardWork(workId: number, amount: number, message?: string) {
  const { data } = await http.post<ApiResult<Reward>>('/rewards', { workId, amount, message })
  return data.data
}

export async function fetchRewardsByWork(workId: number) {
  const { data } = await http.get<ApiResult<Reward[]>>(`/rewards/work/${workId}`)
  return data.data
}

export async function fetchRewardTotalByWork(workId: number) {
  const { data } = await http.get<ApiResult<number>>(`/rewards/work/${workId}/total`)
  return data.data
}

export async function fetchSentRewards() {
  const { data } = await http.get<ApiResult<Reward[]>>('/rewards/sent')
  return data.data
}

export async function fetchReceivedRewards() {
  const { data } = await http.get<ApiResult<Reward[]>>('/rewards/received')
  return data.data
}
