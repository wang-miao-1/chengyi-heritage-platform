import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Conversation {
  peerId: number
  peerNickname: string
  peerAvatar: string | null
  lastMessage: string
  lastMessageAt: string
  unreadCount: number
}

export interface Message {
  id: number
  senderId: number
  receiverId: number
  content: string
  read: boolean
  createdAt: string
}

export async function fetchConversations() {
  const { data } = await http.get<ApiResult<Conversation[]>>('/messages/conversations')
  return data.data
}

export async function fetchMessages(peerId: number) {
  const { data } = await http.get<ApiResult<Message[]>>(`/messages/${peerId}`)
  return data.data
}

export async function sendMessage(receiverId: number, content: string) {
  const { data } = await http.post<ApiResult<Message>>('/messages', { receiverId, content })
  return data.data
}

export async function markConversationRead(peerId: number) {
  await http.put<ApiResult<void>>(`/messages/${peerId}/read`)
}

export async function fetchUnreadMessageCount() {
  const { data } = await http.get<ApiResult<number>>('/messages/unread-count')
  return data.data
}

export async function deleteConversation(peerId: number) {
  await http.delete<ApiResult<void>>(`/messages/${peerId}`)
}
