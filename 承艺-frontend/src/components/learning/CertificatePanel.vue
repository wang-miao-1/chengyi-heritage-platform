<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  fetchCertificates,
  issueCertificate,
  type CourseCertificate,
} from '@/api/learning'

const props = defineProps<{ courseId: number; courseTitle: string }>()
const certificates = ref<CourseCertificate[]>([])
const loading = ref(true)
const issuing = ref(false)
const loadError = ref('')
const actionError = ref('')
const successMsg = ref('')
const currentCertificate = computed(() => certificates.value.find((item) => item.courseId === props.courseId))

function errorText(error: unknown, fallback: string) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? fallback : fallback
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    certificates.value = await fetchCertificates()
  } catch (error) {
    loadError.value = errorText(error, '证书列表加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

async function issue() {
  if (issuing.value) return
  issuing.value = true
  actionError.value = ''
  successMsg.value = ''
  try {
    const certificate = await issueCertificate(props.courseId)
    certificates.value = [
      certificate,
      ...certificates.value.filter((item) => item.certificateNo !== certificate.certificateNo),
    ]
    successMsg.value = `《${certificate.courseTitle}》结业证书已由系统签发。`
  } catch (error) {
    actionError.value = errorText(error, '证书签发失败，请稍后重试')
  } finally {
    issuing.value = false
  }
}

function verificationPath(certificateNo: string) {
  return `/certificates/verify/${encodeURIComponent(certificateNo)}`
}

function formatIssuedAt(value: string) {
  const [date, time] = value.split('T')
  return `${date}${time ? ` ${time.slice(0, 5)}` : ''}`
}

watch(() => props.courseId, () => {
  actionError.value = ''
  successMsg.value = ''
})
onMounted(() => void load())
</script>

<template>
  <section class="certificate-panel" aria-labelledby="certificate-title">
    <header class="panel-head">
      <div>
        <p class="eyebrow">结业 / CERTIFICATE</p>
        <h2 id="certificate-title">课程结业证书</h2>
      </div>
      <span class="seal" aria-hidden="true">承艺</span>
    </header>
    <p class="intro">完成本课程全部已发布章节后，可由系统签发带唯一编号的结业证书。是否满足条件以服务端校验为准。</p>

    <div class="issue-row">
      <div>
        <strong>{{ courseTitle }}</strong>
        <span v-if="currentCertificate">本课程证书已签发，可通过下方编号公开验证。</span>
        <span v-else>证书由服务端生成，不能手动填写编号或伪造。</span>
      </div>
      <button type="button" :disabled="issuing || Boolean(currentCertificate)" @click="issue">
        {{ issuing ? '正在核验并签发…' : currentCertificate ? '本课程已签发' : '签发本课程结业证书' }}
      </button>
    </div>
    <p v-if="successMsg" class="success" role="status">{{ successMsg }}</p>
    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>

    <div class="certificate-list">
      <h3>我的结业证书 <small>{{ certificates.length }} 张</small></h3>
      <div v-if="loading" class="state" aria-busy="true">证书加载中…</div>
      <div v-else-if="loadError" class="error list-error" role="alert">
        <span>{{ loadError }}</span>
        <button type="button" @click="load">重新加载</button>
      </div>
      <div v-else-if="!certificates.length" class="state empty">
        暂未取得结业证书。完成课程全部章节后，再申请签发。
      </div>
      <article v-for="certificate in certificates" v-else :key="certificate.certificateNo" class="certificate-item">
        <div class="certificate-main">
          <div class="certificate-title-row">
            <h4>{{ certificate.courseTitle }}</h4>
            <span :class="certificate.valid ? 'valid' : 'invalid'">{{ certificate.valid ? '有效' : '无效' }}</span>
          </div>
          <dl>
            <div><dt>证书编号</dt><dd>{{ certificate.certificateNo }}</dd></div>
            <div><dt>学习者</dt><dd>{{ certificate.learnerName }}</dd></div>
            <div><dt>签发时间</dt><dd><time :datetime="certificate.issuedAt">{{ formatIssuedAt(certificate.issuedAt) }}</time></dd></div>
          </dl>
        </div>
        <RouterLink class="verify-link" :to="verificationPath(certificate.certificateNo)" target="_blank" rel="noopener">
          公开验证 <span aria-hidden="true">↗</span>
        </RouterLink>
      </article>
    </div>
  </section>
</template>

<style scoped>
.certificate-panel {
  padding-top: clamp(28px, 4vw, 40px);
  border-top: 1px solid var(--hair);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.eyebrow {
  margin: 0 0 7px;
  color: var(--gold-deep);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.22em;
}

h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(22px, 2.4vw, 27px);
  font-weight: 600;
}

.seal {
  display: grid;
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  place-items: center;
  border: 1px solid var(--cinnabar);
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 13px;
  letter-spacing: 0.08em;
  transform: rotate(-4deg);
}

.intro {
  max-width: 68ch;
  margin: 12px 0 24px;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.85;
}

.issue-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 18px 0;
  border-block: 1px solid var(--hair);
}

.issue-row > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 5px;
}

.issue-row strong {
  font-family: var(--serif);
  font-size: 17px;
  font-weight: 600;
}

.issue-row span {
  color: var(--ink-3);
  font-size: 11px;
}

.issue-row > button {
  min-height: 40px;
  flex-shrink: 0;
  padding: 0 18px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.06em;
  cursor: pointer;
}

.issue-row > button:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.error,
.success {
  margin: 16px 0 0;
  padding-left: 12px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12px;
  line-height: 1.8;
}

.success {
  border-left-color: #52745c;
  color: #52745c;
}

.certificate-list {
  margin-top: 28px;
}

.certificate-list h3 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: 18px;
  font-weight: 600;
}

.certificate-list h3 small {
  margin-left: 8px;
  color: var(--ink-3);
  font-family: var(--sans);
  font-size: 10px;
  font-weight: 400;
}

.certificate-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 20px 0;
  border-top: 1px solid var(--hair);
}

.certificate-main {
  min-width: 0;
  flex: 1;
}

.certificate-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.certificate-title-row h4 {
  margin: 0;
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
}

.certificate-title-row span {
  padding: 1px 6px;
  border: 1px solid currentColor;
  font-size: 9px;
  letter-spacing: 0.08em;
}

.valid {
  color: #52745c;
}

.invalid {
  color: var(--cinnabar);
}

dl {
  display: grid;
  gap: 5px;
  margin: 12px 0 0;
}

dl > div {
  display: grid;
  grid-template-columns: 66px minmax(0, 1fr);
  gap: 12px;
  font-size: 11px;
}

dt {
  color: var(--ink-3);
}

dd {
  margin: 0;
  overflow-wrap: anywhere;
}

.verify-link {
  flex-shrink: 0;
  padding-bottom: 3px;
  border-bottom: 1px solid var(--hair);
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.verify-link:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.state {
  padding: 26px 0;
  color: var(--ink-3);
  font-size: 12px;
  text-align: center;
}

.empty {
  border-top: 1px solid var(--hair);
}

.list-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.list-error button {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid currentColor;
  background: transparent;
  color: inherit;
  font-size: 11px;
  cursor: pointer;
}

@media (max-width: 640px) {
  .issue-row,
  .certificate-item {
    align-items: flex-start;
    flex-direction: column;
    gap: 14px;
  }

  .issue-row > button {
    width: 100%;
  }
}
</style>
