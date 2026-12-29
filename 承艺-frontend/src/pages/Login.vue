<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import axios from 'axios'
import { useAuthStore } from '@/stores/auth'
import { fetchDemoAccounts, login, loginWithSms, register, registerWithSms, type DemoAccount } from '@/api/auth'
import { fetchArchives } from '@/api/archive'
import { fetchCraftTypes } from '@/api/category'
import { sendSmsCode } from '@/api/sms'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const mode = ref<'login' | 'register'>('login')
const pending = ref(false)
const message = ref('')
const messageSuccess = ref(false)
const showPassword = ref(false)
const authMethod = ref<'password' | 'sms'>('password')
const countdown = ref(0)
const sendingCode = ref(false)
const showDemos = import.meta.env.DEV
let countdownTimer: ReturnType<typeof setInterval> | undefined

const form = reactive({
  phone: '',
  password: '',
  code: '',
  nickname: '',
})

const submitText = computed(() => {
  if (pending.value) return '处理中…'
  return mode.value === 'login' ? '登录' : '注册并登录'
})

// 表单提交：先做本地校验，再调用真实认证接口
async function handleSubmit() {
  message.value = ''
  messageSuccess.value = false
  if (!/^1\d{10}$/.test(form.phone)) {
    message.value = '请输入 11 位手机号'
    return
  }
  if (authMethod.value === 'password' && form.password.length < 6) {
    message.value = '密码至少 6 位'
    return
  }
  if ((authMethod.value === 'sms' || mode.value === 'register') && !/^\d{6}$/.test(form.code)) {
    message.value = '请输入 6 位短信验证码'
    return
  }

  pending.value = true
  try {
    const result = mode.value === 'login'
      ? authMethod.value === 'password'
        ? await login({ phone: form.phone, password: form.password })
        : await loginWithSms({ phone: form.phone, code: form.code })
      : authMethod.value === 'password'
        ? await register({
            phone: form.phone,
            code: form.code,
            password: form.password,
            nickname: form.nickname || undefined,
          })
        : await registerWithSms({
            phone: form.phone,
            code: form.code,
            nickname: form.nickname || undefined,
          })
    auth.setSession(result.token, result.refreshToken, result.user)
    goAfterLogin()
  } catch (error) {
    message.value = resolveError(error)
  } finally {
    pending.value = false
  }
}

// 优先展示后端返回的中文提示，网络异常时给出通用文案
function resolveError(error: unknown) {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { message?: string } | undefined
    if (data?.message) return data.message
    if (!error.response) return '无法连接服务器，请确认后端已启动'
  }
  return '操作失败，请稍后重试'
}

function goAfterLogin() {
  const requested = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
  const redirect = requested.startsWith('/') && !requested.startsWith('//') ? requested : '/'
  router.push(redirect)
}

function switchMode(next: 'login' | 'register') {
  if (mode.value === next) return
  mode.value = next
  message.value = ''
  messageSuccess.value = false
}

function switchAuthMethod(next: 'password' | 'sms') {
  authMethod.value = next
  message.value = ''
  messageSuccess.value = false
}

async function sendCode() {
  message.value = ''
  messageSuccess.value = false
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    message.value = '请输入正确的 11 位手机号'
    return
  }
  sendingCode.value = true
  try {
    await sendSmsCode(form.phone, mode.value === 'login' ? 'LOGIN' : 'REGISTER')
    message.value = '验证码已发送，5 分钟内有效'
    messageSuccess.value = true
    countdown.value = 60
    if (countdownTimer) clearInterval(countdownTimer)
    countdownTimer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0 && countdownTimer) clearInterval(countdownTimer)
    }, 1000)
  } catch (error) {
    message.value = resolveError(error)
  } finally {
    sendingCode.value = false
  }
}

// 演示账号：答辩现场一键填入，账号清单来自后端 demo 接口，不在前端写死
const demos = ref<DemoAccount[]>([])

async function loadDemos() {
  if (!showDemos) return
  try {
    demos.value = await fetchDemoAccounts()
  } catch {
    demos.value = []
  }
}

function fillDemo(item: DemoAccount) {
  mode.value = 'login'
  authMethod.value = 'password'
  form.phone = item.phone
  form.password = item.password
  message.value = ''
  messageSuccess.value = false
}

// 品牌区数据概览：类目数与馆藏数均取自后台接口，接口不可用时隐藏该行
const archiveStat = ref('')

async function loadArchiveStat() {
  try {
    const [craftTypes, archivePage] = await Promise.all([
      fetchCraftTypes(),
      fetchArchives({ page: 1, size: 1 }),
    ])
    const parts: string[] = []
    if (craftTypes.length) parts.push(`${craftTypes.length} 类`)
    if (archivePage.total) parts.push(`${archivePage.total} 项馆藏`)
    archiveStat.value = parts.join(' · ')
  } catch {
    archiveStat.value = ''
  }
}

