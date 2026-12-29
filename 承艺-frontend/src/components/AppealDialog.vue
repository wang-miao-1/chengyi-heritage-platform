<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import axios from 'axios'
import {
  createContentAppeal,
  safeEvidenceUrl,
  type AppealTargetType,
  type ContentAppeal,
} from '@/api/appeal'
import { useDialog } from '@/composables/useDialog'
import { useAuthStore } from '@/stores/auth'

const props = defineProps<{
  open: boolean
  targetType: AppealTargetType
  targetId: number
  targetTitle?: string
}>()
const emit = defineEmits<{
  (e: 'close'): void
  (e: 'submitted', appeal: ContentAppeal): void
}>()

const auth = useAuthStore()
const reason = ref('')
const evidenceText = ref('')
const submitting = ref(false)
const submitted = ref(false)
const error = ref('')
const reasonRef = ref<HTMLTextAreaElement | null>(null)
const isOpen = computed(() => props.open)
const evidenceLines = computed(() => evidenceText.value
  .split(/\r?\n/)
  .map((line) => line.trim())
  .filter(Boolean))

function close() {
  if (!submitting.value) emit('close')
}

const { containerRef } = useDialog({ open: isOpen, onClose: close, initialFocus: reasonRef })

watch(isOpen, (open) => {
  if (!open) return
  reason.value = ''
  evidenceText.value = ''
  error.value = ''
  submitted.value = false
})

function submitError(cause: unknown) {
  if (axios.isAxiosError(cause)) {
    const status = cause.response?.status
    const message = cause.response?.data?.message as string | undefined
    if (status === 401) return message || '登录状态已失效，请重新登录后再提交申诉。'
    if (status === 403) return message || '只能申诉属于自己的内容，当前账号没有此操作权限。'
    return message || '申诉提交失败，请稍后重试。'
  }
  return '网络连接异常，申诉未能提交，请稍后重试。'
}

