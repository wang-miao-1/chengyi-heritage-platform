<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import CyEmptyState from '@/components/ui/CyEmptyState.vue'
import {
  fetchConversations,
  fetchMessages,
  sendMessage,
  markConversationRead,
  deleteConversation,
  type Conversation,
  type Message,
} from '@/api/message'
import { useAuthStore } from '@/stores/auth'
import { confirmDialog } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const route = useRoute()
const auth = useAuthStore()
const { toast } = useToast()

const conversations = ref<Conversation[]>([])
const messages = ref<Message[]>([])
const activePeer = ref<number | null>(null)
const input = ref('')
const loading = ref(true)
const msgLoading = ref(false)
const sending = ref(false)
const error = ref('')
const chatBodyRef = ref<HTMLElement | null>(null)

const activeConversation = computed(() =>
  conversations.value.find((c) => c.peerId === activePeer.value) ?? null,
)

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}

async function scrollToBottom() {
  await nextTick()
  if (chatBodyRef.value) {
    chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
  }
}

async function loadConversations() {
  loading.value = true
  error.value = ''
  try {
    conversations.value = await fetchConversations()
    const presetPeer = Number(route.query.peerId)
    if (Number.isFinite(presetPeer) && presetPeer > 0) {
      await openConversation(presetPeer)
    }
  } catch {
    error.value = '会话列表加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function openConversation(peerId: number) {
  activePeer.value = peerId
  msgLoading.value = true
  error.value = ''
  try {
    messages.value = await fetchMessages(peerId)
    await markConversationRead(peerId)
    const conv = conversations.value.find((c) => c.peerId === peerId)
    if (conv) conv.unreadCount = 0
    await scrollToBottom()
  } catch {
    error.value = '消息记录加载失败，请稍后重试。'
  } finally {
    msgLoading.value = false
  }
}

async function onSend() {
  if (!activePeer.value) return
  const text = input.value.trim()
  if (!text || sending.value) return
  sending.value = true
  error.value = ''
  try {
    const msg = await sendMessage(activePeer.value, text)
    messages.value.push(msg)
    input.value = ''
    const conv = conversations.value.find((c) => c.peerId === activePeer.value)
    if (conv) {
      conv.lastMessage = text
      conv.lastMessageAt = msg.createdAt
    }
    await scrollToBottom()
  } catch (e) {
    const msg = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '发送失败'
    error.value = msg
    toast(msg, 'error')
  } finally {
    sending.value = false
  }
}

async function onDelete(peerId: number) {
  const ok = await confirmDialog({
    title: '删除会话',
    message: '确定删除与该用户的全部私信记录吗？删除后无法恢复。',
    confirmText: '删除',
    danger: true,
  })
  if (!ok) return
  try {
    await deleteConversation(peerId)
    conversations.value = conversations.value.filter((c) => c.peerId !== peerId)
    if (activePeer.value === peerId) {
      activePeer.value = null
      messages.value = []
    }
    toast('会话已删除', 'success')
  } catch {
    toast('删除会话失败，请稍后重试', 'error')
  }
}

onMounted(loadConversations)
</script>

<template>
  <div>
    <PageHero
      eyebrow="传书 / MESSAGES"
      title="私信会话"
      description="与传承人、学友一对一交流技艺心得与预约事宜。"
    />

    <section class="cy-container messages-page">
      <p v-if="error" class="cy-error">{{ error }}</p>

      <div class="cy-card messages-layout" :class="{ 'has-active': activePeer !== null }">
        <aside class="conversation-list">
          <div class="conv-title">
            <h3>会话列表</h3>
            <span v-if="!loading">{{ conversations.length }}</span>
          </div>

          <div v-if="loading" class="conv-loading">
            <CySkeleton variant="rows" :count="4" />
          </div>

          <div v-else-if="!conversations.length" class="conv-empty">
            <CyEmptyState seal="信" title="暂无会话" description="前往传承人主页即可发起私信交流。" variant="compact" />
          </div>

          <ul v-else>
            <li
              v-for="c in conversations"
              :key="c.peerId"
              :class="{ active: c.peerId === activePeer }"
              @click="openConversation(c.peerId)"
            >
              <div class="conv-avatar">{{ c.peerNickname?.charAt(0) || '友' }}</div>
              <div class="conv-body">
                <div class="conv-head">
                  <span class="conv-name">{{ c.peerNickname }}</span>
                  <span class="conv-time">{{ formatDate(c.lastMessageAt) }}</span>
                </div>
                <p class="conv-last">{{ c.lastMessage }}</p>
              </div>
              <span v-if="c.unreadCount" class="unread">{{ c.unreadCount }}</span>
              <button type="button" class="conv-del" title="删除会话" aria-label="删除会话" @click.stop="onDelete(c.peerId)">
                ×
              </button>
            </li>
          </ul>
        </aside>

        <div class="chat-panel">
          <template v-if="activePeer !== null">
            <div class="chat-head">
              <button type="button" class="mobile-back" @click="activePeer = null">← 返回</button>
              <span class="chat-peer-avatar">{{ activeConversation?.peerNickname?.charAt(0) || '友' }}</span>
              <strong>{{ activeConversation?.peerNickname || `用户 #${activePeer}` }}</strong>
            </div>

            <div ref="chatBodyRef" class="chat-body">
              <CySkeleton v-if="msgLoading" variant="list" :count="3" />
              <template v-else>
                <div
                  v-for="m in messages"
                  :key="m.id"
                  :class="['msg', m.senderId === auth.user?.id ? 'msg-me' : 'msg-peer']"
                >
                  <div class="bubble">{{ m.content }}</div>
                  <span class="msg-time">{{ formatDate(m.createdAt) }}</span>
                </div>
                <div v-if="!messages.length" class="chat-empty">还没有消息，打个招呼吧。</div>
              </template>
            </div>

            <div class="chat-input">
              <textarea
                v-model="input"
                class="cy-field"
                rows="2"
                placeholder="输入消息…（Enter 发送，Shift+Enter 换行）"
                @keydown.enter.exact.prevent="onSend"
              />
              <button type="button" class="cy-btn-cinnabar send-btn" :disabled="sending || !input.trim()" @click="onSend">
                {{ sending ? '发送中…' : '发送' }}
              </button>
            </div>
          </template>

          <div v-else class="chat-placeholder">
            <span class="placeholder-seal" aria-hidden="true">书</span>
            <p>选择左侧会话开始交流</p>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.messages-page {
  padding: 40px 0 80px;
}

.messages-layout {
  display: grid;
  grid-template-columns: 310px minmax(0, 1fr);
  min-height: 580px;
  max-height: 74vh;
  overflow: hidden;
}

.conversation-list {
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--line);
  background: var(--paper-2);
  overflow: hidden;
}

