import http from '@/api/http'
import type { PublicAuthor } from '@/api/archive'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Post {
  id: number
  userId: number
  content: string
  imageUrls: string[]
  topic: string
  status: string
  reviewRemark: string | null
  likeCount: number
  commentCount: number
  viewCount: number
  createdAt: string
  updatedAt: string
  author: PublicAuthor | null
  liked?: boolean
}

export interface Topic {
  topic: string
  postCount: number
}

export interface Comment {
  id: number
  targetType: string
  targetId: number
  userId: number
  parentId?: number
  replyToUserId?: number
  content: string
  likeCount: number
  createdAt: string
  userNickname?: string
}

export interface CommentNode extends Comment {
  children: CommentNode[]
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export async function fetchPosts(params: { page: number; size: number; topic?: string; keyword?: string }) {
  const { data } = await http.get<ApiResult<PageResult<Post>>>('/posts', { params })
  return data.data
}

export async function fetchTopics() {
  const { data } = await http.get<ApiResult<Topic[]>>('/posts/topics')
  return data.data
}

export async function fetchPost(id: number) {
  const { data } = await http.get<ApiResult<Post>>(`/posts/${id}`)
  return data.data
}

export async function createPost(data: { content: string; imageUrls?: string[]; topic: string }) {
  const { data: res } = await http.post<ApiResult<Post>>('/posts', data)
  return res.data
}

export async function deletePost(id: number) {
  const { data: res } = await http.delete<ApiResult<boolean>>(`/posts/${id}`)
  return res.data
}

export async function fetchComments(targetType: string, targetId: number) {
  const { data } = await http.get<ApiResult<Comment[]>>('/comments', { params: { targetType, targetId } })
  return data.data
}

export async function createComment(data: { targetType: string; targetId: number; parentId?: number; replyToUserId?: number; content: string }) {
  const { data: res } = await http.post<ApiResult<Comment>>('/comments', data)
  return res.data
}

export async function deleteComment(id: number) {
  const { data: res } = await http.delete<ApiResult<boolean>>(`/comments/${id}`)
  return res.data
}
