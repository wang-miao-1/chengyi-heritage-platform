<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import axios from 'axios'
import { createContentReport, type ContentReport, type ReportTargetType } from '@/api/report'
import { useDialog } from '@/composables/useDialog'

const props = defineProps<{ open: boolean; targetType: ReportTargetType; targetId: number; targetTitle?: string }>()
const emit = defineEmits<{ (e: 'close'): void; (e: 'submitted', report: ContentReport): void }>()
const reason = ref('侵权或抄袭')
const description = ref('')
const submitting = ref(false)
const error = ref('')
const submitted = ref(false)
const isOpen = computed(() => props.open)
function close() { if (!submitting.value) emit('close') }
const { containerRef } = useDialog({ open: isOpen, onClose: close })
watch(isOpen, (open) => { if (open) { reason.value = '侵权或抄袭'; description.value = ''; error.value = ''; submitted.value = false } })
async function submit() {
  if (submitting.value || !reason.value.trim()) return
  submitting.value = true
  error.value = ''
  try {
    const report = await createContentReport({ targetType: props.targetType, targetId: props.targetId, reason: reason.value.trim(), description: description.value.trim() || undefined })
    submitted.value = true
    emit('submitted', report)
  } catch (cause) {
    error.value = axios.isAxiosError(cause) ? cause.response?.data?.message || '举报提交失败，请稍后重试' : '举报提交失败，请稍后重试'
  } finally { submitting.value = false }
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="report-mask" @click.self="close">
      <section ref="containerRef" class="cy-card report-dialog" role="dialog" aria-modal="true" aria-labelledby="report-title" tabindex="-1">
        <template v-if="submitted">
          <p class="eyebrow">提交成功</p><h2 id="report-title">举报已受理</h2>
          <p class="success-copy">管理员处理后会通过站内消息反馈。同一内容的待处理举报不能重复提交。</p>
          <div class="dialog-actions"><RouterLink to="/reports/mine" class="cy-btn-solid" @click="close">查看我的举报</RouterLink><button type="button" class="cy-btn" @click="close">关闭</button></div>
        </template>
        <form v-else @submit.prevent="submit">
          <p class="eyebrow">内容治理</p><h2 id="report-title">举报{{ targetTitle ? `「${targetTitle}」` : '该内容' }}</h2>
          <p class="report-note">请如实说明问题。举报仅进入人工处理流程，不会自动隐藏内容。</p>
          <label>举报原因<select v-model="reason" required><option>侵权或抄袭</option><option>虚假或误导信息</option><option>低俗或不适内容</option><option>侵犯个人隐私</option><option>其他问题</option></select></label>
          <label>补充描述<textarea v-model="description" rows="5" maxlength="1000" placeholder="可补充具体位置、问题表现或证明材料说明（选填）" /></label>
          <div class="count">{{ description.length }} / 1000</div>
          <p v-if="error" class="error" role="alert">{{ error }}</p>
          <div class="dialog-actions"><button type="button" class="cy-btn" :disabled="submitting" @click="close">取消</button><button type="submit" class="cy-btn-solid" :disabled="submitting">{{ submitting ? '提交中…' : '提交举报' }}</button></div>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.report-mask { position: fixed; inset: 0; z-index: var(--z-overlay); display: grid; place-items: center; padding: 20px; background: rgba(38,34,28,.42); backdrop-filter: blur(3px); }.report-dialog { width: min(540px,100%); max-height: calc(100vh - 40px); overflow-y: auto; padding: 26px; }.eyebrow { margin: 0 0 7px; color: var(--cinnabar); font-size: 12px; letter-spacing: .14em; }h2 { margin: 0 0 12px; font-family: var(--serif); font-size: 23px; }.report-note,.success-copy { color: var(--dai-soft); font-size: 13px; line-height: 1.8; }label { display: grid; gap: 7px; margin-top: 16px; color: var(--ink-2); font-size: 13px; }select,textarea { box-sizing: border-box; width: 100%; padding: 10px 12px; border: 1px solid var(--line); border-radius: 0; background: var(--paper); color: var(--ink); font: inherit; }textarea { resize: vertical; }select:focus,textarea:focus { border-color: var(--dai); outline: 1px solid var(--dai); }.count { color: var(--dai-soft); font-size: 11px; text-align: right; }.error { color: var(--cinnabar); font-size: 13px; }.dialog-actions { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 10px; margin-top: 22px; }.dialog-actions button { cursor: pointer; }button:disabled { opacity: .5; cursor: not-allowed; }
</style>