.conv-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);
  background: var(--paper);
}

.conv-title h3 {
  margin: 0;
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
}

.conv-title span {
  padding: 1px 7px;
  background: var(--bg);
  color: var(--ink-3);
  font-size: 11px;
}

.conv-loading,
.conv-empty {
  padding: 14px;
}

.conversation-list ul {
  flex: 1;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.conversation-list li {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--line-soft);
  border-left: 3px solid transparent;
  cursor: pointer;
}

.conversation-list li:hover {
  background: var(--paper);
}

.conversation-list li.active {
  border-left-color: var(--cinnabar);
  background: var(--surface-elevated);
}

.conv-avatar {
  display: grid;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  place-items: center;
  background: var(--dai);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 15px;
}

.conv-body {
  flex: 1;
  min-width: 0;
}

.conv-head {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

.conv-name {
  font-weight: 600;
  font-size: 14px;
}

.conv-time {
  color: var(--ink-3);
  font-size: 11px;
  white-space: nowrap;
}

.conv-last {
  margin: 4px 0 0;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.unread {
  display: grid;
  min-width: 18px;
  height: 18px;
  place-items: center;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--cinnabar);
  color: #fff;
  font-size: 11px;
}

.conv-del {
  border: none;
  background: transparent;
  color: var(--ink-3);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  opacity: 0.6;
}

.conv-del:hover {
  color: var(--cinnabar);
  opacity: 1;
}

.chat-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--surface-elevated);
  overflow: hidden;
}

.chat-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 13px 20px;
  border-bottom: 1px solid var(--line);
  background: var(--paper);
}

.mobile-back {
  display: none;
  border: none;
  background: transparent;
  color: var(--dai);
  font-size: 13px;
  cursor: pointer;
}

.chat-peer-avatar {
  display: grid;
  width: 28px;
  height: 28px;
  place-items: center;
  background: var(--cinnabar);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 13px;
}

.chat-head strong {
  font-family: var(--serif);
  font-size: 16px;
}

.chat-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
  overflow-y: auto;
  background: var(--bg);
}

.msg {
  display: flex;
  max-width: 72%;
  flex-direction: column;
}

.msg-me {
  align-self: flex-end;
  align-items: flex-end;
}

.msg-peer {
  align-self: flex-start;
  align-items: flex-start;
}

.bubble {
  padding: 10px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  color: var(--ink);
  font-size: 14px;
  line-height: 1.65;
  word-break: break-word;
  white-space: pre-wrap;
}

.msg-me .bubble {
  border-color: var(--dai);
  background: var(--dai);
  color: var(--cream);
}

.msg-time {
  margin-top: 4px;
  color: var(--ink-3);
  font-size: 11px;
}

.chat-input {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  padding: 14px 16px;
  border-top: 1px solid var(--line);
  background: var(--paper);
}

.chat-input textarea {
  flex: 1;
  resize: none;
}

.send-btn {
  height: 44px;
  flex-shrink: 0;
}

.chat-placeholder {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  color: var(--ink-3);
}

.placeholder-seal {
  display: grid;
  width: 52px;
  height: 52px;
  place-items: center;
  border: 1px solid var(--border-strong);
  background: var(--paper-2);
  color: var(--gold-deep);
  font-family: var(--serif);
  font-size: 22px;
  transform: rotate(-3deg);
}

.chat-empty {
  margin: auto;
  color: var(--ink-3);
  font-size: 13px;
}

@media (max-width: 768px) {
  .messages-layout {
    grid-template-columns: 1fr;
    max-height: none;
    min-height: 500px;
  }

  .conversation-list {
    border-right: 0;
  }

  .messages-layout.has-active .conversation-list {
    display: none;
  }

  .messages-layout:not(.has-active) .chat-panel {
    display: none;
  }

  .mobile-back {
    display: inline-block;
    margin-right: 4px;
  }

  .msg {
    max-width: 86%;
  }
}
</style>
