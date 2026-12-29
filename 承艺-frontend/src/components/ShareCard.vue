<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { fileThumb } from '@/utils/image'
import { useDialog } from '@/composables/useDialog'
import type { Work } from '@/api/work'

const props = defineProps<{ work: Work; open: boolean }>()
const emit = defineEmits<{ (event: 'update:open', value: boolean): void }>()

const open = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value),
})
const closeRef = ref<HTMLButtonElement | null>(null)
const message = ref('')
const coverBroken = ref(false)
const { containerRef } = useDialog({
  open,
  onClose: () => { open.value = false },
  initialFocus: closeRef,
})

const shareUrl = computed(() => `${window.location.origin}/gallery/${props.work.id}`)
const tagLabels: Record<string, string> = {
  MASTER_ORIGINAL: '大师原作',
  AI_INNOVATION: 'AI 创新',
  LEARNER_PRACTICE: '学员练习',
}

watch(open, (value) => {
  if (value) {
    message.value = ''
    coverBroken.value = false
  }
})

function fallbackCopy(text: string) {
  const area = document.createElement('textarea')
  area.value = text
  area.setAttribute('readonly', '')
  area.style.position = 'fixed'
  area.style.opacity = '0'
  document.body.appendChild(area)
  area.select()
  const ok = document.execCommand('copy')
  document.body.removeChild(area)
  return ok
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText(shareUrl.value)
    message.value = '链接已复制，去分享这件作品吧'
  } catch {
    message.value = fallbackCopy(shareUrl.value) ? '链接已复制，去分享这件作品吧' : '复制失败，请手动复制地址栏链接'
  }
}

async function nativeShare() {
  if (navigator.share) {
    try {
      await navigator.share({ title: props.work.title, text: `「${props.work.title}」· 承艺非遗数字传承`, url: shareUrl.value })
      return
    } catch {
      // 用户取消分享时保持卡片打开
      return
    }
  }
  await copyLink()
}
</script>

<template>
  <Teleport to="body">
    <Transition name="share-fade">
      <div v-if="open" class="share-overlay" @click.self="open = false">
        <div ref="containerRef" class="share-dialog" role="dialog" aria-modal="true" aria-label="作品分享卡" tabindex="-1">
          <div class="share-card">
            <div class="card-cover" :class="{ 'cover-fallback': !work.imageUrl || coverBroken }">
              <img
                v-if="work.imageUrl && !coverBroken"
                :src="fileThumb(work.imageUrl, 960)"
                :alt="work.title"
                @error="coverBroken = true"
              />
              <span class="card-tag">{{ tagLabels[work.tag ?? ''] || '作品' }}</span>
              <span v-if="work.aiScore != null" class="card-score">AI {{ work.aiScore }}</span>
            </div>
            <div class="card-body">
              <p class="card-eyebrow">承艺 · 作品分享</p>
              <h2>{{ work.title }}</h2>
              <p v-if="work.description" class="card-desc">{{ work.description }}</p>
              <div class="card-meta">
                <span>{{ work.author?.nickname || '承艺创作者' }}</span>
                <span v-if="work.courseTitle">课程《{{ work.courseTitle }}》</span>
                <span v-else-if="work.archiveName">档案《{{ work.archiveName }}》</span>
              </div>
              <p class="card-foot">让手艺在数字里继续生长 · CHENGYI</p>
            </div>
          </div>

          <p v-if="message" class="share-message" role="status">{{ message }}</p>

          <div class="share-actions">
            <button ref="closeRef" type="button" class="ghost" @click="open = false">关闭</button>
            <button type="button" class="ghost" @click="copyLink">复制链接</button>
            <button type="button" class="solid" @click="nativeShare">分享作品</button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.share-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: grid;
  place-items: center;
  padding: 20px;
  overflow-y: auto;
  background: rgba(18, 16, 13, 0.72);
  backdrop-filter: blur(6px);
}

.share-dialog {
  width: min(460px, 100%);
  outline: none;
  animation: share-rise 0.3s cubic-bezier(0.22, 1, 0.36, 1);
}

.share-card {
  overflow: hidden;
  border: 1px solid rgba(190, 155, 90, 0.58);
  background: var(--paper, #f8f3e7);
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.36);
}

.card-cover {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: linear-gradient(135deg, #2a251d, #4a3d29);
}

.card-cover img { width: 100%; height: 100%; object-fit: cover; display: block; }
.card-cover.cover-fallback::after {
  content: '承艺';
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  color: rgba(248, 243, 231, 0.5);
  font-family: var(--serif);
  font-size: 48px;
  letter-spacing: 0.2em;
}
.card-tag, .card-score {
  position: absolute;
  bottom: 12px;
  padding: 3px 9px;
  border: 1px solid rgba(248, 243, 231, 0.42);
  background: rgba(20, 18, 15, 0.62);
  color: #f8f3e7;
  font-size: 10px;
  letter-spacing: 0.1em;
}
.card-tag { left: 12px; }
.card-score { right: 12px; }

.card-body { padding: 22px 24px 20px; }
.card-eyebrow { margin: 0 0 10px; color: var(--gold-deep, #8a6a34); font-size: 10px; font-weight: 600; letter-spacing: 0.22em; }
.card-body h2 { margin: 0; color: var(--ink, #211d16); font-family: var(--serif); font-size: clamp(21px, 3vw, 26px); font-weight: 600; line-height: 1.45; }
.card-desc { margin: 10px 0 0; color: var(--ink-3, #6a6459); font-size: 12px; line-height: 1.8; display: -webkit-box; overflow: hidden; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.card-meta { display: flex; flex-wrap: wrap; gap: 8px 14px; margin-top: 14px; padding-top: 12px; border-top: 1px solid rgba(33, 29, 22, 0.12); color: var(--ink-3, #6a6459); font-size: 11px; }
.card-foot { margin: 14px 0 0; color: rgba(33, 29, 22, 0.42); font-family: "Cormorant Garamond", var(--sans); font-size: 10px; letter-spacing: 0.16em; }

.share-message { margin: 12px 0 0; color: #f8f3e7; font-size: 12px; text-align: center; }
.share-actions { display: flex; justify-content: center; gap: 10px; margin-top: 16px; }
.share-actions button { padding: 9px 18px; border: 1px solid rgba(248, 243, 231, 0.4); background: transparent; color: #f8f3e7; font: inherit; font-size: 12px; letter-spacing: 0.06em; cursor: pointer; transition: background 0.2s ease, border-color 0.2s ease; }
.share-actions button:hover { border-color: var(--gold, #be9b5a); }
.share-actions .solid { border-color: var(--gold, #be9b5a); background: var(--gold, #be9b5a); color: #1d1a14; }
.share-actions .solid:hover { background: #d3b273; }

@keyframes share-rise {
  from { opacity: 0; transform: translateY(14px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

.share-fade-enter-active, .share-fade-leave-active { transition: opacity 0.22s ease; }
.share-fade-enter-from, .share-fade-leave-to { opacity: 0; }

@media (max-width: 520px) {
  .share-actions { flex-wrap: wrap; }
  .share-actions button { flex: 1 1 auto; }
}
</style>
