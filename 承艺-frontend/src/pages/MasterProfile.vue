<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { fetchAvailableSlots, fetchMaster, type BookingSlot, type MasterProfile as Profile } from '@/api/master'
import { createBooking } from '@/api/booking'
import { fileThumb } from '@/utils/image'
import { useAuthStore } from '@/stores/auth'
import PageHero from '@/components/PageHero.vue'
import { fetchFollowStats, toggleFollow, type FollowStats } from '@/api/follow'
import { sendMessage } from '@/api/message'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const profile = ref<Profile>()
const slots = ref<BookingSlot[]>([])
const selectedSlotId = ref<number>()
const remark = ref('')
const loading = ref(true)
const booking = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const followStats = ref<FollowStats | null>(null)
const following = ref(false)
const pmInput = ref('')
const pmOpen = ref(false)
const pmSending = ref(false)
const masterId = computed(() => String(route.params.id))
const selectedSlot = computed(() => slots.value.find(slot => slot.id === selectedSlotId.value))
const heroDesc = computed(() => {
  if (!profile.value) return ''
  return [profile.value.craftType, '认证传承人'].filter(Boolean).join(' · ')
})
const totalChapters = computed(() => profile.value?.courses.reduce((sum, course) => sum + course.chapterCount, 0) ?? 0)
const difficultyNames: Record<string, string> = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '精通' }

async function load() {
  loading.value = true
  errorMsg.value = ''
  try {
    const [master, available] = await Promise.all([fetchMaster(masterId.value), fetchAvailableSlots(masterId.value)])
    profile.value = master
    slots.value = available
    try {
      followStats.value = await fetchFollowStats(Number(masterId.value))
      following.value = followStats.value.isFollowing
    } catch { /* ignore follow stats errors */ }
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    loading.value = false
  }
}

async function onToggleFollow() {
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  try {
    followStats.value = await toggleFollow(Number(masterId.value))
    following.value = followStats.value.isFollowing
  } catch (error) {
    errorMsg.value = resolveError(error)
  }
}

async function onSendMessage() {
  const text = pmInput.value.trim()
  if (!text || pmSending.value) return
  pmSending.value = true
  try {
    await sendMessage(Number(masterId.value), text)
    pmInput.value = ''
    pmOpen.value = false
    successMsg.value = '私信已发送'
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    pmSending.value = false
  }
}

async function book() {
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (!selectedSlotId.value) {
    errorMsg.value = '请选择一个可约时段'
    return
  }
  booking.value = true
  errorMsg.value = ''
  successMsg.value = ''
  try {
    await createBooking({ slotId: selectedSlotId.value, remark: remark.value.trim() || undefined })
    successMsg.value = '预约下单成功，请等待传承人确认'
    selectedSlotId.value = undefined
    remark.value = ''
    slots.value = await fetchAvailableSlots(masterId.value)
  } catch (error) {
    errorMsg.value = resolveError(error)
  } finally {
    booking.value = false
  }
}

function resolveError(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败，请稍后重试'
}

onMounted(load)
</script>