onMounted(() => {
  void loadDemos()
  void loadArchiveStat()
})

onUnmounted(() => {
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<template>
  <div class="login">
    <!-- 左：深墨品牌区，颗粒与金色眉题延续站内编辑风 -->
    <aside class="brand cy-grain">
      <span class="brand-glow" aria-hidden="true" />

      <div class="brand-inner">
        <p class="eyebrow">登录 / SIGN IN</p>
        <h1>让每一次练习，<br />都被认真回应</h1>
        <p class="brand-desc">
          非遗档案、学习练习与 AI 点评放在同一条路径上：上传一张作品，
          得到可执行的改进建议，再由传承人校准。
        </p>

        <ol class="points">
          <li>
            <span class="no">01</span>
            <div>
              <strong>非遗档案</strong>
              <em>{{ archiveStat || '传统技艺 · 数字馆藏' }}</em>
            </div>
          </li>
          <li>
            <span class="no">02</span>
            <div>
              <strong>AI 四维点评</strong>
              <em>构图 / 线条 / 工艺 / 完成度</em>
            </div>
          </li>
          <li>
            <span class="no">03</span>
            <div>
              <strong>传承人校准</strong>
              <em>终审通过后进入数字展厅</em>
            </div>
          </li>
        </ol>
      </div>

      <p class="brand-foot">承艺 · 非遗数字传承平台</p>
    </aside>

    <!-- 右：纸面表单区 -->
    <section class="form-side">
      <div class="form-inner">
        <header class="form-head">
          <p class="form-eyebrow">{{ mode === 'login' ? 'MEMBER ACCESS' : 'NEW MEMBER' }}</p>
          <h2>{{ mode === 'login' ? '欢迎回来' : '创建账号' }}</h2>
          <p class="sub">
            {{ mode === 'login' ? '登录后保存作品、查看 AI 点评记录' : '注册后即可上传作品并获得四维点评' }}
          </p>
        </header>

        <div class="tabs" role="tablist" aria-label="认证方式">
          <button
            type="button"
            role="tab"
            :aria-selected="authMethod === 'password'"
            :class="{ active: authMethod === 'password' }"
            @click="switchAuthMethod('password')"
          >密码{{ mode === 'login' ? '登录' : '注册' }}</button>
          <button
            type="button"
            role="tab"
            :aria-selected="authMethod === 'sms'"
            :class="{ active: authMethod === 'sms' }"
            @click="switchAuthMethod('sms')"
          >验证码{{ mode === 'login' ? '登录' : '注册' }}</button>
        </div>

        <form @submit.prevent="handleSubmit">
          <div class="field">
            <label for="phone">手机号</label>
            <input
              id="phone"
              v-model.trim="form.phone"
              inputmode="numeric"
              maxlength="11"
              autocomplete="username"
              placeholder="11 位手机号"
            />
          </div>

          <div v-if="mode === 'register'" class="field">
            <label for="nickname">昵称</label>
            <input
              id="nickname"
              v-model.trim="form.nickname"
              maxlength="20"
              autocomplete="nickname"
              placeholder="怎么称呼你（可留空）"
            />
          </div>

          <div v-if="authMethod === 'password'" class="field">
            <div class="label-row">
              <label for="password">密码</label>
              <button
                v-if="mode === 'login'"
                type="button"
                class="text-btn"
                @click="switchAuthMethod('sms')"
              >忘记密码</button>
            </div>
            <div class="with-action">
              <input
                id="password"
                v-model="form.password"
                :type="showPassword ? 'text' : 'password'"
                :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
                placeholder="至少 6 位"
              />
              <button type="button" class="peek text-btn" @click="showPassword = !showPassword">
                {{ showPassword ? '隐藏' : '显示' }}
              </button>
            </div>
          </div>

          <div v-if="authMethod === 'sms' || mode === 'register'" class="field">
            <label for="code">短信验证码</label>
            <div class="with-action code-input">
              <input
                id="code"
                v-model.trim="form.code"
                inputmode="numeric"
                maxlength="6"
                autocomplete="one-time-code"
                placeholder="6 位验证码"
              />
              <button
                type="button"
                class="send-code text-btn"
                :disabled="sendingCode || countdown > 0"
                @click="sendCode"
              >
                {{ sendingCode ? '发送中…' : countdown > 0 ? `${countdown}s 后重发` : '发送验证码' }}
              </button>
            </div>
          </div>

          <p v-if="message" class="message" :class="{ success: messageSuccess }" role="status">{{ message }}</p>

          <button class="submit" type="submit" :disabled="pending">
            <span v-if="pending" class="spinner" aria-hidden="true" />
            {{ submitText }}
          </button>

          <p class="switch">
            {{ mode === 'login' ? '还没有账号？' : '已经有账号了？' }}
            <button type="button" class="text-btn accent" @click="switchMode(mode === 'login' ? 'register' : 'login')">
              {{ mode === 'login' ? '立即注册' : '返回登录' }}
            </button>
          </p>
        </form>

        <div v-if="showDemos && demos.length" class="demo">
          <p class="demo-title">演示账号 · 点击填入</p>
          <div class="chips">
            <button
              v-for="item in demos"
              :key="item.phone"
              type="button"
              class="chip"
              @click="fillDemo(item)"
            >
              <strong>{{ item.label }}</strong>
              <span>{{ item.phone }}</span>
            </button>
          </div>
        </div>

        <button v-if="auth.isLoggedIn" type="button" class="text-btn continue" @click="goAfterLogin">
          当前已登录，直接继续 →
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.login {
  display: grid;
  min-height: calc(100vh - var(--header-h));
  flex: 1;
  grid-template-columns: 46fr 54fr;
}

/* ---------- 左：品牌区 ---------- */
.brand {
  position: relative;
  display: flex;
  overflow: hidden;
  flex-direction: column;
  justify-content: center;
  padding: clamp(48px, 6vw, 84px) clamp(32px, 5vw, 72px);
  background: var(--ink-deep);
  color: var(--cream);
}

.brand::before {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(80% 60% at 88% 0%, rgba(176, 141, 87, 0.18), transparent 62%),
    radial-gradient(70% 60% at 0% 100%, rgba(166, 75, 60, 0.12), transparent 70%);
  content: '';
  pointer-events: none;
}

.brand-glow {
  position: absolute;
  top: -120px;
  right: -120px;
  width: 320px;
  height: 320px;
  border: 1px solid rgba(248, 243, 231, 0.08);
  border-radius: 50%;
  box-shadow: 0 0 0 34px rgba(248, 243, 231, 0.025);
  pointer-events: none;
}

.brand-inner {
  position: relative;
  z-index: 2;
  max-width: 440px;
  animation: brand-in 0.5s var(--ease-out) backwards;
}

.eyebrow {
  margin: 0 0 24px;
  color: var(--gold);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.3em;
}

.brand h1 {
  margin: 0 0 24px;
  font-family: var(--serif);
  font-size: clamp(28px, 3.1vw, 44px);
  font-weight: 600;
  line-height: 1.38;
  letter-spacing: 0.02em;
}

.brand-desc {
  margin: 0 0 clamp(28px, 4vw, 44px);
  color: var(--cream-dim);
  font-size: 13.5px;
  line-height: 2;
}

.points {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid rgba(248, 243, 231, 0.14);
}

.points li {
  display: flex;
  gap: 18px;
  align-items: baseline;
  padding: 14px 0;
  border-bottom: 1px solid rgba(248, 243, 231, 0.1);
}

.points .no {
  color: var(--gold);
  font-family: "Cormorant Garamond", var(--serif);
  font-size: 12px;
  letter-spacing: 0.2em;
}

.points strong {
  display: block;
  margin-bottom: 4px;
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.06em;
}

.points em {
  color: rgba(248, 243, 231, 0.5);
  font-size: 11.5px;
  font-style: normal;
  letter-spacing: 0.08em;
}

.brand-foot {
  position: absolute;
  bottom: clamp(28px, 3vw, 40px);
  left: clamp(32px, 5vw, 72px);
  margin: 0;
  color: rgba(248, 243, 231, 0.4);
  font-size: 11px;
  letter-spacing: 0.2em;
}

@keyframes brand-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ---------- 右：表单区 ---------- */
.form-side {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: clamp(40px, 6vw, 72px) clamp(24px, 5vw, 64px);
  border-left: 1px solid var(--hair);
  background: var(--paper);
}

.form-inner {
  width: 100%;
  max-width: 420px;
  animation: form-in 0.5s 0.06s var(--ease-out) backwards;
}

@keyframes form-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.form-eyebrow {
  margin: 0 0 12px;
  color: var(--gold-deep);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.28em;
}

.form-head h2 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: clamp(26px, 2.4vw, 30px);
  font-weight: 600;
  letter-spacing: 0.04em;
}

.sub {
  margin: 0 0 30px;
  color: var(--ink-3);
  font-size: 12.5px;
}

/* 文字标签 + 金色下划线 */
.tabs {
  display: flex;
  gap: 30px;
  margin-bottom: 28px;
  border-bottom: 1px solid var(--hair);
}

.tabs button {
  position: relative;
  padding: 0 0 12px;
  border: 0;
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 13px;
  letter-spacing: 0.08em;
}

.tabs button::after {
  position: absolute;
  right: 0;
  bottom: -1px;
  left: 0;
  height: 1px;
  background: var(--gold);
  content: '';
  transform: scaleX(0);
  transform-origin: left;
  transition: transform var(--dur) var(--ease-out);
}

.tabs button:hover {
  color: var(--ink);
}

.tabs button.active {
  color: var(--ink);
}

.tabs button.active::after {
  transform: scaleX(1);
}

.field {
  margin-bottom: 20px;
}

.field label,
.label-row label {
  display: block;
  margin-bottom: 7px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.label-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 7px;
}

.label-row label {
  margin-bottom: 0;
}

.field input {
  width: 100%;
  height: 42px;
  padding: 0 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 14px;
  transition: border-color var(--dur) ease;
}

.field input::placeholder {
  color: rgba(38, 34, 28, 0.3);
}

.field input:focus-visible {
  border-bottom-color: var(--gold);
  outline-offset: 4px;
}

.with-action {
  position: relative;
}

.with-action input {
  padding-right: 64px;
}

.code-input input {
  padding-right: 132px;
}

.peek,
.send-code {
  position: absolute;
  right: 0;
  bottom: 0;
  height: 42px;
  padding: 0;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: none;
  font-size: 11px;
  letter-spacing: 0.1em;
  line-height: 1.4;
}

.peek:hover,
.send-code:not(:disabled):hover {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

.send-code {
  color: var(--cinnabar);
}

.text-btn {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: none;
  color: var(--ink-3);
  cursor: pointer;
  font-size: 11.5px;
  letter-spacing: 0.08em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.text-btn:hover {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

.send-code.text-btn {
  color: var(--cinnabar);
}

.text-btn.accent {
  border-bottom-color: rgba(166, 75, 60, 0.35);
  color: var(--cinnabar);
}

.text-btn.accent:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar-deep);
}

.message {
  margin: 0 0 20px;
  padding: 2px 0 2px 12px;
  border-left: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-size: 12.5px;
  line-height: 1.7;
}

.message.success {
  border-left-color: var(--gold-deep);
  color: #4f6f58;
}

.submit {
  display: inline-flex;
  width: 100%;
  height: 48px;
  align-items: center;
  justify-content: center;
  gap: 9px;
  margin-top: 4px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  cursor: pointer;
  font-size: 13px;
  letter-spacing: 0.18em;
}

.submit:not(:disabled):hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.submit:disabled {
  opacity: 0.62;
  cursor: not-allowed;
}

.spinner {
  width: 13px;
  height: 13px;
  border: 2px solid rgba(248, 243, 231, 0.4);
  border-top-color: var(--cream);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.switch {
  margin: 18px 0 0;
  color: var(--ink-3);
  font-size: 12.5px;
  text-align: center;
}

/* 演示账号：hairline 小块，无彩色卡片 */
.demo {
  margin-top: 30px;
  padding-top: 22px;
  border-top: 1px solid var(--hair);
}

.demo-title {
  margin: 0 0 12px;
  color: var(--ink-3);
  font-size: 10.5px;
  letter-spacing: 0.18em;
}

.chips {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.chip {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 12px;
  border: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  cursor: pointer;
  text-align: left;
  transition: border-color var(--dur) ease, color var(--dur) ease;
}

.chip:hover {
  border-color: var(--gold);
}

.chip strong {
  color: var(--ink);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.06em;
}

.chip span {
  color: var(--ink-3);
  font-size: 10.5px;
  letter-spacing: 0.04em;
}

.continue {
  display: block;
  margin: 20px auto 0;
}

@media (max-width: 900px) {
  .brand {
    padding: 44px 32px;
  }

  .brand h1 {
    font-size: 26px;
  }

  .brand-desc {
    font-size: 12.5px;
  }
}

@media (max-width: 640px) {
  .login {
    min-height: 0;
    grid-template-columns: 1fr;
  }

  .brand {
    min-height: 200px;
    justify-content: center;
    padding: 28px 24px;
  }

  .brand-inner {
    max-width: none;
  }

  .eyebrow {
    margin-bottom: 14px;
  }

  .brand h1 {
    margin: 0;
    font-size: 25px;
    line-height: 1.45;
  }

  .brand-desc,
  .points,
  .brand-foot,
  .brand-glow {
    display: none;
  }

  .form-side {
    align-items: flex-start;
    padding: 36px 24px 48px;
    border-top: 1px solid var(--hair);
    border-left: 0;
  }

  .form-inner {
    max-width: 420px;
    margin: 0 auto;
  }

  .chips {
    grid-template-columns: 1fr;
  }

  .chip {
    flex-direction: row;
    align-items: baseline;
    justify-content: space-between;
    gap: 10px;
  }
}
</style>
