<script setup lang="ts">
import type { Comment, CommentNode } from '@/api/community'

defineOptions({ name: 'CommentItem' })
const props = defineProps<{
  comment: CommentNode
  currentUserId?: number
  isAdmin: boolean
}>()
const emit = defineEmits<{
  reply: [comment: Comment]
  remove: [comment: Comment]
}>()

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN', {
    year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit',
  })
}

function canDelete() {
  return props.isAdmin || props.currentUserId === props.comment.userId
}
</script>

<template>
  <div class="comment-node">
    <article class="comment">
      <div class="meta">
        <strong>{{ comment.userNickname ?? '用户' }}</strong>
        <time>{{ formatDate(comment.createdAt) }}</time>
      </div>
      <p>{{ comment.content }}</p>
      <div class="actions">
        <button type="button" @click="emit('reply', comment)">回复</button>
        <button v-if="canDelete()" type="button" @click="emit('remove', comment)">删除</button>
      </div>
    </article>
    <div v-if="comment.children.length" class="children">
      <CommentItem
        v-for="child in comment.children"
        :key="child.id"
        :comment="child"
        :current-user-id="currentUserId"
        :is-admin="isAdmin"
        @reply="emit('reply', $event)"
        @remove="emit('remove', $event)"
      />
    </div>
  </div>
</template>

<style scoped>
.comment { padding: 10px 0; }
.meta { display: flex; align-items: center; gap: 12px; }
.meta strong { color: var(--dai); font-size: 14px; }
.meta time { color: var(--dai-soft); font-size: 11px; }
.comment p { margin: 7px 0; color: var(--ink-2); line-height: 1.8; white-space: pre-wrap; }
.actions { display: flex; gap: 12px; }
.actions button { padding: 0; border: 0; background: none; color: var(--dai-soft); font-size: 12px; cursor: pointer; }
.actions button:hover { color: var(--cinnabar); }
.children { margin-left: 24px; padding-left: 18px; border-left: 2px solid var(--line); }
.comment-node { border-bottom: 1px solid var(--line); }
.comment-node:last-child { border-bottom: 0; }
@media (max-width: 900px) {
  .children { margin-left: 10px; padding-left: 12px; }
}
</style>