<template>
  <div class="master-page">
    <PageHero
      eyebrow="传承人 / INHERITOR"
      :title="profile?.realName || '传承人'"
      :description="heroDesc"
    >
      <div v-if="profile" class="hero-profile">
        <div class="hero-intro">
          <p v-if="profile.nickname" class="hero-alias">{{ profile.nickname }}</p>
          <p class="hero-bio">{{ profile.bio || '专注非遗技艺传承与教学。' }}</p>
          <div v-if="followStats" class="follow-row">
            <span class="follow-stat"><strong>{{ followStats.followerCount }}</strong> 粉丝</span>
            <span class="follow-stat"><strong>{{ followStats.followingCount }}</strong> 关注</span>
          </div>
          <div v-if="auth.user?.id !== profile.userId" class="action-row">
            <button :class="['follow-btn', { followed: following }]" @click="onToggleFollow">
              {{ following ? '已关注' : '+ 关注' }}
            </button>
            <button v-if="auth.isLoggedIn" class="pm-btn" @click="pmOpen = !pmOpen">私信</button>
          </div>
          <div v-if="pmOpen" class="pm-box">
            <textarea v-model="pmInput" rows="3" placeholder="给传承人发私信…" />
            <button class="cy-btn-solid" :disabled="pmSending || !pmInput.trim()" @click="onSendMessage">
              {{ pmSending ? '发送中' : '发送' }}
            </button>
          </div>
          <RouterLink v-if="auth.user?.id === profile.userId" to="/master/workbench" class="hero-link">进入工作台 <span aria-hidden="true">→</span></RouterLink>
        </div>
        <div class="hero-figure">
          <div class="portrait">
            <img v-if="profile.avatarUrl" :src="fileThumb(profile.avatarUrl, 240)" :alt="profile.realName" />
            <span v-else>{{ profile.realName.slice(0, 1) }}</span>
          </div>
          <div class="hero-stats" aria-label="传承人数据">
            <div class="stat"><strong>{{ profile.works.length }}</strong><span>公开作品</span></div>
            <div class="stat"><strong>{{ profile.courses.length }}</strong><span>发布课程</span></div>
            <div class="stat"><strong>{{ totalChapters }}</strong><span>课程章节</span></div>
          </div>
        </div>
      </div>
    </PageHero>

    <div class="cy-container profile-body">
      <div v-if="loading" class="state">正在加载传承人主页…</div>
      <div v-else-if="!profile" class="state error-state">{{ errorMsg || '传承人不存在' }}</div>
      <div v-else class="profile-layout">
        <div class="main-content">
          <section class="content-section">
            <div class="section-title"><h2>代表作</h2><span>{{ profile.works.length }} 件公开作品</span></div>
            <div v-if="!profile.works.length" class="empty">暂无公开作品</div>
            <div v-else class="work-grid">
              <RouterLink v-for="work in profile.works" :key="work.id" :to="`/gallery/${work.id}`" class="work-card">
                <span class="work-cover"><img :src="fileThumb(work.imageUrl, 480)" :alt="work.title" loading="lazy" decoding="async" /></span>
                <strong>{{ work.title }}</strong>
              </RouterLink>
            </div>
          </section>
          <section class="content-section">
            <div class="section-title"><h2>课程</h2><span>仅展示已发布课程</span></div>
            <div v-if="!profile.courses.length" class="empty">暂无已发布课程</div>
            <div v-else class="course-list">
              <RouterLink v-for="course in profile.courses" :key="course.id" :to="`/courses/${course.id}`">
                <div><span>{{ course.craftType }} · {{ difficultyNames[course.difficulty] || course.difficulty }}</span><h3>{{ course.title }}</h3><p>{{ course.intro }}</p></div>
                <strong>{{ course.chapterCount }} 章节 →</strong>
              </RouterLink>
            </div>
          </section>
        </div>

        <aside class="booking-panel">
          <h2>预约交流</h2>
          <p class="panel-intro">选择传承人开放的真实时段，下单后等待确认。</p>
          <div v-if="!slots.length" class="empty">当前暂无可约时段</div>
          <div v-else class="slot-options">
            <label v-for="slot in slots" :key="slot.id" :class="{ selected: selectedSlotId === slot.id }">
              <input v-model="selectedSlotId" type="radio" :value="slot.id" />
              <span><strong>{{ slot.slotDate }}</strong>{{ slot.startTime.slice(0, 5) }}–{{ slot.endTime.slice(0, 5) }}</span>
              <i>余 {{ slot.remaining }}</i>
            </label>
          </div>
          <textarea v-model="remark" rows="3" maxlength="500" placeholder="预约备注（可选）：想交流的主题、线上或线下需求等" />
          <p v-if="selectedSlot" class="selection">已选：{{ selectedSlot.slotDate }} {{ selectedSlot.startTime.slice(0, 5) }}</p>
          <p v-if="errorMsg" class="message error">{{ errorMsg }}</p>
          <p v-if="successMsg" class="message success">{{ successMsg }}</p>
          <button class="book-btn" :disabled="booking || !slots.length" @click="book">{{ booking ? '下单中…' : !slots.length ? '暂无可约时段' : auth.isLoggedIn ? '提交预约' : '登录后预约' }}</button>
          <RouterLink v-if="auth.isLoggedIn" to="/bookings" class="my-bookings">查看我的预约</RouterLink>
        </aside>
      </div>
    </div>
  </div>
</template>

<style scoped>
.master-page {
  background: transparent;
}

