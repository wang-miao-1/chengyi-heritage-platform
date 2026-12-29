<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHero from '@/components/PageHero.vue'
import {
  fetchConversations, fetchMessages, sendMessage, markConversationRead,
  deleteConversation,
  type Conversation, type Message,
} from '@/api/message'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const conversations = ref<Conversation[]>([])
const messages = ref<Message[]>([])
const activePeer = ref<number | null>(null)
const input = ref('')
const loading = ref(true)
const sending = ref(false)
const error = ref('')

const activeConversation = computed(() =>
  conversations.value.find((c) => c.peerId === activePeer.value) ?? null,
)

function formatDate(value: string) {
  return new Date(value).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

async function loadConversations() {
  loading.value = true
  try {
    conversations.value = await fetchConversations()
  } catch {
    error.value = '会话加载失败'
  } finally {
    loading.value = false
  }
}

async function openConversation(peerId: number) {
  activePeer.value = peerId
  error.value = ''
  try {
    messages.value = await fetchMessages(peerId)
    await markConversationRead(peerId)
    const conv = conversations.value.find((c) => c.peerId === peerId)
    if (conv) conv.unreadCount = 0
  } catch {
    error.value = '消息加载失败'
  }
}

async function onSend() {
  if (!activePeer.value) return
  const text = input.value.trim()
  if (!text || sending.value) return
  sending.value = true
  try {
    const msg = await sendMessage(activePeer.value, text)
    messages.value.push(msg)
    input.value = ''
    // 更新会话最后消息
    const conv = conversations.value.find((c) => c.peerId === activePeer.value)
    if (conv) {
      conv.lastMessage = text
      conv.lastMessageAt = msg.createdAt
    }
  } catch (e) {
    error.value = (e as { response?: { data?: { message?: string } } })?.response?.data?.message || '发送失败'
  } finally {
    sending.value = false
  }
}

async function onDelete(peerId: number) {
  if (!confirm('确定删除该会话吗？')) return
  await deleteConversation(peerId)
  conversations.value = conversations.value.filter((c) => c.peerId !== peerId)
  if (activePeer.value === peerId) {
    activePeer.value = null
    messages.value = []
  }
}

onMounted(loadConversations)
</script>

<template>
  <PageHero title="私信" subtitle="与传承人、学友直接交流" />
  <section class="cy-container messages-page">
    <p v-if="error" class="cy-error">{{ error }}</p>
    <div class="messages-layout">
      <aside class="conversation-list">
        <h3>会话列表</h3>
        <div v-if="loading" class="empty">加载中…</div>
        <div v-else-if="!conversations.length" class="empty">暂无会话，去传承人主页发起私信吧</div>
        <ul v-else>
          <li
            v-for="c in conversations"
            :key="c.peerId"
            :class="{ active: c.peerId === activePeer }"
            @click="openConversation(c.peerId)"
          >
            <div class="conv-avatar">{{ c.peerNickname?.charAt(0) || '?' }}</div>
            <div class="conv-body">
              <div class="conv-head">
                <span class="conv-name">{{ c.peerNickname }}</span>
                <span class="conv-time">{{ formatDate(c.lastMessageAt) }}</span>
              </div>
              <p class="conv-last">{{ c.lastMessage }}</p>
            </div>
            <span v-if="c.unreadCount" class="unread">{{ c.unreadCount }}</span>
            <button class="conv-del" @click.stop="onDelete(c.peerId)" title="删除会话">×</button>
          </li>
        </ul>
      </aside>

      <div class="chat-panel">
        <template v-if="activeConversation">
          <div class="chat-head">
            <span>{{ activeConversation.peerNickname }}</span>
          </div>
          <div class="chat-body">
            <div
              v-for="m in messages"
              :key="m.id"
              :class="['msg', m.senderId === auth.user?.id ? 'msg-me' : 'msg-peer']"
            >
              <div class="bubble">{{ m.content }}</div>
              <span class="msg-time">{{ formatDate(m.createdAt) }}</span>
            </div>
            <div v-if="!messages.length" class="empty">还没有消息，打个招呼吧</div>
          </div>
          <div class="chat-input">
            <textarea
              v-model="input"
              rows="2"
              placeholder="输入消息…（Enter 发送，Shift+Enter 换行）"
              @keydown.enter.exact.prevent="onSend"
            />
            <button class="cy-btn-solid" :disabled="sending || !input.trim()" @click="onSend">
              {{ sending ? '发送中' : '发送' }}
            </button>
          </div>
        </template>
        <div v-else class="chat-placeholder">选择左侧会话开始聊天</div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.messages-page { padding: 32px 0 64px; }
.messages-layout {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 20px;
  min-height: 560px;
}
.conversation-list {
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.conversation-list h3 {
  margin: 0;
  padding: 14px 16px;
  border-bottom: 1px solid var(--line-soft);
  font-size: 15px;
}
.conversation-list ul { list-style: none; margin: 0; padding: 0; overflow-y: auto; }
.conversation-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--line-soft);
  cursor: pointer;
  position: relative;
}
.conversation-list li:hover { background: var(--paper-2); }
.conversation-list li.active { background: rgba(196, 78, 58, 0.06); }
.conv-avatar {
  width: 36px; height: 36px;
  border-radius: 50%;
  background: var(--cinnabar);
  color: #fff;
  display: grid; place-items: center;
  font-size: 14px; flex-shrink: 0;
}
.conv-body { flex: 1; min-width: 0; }
.conv-head { display: flex; justify-content: space-between; gap: 8px; }
.conv-name { font-weight: 600; font-size: 14px; }
.conv-time { font-size: 11px; color: var(--dai-soft); }
.conv-last { margin: 4px 0 0; font-size: 12px; color: var(--dai-soft); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.unread {
  background: var(--cinnabar); color: #fff;
  border-radius: 10px; min-width: 18px; height: 18px;
  display: grid; place-items: center; font-size: 11px; padding: 0 5px;
}
.conv-del {
  border: none; background: none; color: var(--dai-soft);
  cursor: pointer; font-size: 18px; padding: 0 4px;
}
.conv-del:hover { color: var(--cinnabar); }
.chat-panel {
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--paper);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.chat-head { padding: 14px 18px; border-bottom: 1px solid var(--line-soft); font-weight: 600; }
.chat-body { flex: 1; padding: 18px; overflow-y: auto; display: flex; flex-direction: column; gap: 12px; }
.msg { display: flex; flex-direction: column; max-width: 70%; }
.msg-me { align-self: flex-end; align-items: flex-end; }
.msg-peer { align-self: flex-start; }
.bubble {
  padding: 10px 14px;
  border-radius: 14px;
  background: var(--paper-2);
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
}
.msg-me .bubble { background: var(--cinnabar); color: #fff; }
.msg-time { font-size: 11px; color: var(--dai-soft); margin-top: 4px; }
.chat-input { display: flex; gap: 10px; padding: 12px; border-top: 1px solid var(--line-soft); }
.chat-input textarea {
  flex: 1; resize: none;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px 12px;
  font-family: inherit;
  font-size: 14px;
}
.chat-placeholder {
  flex: 1; display: grid; place-items: center;
  color: var(--dai-soft);
}
.empty { padding: 24px; text-align: center; color: var(--dai-soft); font-size: 14px; }
@media (max-width: 768px) {
  .messages-layout { grid-template-columns: 1fr; }
}
</style>
