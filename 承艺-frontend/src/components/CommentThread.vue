<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'
import { createComment, deleteComment, fetchComments, type Comment, type CommentNode } from '@/api/community'
import { useAuthStore } from '@/stores/auth'
import CommentItem from '@/components/CommentItem.vue'
import { confirmDialog } from '@/composables/useConfirm'

const props = defineProps<{
  targetType: 'POST' | 'WORK' | 'COURSE' | 'ARCHIVE'
  targetId: number
}>()

const emit = defineEmits<{ changed: [count: number] }>()
const auth = useAuthStore()
const router = useRouter()
const comments = ref<Comment[]>([])
const loading = ref(false)
const submitting = ref(false)
const error = ref('')
const content = ref('')
const replyTo = ref<Comment | null>(null)

const tree = computed(() => {
  const nodes = new Map<number, CommentNode>()
  comments.value.forEach((item) => nodes.set(item.id, { ...item, children: [] }))
  const roots: CommentNode[] = []
  nodes.forEach((item) => {
    const parent = item.parentId ? nodes.get(item.parentId) : undefined
    if (parent) parent.children.push(item)
    else roots.push(item)
  })
  return roots
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    comments.value = await fetchComments(props.targetType, props.targetId)
    emit('changed', comments.value.length)
  } catch (cause) {
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? '评论加载失败'
      : '评论加载失败'
  } finally {
    loading.value = false
  }
}

function ensureLogin() {
  if (auth.isLoggedIn) return true
  void router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
  return false
}

function startReply(comment: Comment) {
  if (!ensureLogin()) return
  replyTo.value = comment
  content.value = ''
}

async function submit() {
  if (!ensureLogin()) return
  const text = content.value.trim()
  if (!text || submitting.value) return
  submitting.value = true
  error.value = ''
  try {
    await createComment({
      targetType: props.targetType,
      targetId: props.targetId,
      parentId: replyTo.value?.id,
      replyToUserId: replyTo.value?.userId,
      content: text,
    })
    content.value = ''
    replyTo.value = null
    await load()
  } catch (cause) {
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? '评论发布失败'
      : '评论发布失败'
  } finally {
    submitting.value = false
  }
}

async function remove(comment: Comment) {
  if (!(await confirmDialog({ title: '删除评论', message: '确定删除这条评论吗？', confirmText: '删除' }))) return
  try {
    await deleteComment(comment.id)
    await load()
  } catch (cause) {
    error.value = axios.isAxiosError(cause)
      ? cause.response?.data?.message ?? '评论删除失败'
      : '评论删除失败'
  }
}

watch(() => props.targetId, () => void load())
onMounted(() => void load())
</script>

<template>
  <section class="comment-thread" aria-label="评论区">
    <div class="heading">
      <h2>评论与回复</h2>
      <span>{{ comments.length }} 条</span>
    </div>

    <div v-if="auth.isLoggedIn" class="editor">
      <div v-if="replyTo" class="replying">
        回复 {{ replyTo.userNickname ?? '用户' }}
        <button type="button" @click="replyTo = null">取消回复</button>
      </div>
      <textarea v-model="content" rows="3" maxlength="500" placeholder="分享你的看法" />
      <div class="editor-foot">
        <span>{{ content.length }} / 500</span>
        <button class="cy-btn-solid" type="button" :disabled="submitting || !content.trim()" @click="submit">
          {{ submitting ? '发布中' : replyTo ? '回复' : '发布评论' }}
        </button>
      </div>
    </div>
    <div v-else class="editor guest-editor">
      <p>登录后可以发表评论、回复其他观众，并保存你的交流记录。</p>
      <button class="cy-btn-solid" type="button" @click="ensureLogin">登录后参与讨论</button>
    </div>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="muted">评论加载中…</p>
    <p v-else-if="tree.length === 0" class="muted">暂无评论，来分享第一条看法。</p>

    <div v-else class="comment-list">
      <CommentItem
        v-for="root in tree"
        :key="root.id"
        :comment="root"
        :current-user-id="auth.user?.id"
        :is-admin="auth.isAdmin"
        @reply="startReply"
        @remove="remove"
      />
    </div>
  </section>
</template>

<style scoped>
.comment-thread { margin-top: 28px; }
.heading { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 14px; }
.heading h2 { margin: 0; font-family: var(--serif); font-size: 21px; }
.heading span, .muted { color: var(--dai-soft); font-size: 13px; }
.editor { padding: 16px; border: 1px solid var(--line); background: rgba(255, 255, 255, 0.45); }
.editor textarea { width: 100%; box-sizing: border-box; padding: 10px 12px; border: 1px solid var(--line); background: #fff; resize: vertical; font: inherit; }
.replying { margin-bottom: 8px; color: var(--dai); font-size: 13px; }
.replying button { margin-left: 8px; border: 0; background: none; color: var(--cinnabar); cursor: pointer; }
.guest-editor { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; }
.guest-editor p { margin: 0; color: var(--dai-soft); font-size: 13px; line-height: 1.7; }
.editor-foot { display: flex; align-items: center; justify-content: space-between; margin-top: 10px; }
.editor-foot span { color: var(--dai-soft); font-size: 12px; }
.error { padding: 10px 12px; border-left: 3px solid var(--cinnabar); color: var(--cinnabar); background: #fbeaea; }
.comment-list { display: flex; flex-direction: column; gap: 12px; margin-top: 18px; }
</style>