/* 页头：人物为核心，右侧肖像与数据 */
.hero-profile {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: clamp(24px, 3vw, 40px);
  margin-top: clamp(24px, 3vw, 32px);
}

.hero-intro {
  max-width: 540px;
}

.hero-alias {
  margin: 0 0 10px;
  color: var(--cream-dim);
  font-size: 12px;
  letter-spacing: 0.18em;
}

.hero-bio {
  margin: 0;
  color: var(--cream-dim);
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
}

.hero-link {
  display: inline-block;
  margin-top: 18px;
  padding-bottom: 3px;
  border-bottom: 1px solid rgba(248, 243, 231, 0.35);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.12em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.hero-link:hover {
  border-bottom-color: var(--gold);
  color: var(--gold);
}

.follow-row {
  display: flex;
  gap: 20px;
  margin-top: 14px;
}
.follow-stat {
  color: var(--cream-dim);
  font-size: 13px;
}
.follow-stat strong {
  color: var(--gold);
  font-size: 18px;
  margin-right: 4px;
}
.action-row {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}
.follow-btn, .pm-btn {
  padding: 7px 18px;
  border-radius: var(--radius-xs);
  font-size: 13px;
  cursor: pointer;
  transition: all var(--dur) ease;
}
.follow-btn {
  background: var(--cinnabar);
  color: #fff;
  border: 1px solid var(--cinnabar);
}
.follow-btn.followed {
  background: transparent;
  color: var(--cream);
  border-color: rgba(248, 243, 231, 0.4);
}
.pm-btn {
  background: transparent;
  color: var(--cream);
  border: 1px solid rgba(248, 243, 231, 0.4);
}
.pm-btn:hover { border-color: var(--gold); color: var(--gold); }
.pm-box {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.pm-box textarea {
  width: 100%;
  padding: 8px 12px;
  border-radius: 8px;
  border: 1px solid rgba(248, 243, 231, 0.3);
  background: rgba(255, 255, 255, 0.08);
  color: var(--cream);
  font-family: inherit;
  font-size: 13px;
  resize: vertical;
}

.hero-figure {
  display: flex;
  align-items: flex-end;
  gap: clamp(20px, 2.4vw, 32px);
}

.portrait {
  display: grid;
  width: clamp(96px, 9vw, 120px);
  aspect-ratio: 1;
  flex: 0 0 auto;
  place-items: center;
  overflow: hidden;
  border: 1px solid var(--gold);
  border-radius: 50%;
  background: rgba(248, 243, 231, 0.06);
  color: var(--cream);
  font-family: var(--serif);
  font-size: 40px;
}

.portrait img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.hero-stats {
  display: flex;
  gap: clamp(18px, 2vw, 28px);
  padding-bottom: 6px;
}

.hero-stats .stat {
  display: flex;
  min-width: 56px;
  flex-direction: column;
  gap: 5px;
}

.hero-stats strong {
  color: var(--cream);
  font-family: var(--serif);
  font-size: clamp(24px, 2.2vw, 30px);
  font-weight: 600;
  line-height: 1;
}

.hero-stats span {
  color: var(--cream-dim);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.profile-body {
  padding-block: clamp(44px, 5vw, 64px) clamp(64px, 8vw, 96px);
}

.profile-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 330px;
  gap: clamp(24px, 3vw, 40px);
  align-items: start;
}

.content-section {
  margin-bottom: 40px;
}

.section-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--hair);
}

.section-title h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 23px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.section-title span {
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.06em;
}

/* 作品：无边框三列图卡，4/3 封面 */
.work-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(28px, 3vw, 40px) clamp(16px, 2vw, 24px);
}

.work-card {
  display: block;
  color: inherit;
  text-decoration: none;
}

.work-cover {
  display: block;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border-radius: 2px;
  background: var(--bg-deep);
}

.work-cover img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform var(--dur) var(--ease-out);
}

.work-card:hover .work-cover img {
  transform: scale(1.03);
}

.work-card strong {
  display: block;
  padding-top: 12px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  line-height: 1.4;
  transition: color var(--dur) ease;
}

.work-card:hover strong {
  color: var(--cinnabar);
}

.course-list {
  display: flex;
  flex-direction: column;
}

.course-list a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 20px 0;
  border-bottom: 1px solid var(--hair);
  color: inherit;
  text-decoration: none;
}