async function submit() {
  if (submitting.value) return
  error.value = ''

  if (!auth.isLoggedIn) {
    error.value = '请先登录，再为自己的已驳回内容提交申诉。'
    return
  }
  if (!Number.isSafeInteger(props.targetId) || props.targetId <= 0) {
    error.value = '申诉对象编号无效，请刷新页面后重试。'
    return
  }

  const trimmedReason = reason.value.trim()
  if (!trimmedReason) {
    error.value = '请填写申诉理由。'
    return
  }
  if (trimmedReason.length > 2000) {
    error.value = '申诉理由最多 2000 个字符。'
    return
  }
  if (evidenceLines.value.length > 10) {
    error.value = '申诉证据最多 10 条，请减少链接后再提交。'
    return
  }

  const evidenceUrls: string[] = []
  for (const [index, line] of evidenceLines.value.entries()) {
    const url = safeEvidenceUrl(line)
    if (!url) {
      error.value = `第 ${index + 1} 条证据链接无效或过长。仅支持 HTTP(S) 地址或不以 // 开头的站内绝对路径，且不能包含用户信息。`
      return
    }
    evidenceUrls.push(url)
  }

  submitting.value = true
  try {
    const appeal = await createContentAppeal({
      targetType: props.targetType,
      targetId: props.targetId,
      reason: trimmedReason,
      evidenceUrls,
    })
    submitted.value = true
    emit('submitted', appeal)
  } catch (cause) {
    error.value = submitError(cause)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="appeal-mask" @click.self="close">
      <section
        ref="containerRef"
        class="cy-card appeal-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="appeal-title"
        tabindex="-1"
      >
        <template v-if="submitted">
          <p class="eyebrow">提交成功</p>
          <h2 id="appeal-title">申诉已进入复审队列</h2>
          <p class="success-copy" role="status">
            当前状态为待处理，请等待管理员复审。申诉通过后内容也只会恢复为待审核，需重新走原审核流程，不会直接公开。
          </p>
          <div class="dialog-actions">
            <RouterLink to="/appeals/mine" class="cy-btn-solid" @click="close">查看我的申诉</RouterLink>
            <button type="button" class="cy-btn" @click="close">关闭</button>
          </div>
        </template>

        <form v-else @submit.prevent="submit">
          <p class="eyebrow">内容审核申诉</p>
          <h2 id="appeal-title">为{{ targetTitle ? `「${targetTitle}」` : '该内容' }}提交申诉</h2>
          <p class="appeal-note">
            只能对被驳回且属于自己的作品、课程或档案申诉。请说明驳回结论需要复核的依据；同一内容存在待处理申诉时不能重复提交。
          </p>

          <label for="appeal-reason">申诉理由 <span aria-hidden="true">*</span></label>
          <textarea
            id="appeal-reason"
            ref="reasonRef"
            v-model="reason"
            rows="7"
            maxlength="2000"
            required
            :disabled="submitting"
            placeholder="请结合原审核意见，说明需要复核的具体事实与依据"
          />
          <div class="count">{{ reason.length }} / 2000</div>

          <label for="appeal-evidence">证据链接 <span class="optional">（选填，每行一个，最多 10 条）</span></label>
          <textarea
            id="appeal-evidence"
            v-model="evidenceText"
            rows="5"
            :disabled="submitting"
            placeholder="https://example.com/evidence&#10;/uploads/evidence.png"
            spellcheck="false"
          />
          <div class="count" :class="{ warning: evidenceLines.length > 10 }">
            已填写 {{ evidenceLines.length }} / 10 条；每条最多 1000 个字符
          </div>
          <p class="field-help">支持 HTTP(S) 地址或站内绝对路径。出于安全考虑，不支持其他协议、带用户信息的地址及以 // 开头的路径。</p>

          <p v-if="error" class="error" role="alert">{{ error }}</p>
          <div class="dialog-actions">
            <button type="button" class="cy-btn" :disabled="submitting" @click="close">取消</button>
            <button type="submit" class="cy-btn-solid" :disabled="submitting">
              {{ submitting ? '提交中…' : '提交申诉' }}
            </button>
          </div>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.appeal-mask { position: fixed; inset: 0; z-index: var(--z-overlay); display: grid; place-items: center; padding: 20px; background: rgba(38,34,28,.42); backdrop-filter: blur(3px); }
.appeal-dialog { width: min(600px,100%); max-height: calc(100vh - 40px); max-height: calc(100dvh - 40px); overflow-y: auto; padding: 26px; }
.eyebrow { margin: 0 0 7px; color: var(--cinnabar); font-size: 12px; letter-spacing: .14em; }
h2 { margin: 0 0 12px; font-family: var(--serif); font-size: 23px; line-height: 1.5; overflow-wrap: anywhere; }
.appeal-note,.success-copy,.field-help { color: var(--dai-soft); font-size: 13px; line-height: 1.8; }
label { display: block; margin-top: 16px; color: var(--ink-2); font-size: 13px; }
.optional { color: var(--dai-soft); font-size: 12px; }
textarea { box-sizing: border-box; width: 100%; margin-top: 7px; padding: 10px 12px; border: 1px solid var(--line); border-radius: 0; background: var(--paper); color: var(--ink); font: inherit; line-height: 1.65; resize: vertical; }
textarea:focus { border-color: var(--dai); outline: 1px solid var(--dai); }
textarea:disabled { opacity: .65; }
.count { margin-top: 4px; color: var(--dai-soft); font-size: 11px; text-align: right; }
.count.warning,.error { color: var(--cinnabar); }
.field-help { margin: 6px 0 0; font-size: 12px; }
.error { font-size: 13px; line-height: 1.7; }
.dialog-actions { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 10px; margin-top: 22px; }
.dialog-actions button { cursor: pointer; }
button:disabled { opacity: .5; cursor: not-allowed; }
@media(max-width:560px){.appeal-mask{padding:10px}.appeal-dialog{max-height:calc(100vh - 20px);max-height:calc(100dvh - 20px);padding:20px 17px}h2{font-size:21px}.dialog-actions>*{flex:1;text-align:center}}
</style>
