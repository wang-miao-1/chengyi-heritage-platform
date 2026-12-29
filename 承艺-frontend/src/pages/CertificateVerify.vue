<script setup lang="ts">
import axios from 'axios'
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import PageHero from '@/components/PageHero.vue'
import { verifyCertificate, type CertificateVerification } from '@/api/learning'

const route = useRoute()
const verification = ref<CertificateVerification | null>(null)
const loading = ref(true)
const errorMsg = ref('')
let requestSequence = 0
const certificateNo = computed(() => {
  const value = route.params.certificateNo
  return (Array.isArray(value) ? value[0] : value ?? '').trim()
})

function errorText(error: unknown) {
  return axios.isAxiosError(error)
    ? error.response?.data?.message ?? '证书验证请求失败，请稍后重试'
    : '证书验证请求失败，请稍后重试'
}

async function load() {
  const sequence = ++requestSequence
  verification.value = null
  errorMsg.value = ''
  if (!certificateNo.value) {
    loading.value = false
    errorMsg.value = '链接中缺少证书编号，请核对公开验证链接。'
    return
  }
  loading.value = true
  try {
    const result = await verifyCertificate(certificateNo.value)
    if (sequence === requestSequence) verification.value = result
  } catch (error) {
    if (sequence === requestSequence) errorMsg.value = errorText(error)
  } finally {
    if (sequence === requestSequence) loading.value = false
  }
}

function formatIssuedDate(value: string | null) {
  if (!value) return '—'
  const [year, month, day] = value.split('-')
  return `${year} 年 ${Number(month)} 月 ${Number(day)} 日`
}

watch(certificateNo, () => void load(), { immediate: true })
</script>

<template>
  <div class="verify-page">
    <PageHero
      eyebrow="公开核验 / CERTIFICATE"
      title="结业证书验证"
      description="通过承艺服务端公开接口核对证书编号与签发记录，验证结果不依赖页面展示内容。"
    />

    <main class="cy-container verify-body">
      <section v-if="loading" class="verification-card loading-card" aria-busy="true">
        <div class="cy-skeleton loading-seal" />
        <div class="loading-lines"><div class="cy-skeleton" /><div class="cy-skeleton" /><div class="cy-skeleton" /></div>
        <p>正在向平台核验证书编号…</p>
      </section>

      <section v-else-if="errorMsg" class="verification-card error-card" role="alert">
        <span class="status-symbol" aria-hidden="true">!</span>
        <p class="eyebrow">验证请求未完成</p>
        <h1>暂时无法核验</h1>
        <p>{{ errorMsg }}</p>
        <div class="certificate-number"><span>待验证编号</span><strong>{{ certificateNo || '未提供' }}</strong></div>
        <div class="actions"><button type="button" @click="load">重新验证</button><RouterLink to="/courses">返回课程学习</RouterLink></div>
      </section>

      <section v-else-if="verification" class="verification-card" :class="verification.valid ? 'is-valid' : 'is-invalid'">
        <header class="result-head">
          <span class="status-symbol" aria-hidden="true">{{ verification.valid ? '✓' : '×' }}</span>
          <div>
            <p class="eyebrow">平台验证结果</p>
            <h1>{{ verification.valid ? '证书验证有效' : '证书未通过验证' }}</h1>
          </div>
          <span class="status-label">{{ verification.valid ? '有效' : '无效' }}</span>
        </header>

        <p class="result-description">
          {{ verification.valid
            ? '该证书编号与平台签发的课程结业记录一致，以下为可公开的证书信息。'
            : '该编号未查询到有效结业记录，可能不存在或已失效，请核对完整编号。' }}
        </p>

        <dl class="certificate-details">
          <div class="full-row"><dt>证书编号</dt><dd>{{ verification.certificateNo }}</dd></div>
          <template v-if="verification.valid">
            <div><dt>结业课程</dt><dd>{{ verification.courseTitle || '—' }}</dd></div>
            <div><dt>学习者（脱敏）</dt><dd>{{ verification.learnerName || '—' }}</dd></div>
            <div><dt>签发日期</dt><dd><time :datetime="verification.issuedDate || undefined">{{ formatIssuedDate(verification.issuedDate) }}</time></dd></div>
            <div><dt>证书状态</dt><dd>有效</dd></div>
          </template>
        </dl>

        <footer class="verification-footer">
          <p>本页仅展示公开验证接口返回的字段，不展示手机号等个人敏感信息。</p>
          <div class="actions">
            <button type="button" @click="load">重新核验</button>
            <RouterLink to="/courses">浏览承艺课程 <span aria-hidden="true">→</span></RouterLink>
          </div>
        </footer>
      </section>
    </main>
  </div>