.course-list span,
.course-list p {
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.course-list span {
  color: var(--gold-deep);
  letter-spacing: 0.06em;
}

.course-list h3 {
  margin: 6px 0;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  transition: color var(--dur) ease;
}

.course-list p {
  margin: 0;
}

.course-list a:hover h3 {
  color: var(--cinnabar);
}

.course-list > a > strong {
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.06em;
  white-space: nowrap;
}

/* 预约面板：sticky hairline，无白卡 */
.booking-panel {
  position: sticky;
  top: calc(var(--header-h) + 24px);
  padding: 22px 0 26px;
  border-top: 1px solid var(--hair);
  border-bottom: 1px solid var(--hair);
}

.booking-panel h2 {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.panel-intro {
  margin: 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.8;
}

.slot-options {
  display: flex;
  max-height: 300px;
  flex-direction: column;
  margin: 18px 0;
  overflow-y: auto;
}

.slot-options label {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 2px;
  border-bottom: 1px solid var(--hair);
  cursor: pointer;
  transition: border-color var(--dur) ease;
}

.slot-options label:first-child {
  border-top: 1px solid var(--hair);
}

.slot-options label:hover {
  border-bottom-color: var(--gold);
}

.slot-options label.selected {
  border-bottom-color: var(--gold);
  box-shadow: inset 2px 0 0 var(--gold);
  padding-left: 10px;
}

.slot-options input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
}

.slot-options label span {
  flex: 1;
  color: var(--ink-3);
  font-size: 12px;
}

.slot-options label strong {
  display: block;
  margin-bottom: 3px;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
}

.slot-options label.selected span,
.slot-options label.selected strong {
  color: var(--gold-deep);
}

.slot-options label i {
  color: var(--gold-deep);
  font-size: 11px;
  font-style: normal;
  letter-spacing: 0.06em;
}

.booking-panel textarea {
  width: 100%;
  min-height: 88px;
  padding: 10px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  box-sizing: border-box;
  color: var(--ink);
  font-size: 13px;
  line-height: 1.7;
  outline-offset: 4px;
  resize: vertical;
  transition: border-color var(--dur) ease;
}

.booking-panel textarea:focus-visible {
  border-bottom-color: var(--gold);
}

.booking-panel .selection {
  margin: 12px 0 0;
  color: var(--gold-deep);
  font-size: 12px;
}

.book-btn {
  width: 100%;
  min-height: 46px;
  margin-top: 16px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  cursor: pointer;
  font-size: 13px;
  letter-spacing: 0.12em;
  transition: background-color var(--dur) ease, border-color var(--dur) ease;
}

.book-btn:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.book-btn:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.my-bookings {
  display: block;
  margin-top: 14px;
  padding-bottom: 3px;
  color: var(--gold-deep);
  font-size: 12px;
  letter-spacing: 0.08em;
  text-align: center;
}

.my-bookings:hover {
  color: var(--cinnabar);
}

.message {
  margin: 12px 0 0;
  padding-left: 12px;
  border-left: 2px solid var(--hair);
  font-size: 12px;
  line-height: 1.7;
}

.error {
  border-left-color: var(--cinnabar);
  color: var(--cinnabar);
}

.success {
  border-left-color: var(--gold);
  color: #567f63;
}

.empty {
  padding: 36px 0;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
  text-align: center;
}

.state {
  display: flex;
  min-height: 260px;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  border-block: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
  text-align: center;
}

.error-state {
  color: var(--cinnabar);
}

@media (max-width: 1024px) {
  .profile-layout {
    grid-template-columns: minmax(0, 1fr) 300px;
  }

  .work-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .profile-layout {
    grid-template-columns: 1fr;
  }

  .booking-panel {
    position: static;
    top: auto;
  }

  .hero-profile {
    align-items: flex-start;
    flex-direction: column;
  }

  .hero-figure {
    width: 100%;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
  }

  .portrait {
    width: 96px;
  }
}

@media (max-width: 640px) {
  .work-grid {
    grid-template-columns: 1fr;
  }

  .hero-figure {
    gap: 18px;
  }

  .hero-stats {
    flex-wrap: wrap;
    gap: 14px 22px;
    padding-bottom: 0;
  }

  .section-title {
    flex-wrap: wrap;
    gap: 6px;
  }

  .course-list a {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }
}
</style>