</template>

<style scoped>
.verify-body {
  display: grid;
  min-height: 520px;
  place-items: center;
  padding-block: clamp(48px, 7vw, 88px) clamp(64px, 8vw, 104px);
}

.verification-card {
  position: relative;
  width: min(780px, 100%);
  padding: clamp(28px, 5vw, 52px);
  border: 1px solid var(--hair);
  background: rgba(252, 250, 245, 0.7);
  box-shadow: var(--shadow-soft);
}

.verification-card::before,
.verification-card::after {
  position: absolute;
  width: 22px;
  height: 22px;
  border-color: var(--gold);
  content: '';
  opacity: 0.55;
  pointer-events: none;
}

.verification-card::before {
  top: 10px;
  left: 10px;
  border-top: 1px solid;
  border-left: 1px solid;
}

.verification-card::after {
  right: 10px;
  bottom: 10px;
  border-right: 1px solid;
  border-bottom: 1px solid;
}

.result-head {
  display: grid;
  grid-template-columns: 58px minmax(0, 1fr) auto;
  gap: 18px;
  align-items: center;
  padding-bottom: 24px;
  border-bottom: 1px solid var(--hair);
}

.status-symbol {
  display: grid;
  width: 52px;
  height: 52px;
  place-items: center;
  border: 1px solid currentColor;
  border-radius: 50%;
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 26px;
}

.is-valid .status-symbol {
  color: #52745c;
}

.eyebrow {
  margin: 0 0 7px;
  color: var(--gold-deep);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.22em;
}

h1 {
  margin: 0;
  font-family: var(--serif);
  font-size: clamp(25px, 4vw, 34px);
  font-weight: 600;
  line-height: 1.25;
}

.status-label {
  padding: 3px 9px;
  border: 1px solid currentColor;
  color: var(--cinnabar);
  font-size: 10px;
  letter-spacing: 0.14em;
}

.is-valid .status-label {
  color: #52745c;
}

.result-description {
  margin: 24px 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.9;
}

.certificate-details {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin: 0;
  border-top: 1px solid var(--hair);
  border-left: 1px solid var(--hair);
}

.certificate-details > div {
  min-width: 0;
  padding: 18px;
  border-right: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.certificate-details .full-row {
  grid-column: 1 / -1;
}

.certificate-details dt {
  margin-bottom: 7px;
  color: var(--ink-3);
  font-size: 10px;
  letter-spacing: 0.08em;
}

.certificate-details dd {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 16px;
  font-weight: 600;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.certificate-details .full-row dd {
  font-family: var(--sans);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.05em;
}

.verification-footer {
  margin-top: 24px;
}

.verification-footer > p {
  margin: 0 0 20px;
  color: var(--ink-3);
  font-size: 10px;
  line-height: 1.8;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 20px;
}

.actions button,
.actions a {
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.06em;
  cursor: pointer;
}

.actions button:hover,
.actions a:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.error-card {
  text-align: center;
}

.error-card .status-symbol {
  margin: 0 auto 20px;
}

.error-card > p:not(.eyebrow) {
  color: var(--cinnabar);
  font-size: 13px;
}

.error-card .actions {
  justify-content: center;
  margin-top: 24px;
}

.certificate-number {
  display: grid;
  gap: 7px;
  margin-top: 24px;
  padding: 16px;
  border-block: 1px solid var(--hair);
}

.certificate-number span {
  color: var(--ink-3);
  font-size: 10px;
}

.certificate-number strong {
  font-size: 12px;
  overflow-wrap: anywhere;
}

.loading-card {
  text-align: center;
}

.loading-seal {
  width: 58px;
  height: 58px;
  margin: 0 auto 24px;
  border-radius: 50%;
}

.loading-lines {
  display: grid;
  gap: 12px;
}

.loading-lines div {
  height: 18px;
}

.loading-lines div:nth-child(2) {
  width: 80%;
  margin: auto;
}

.loading-lines div:nth-child(3) {
  width: 55%;
  margin: auto;
}

.loading-card p {
  margin: 24px 0 0;
  color: var(--ink-3);
  font-size: 12px;
}

@media (max-width: 600px) {
  .result-head {
    grid-template-columns: 46px minmax(0, 1fr);
    gap: 14px;
  }

  .status-symbol {
    width: 42px;
    height: 42px;
    font-size: 22px;
  }

  .status-label {
    grid-column: 2;
    justify-self: start;
  }

  .certificate-details {
    grid-template-columns: 1fr;
  }

  .certificate-details .full-row {
    grid-column: auto;
  }
}
</style>
