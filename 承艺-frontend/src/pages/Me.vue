<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import axios from 'axios'
import { useAuthStore } from '@/stores/auth'
import { updateProfile } from '@/api/auth'
import { changePassword, deactivateAccount } from '@/api/auth-ext'
import { fetchMyWorks, type Work } from '@/api/work'
import { fetchMyTasks, type AiTask } from '@/api/ai'
import {
  createFavoriteFolder,
  deleteFavoriteFolder,
  fetchFavoriteFolders,
  moveFavoritesToFolder,
  myFavorites,
  myLikes,
  renameFavoriteFolder,
  type FavoriteFolder,
  type FavoriteItem,
  type InteractionItem,
} from '@/api/interaction'
import { fetchMyPosts, type ContentPost } from '@/api/admin-content'
import { fetchLearningDashboard, type LearningDashboard } from '@/api/learning'
import { cancelBooking, fetchMyBookings, type Booking } from '@/api/booking'
import { fileThumb } from '@/utils/image'
import { useDialog } from '@/composables/useDialog'
import { confirmDialog } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import PageHero from '@/components/PageHero.vue'
import AppealDialog from '@/components/AppealDialog.vue'

const auth = useAuthStore()
const router = useRouter()
const { toast } = useToast()
type Tab = 'learning' | 'works' | 'posts' | 'bookings' | 'interactions' | 'tasks'
type ModuleKey = Tab
type InteractionView = 'combined' | 'folders'

const tab = ref<Tab>('learning')
const loading = ref(true)
const works = ref<Work[]>([])
const workTotal = ref(0)
const scoredWorkCount = computed(() => works.value.filter((work) => work.aiScore != null).length)
const approvedWorkCount = computed(() => works.value.filter((work) => work.status === 'APPROVED').length)
const posts = ref<ContentPost[]>([])
const postTotal = ref(0)
const tasks = ref<AiTask<unknown>[]>([])
const taskTotal = ref(0)
const favorites = ref<FavoriteItem[]>([])
const likes = ref<InteractionItem[]>([])
const dashboard = ref<LearningDashboard | null>(null)
const bookings = ref<Booking[]>([])
const moduleErrors = ref<Record<ModuleKey, string>>({ learning: '', works: '', posts: '', bookings: '', interactions: '', tasks: '' })
const interactionFilter = ref<'ALL' | 'FAVORITE' | 'LIKE'>('ALL')
const interactionView = ref<InteractionView>('combined')
const folders = ref<FavoriteFolder[]>([])
const activeFolderId = ref<number | null>(null)
const folderFavorites = ref<FavoriteItem[]>([])
const folderLoading = ref(false)
const folderListError = ref('')
const folderContentError = ref('')
const folderError = ref('')
const folderNotice = ref('')
const newFolderName = ref('')
const creatingFolder = ref(false)
const editingFolderId = ref<number | null>(null)
const editingFolderName = ref('')
const renamingFolder = ref(false)
const deletingFolderId = ref<number | null>(null)
const selectedFavoriteIds = ref<Set<number>>(new Set())
const moveTargetId = ref('')
const movingFavorites = ref(false)
const bookingActing = ref<number | null>(null)
// 仅对被驳回且属于自己的作品发起申诉；通过后仍需重新审核
const appealTarget = ref<Work | null>(null)

function openWorkAppeal(work: Work) {
  appealTarget.value = work
}

const editing = ref(false)
const nickname = ref('')
const saving = ref(false)
const message = ref('')
const showPwdModal = ref(false)
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdLoading = ref(false)
const pwdError = ref('')
const pwdSuccess = ref('')
const showDeactivateConfirm = ref(false)
const deactivateLoading = ref(false)

function closePwdDialog() {
  if (pwdLoading.value) return
  showPwdModal.value = false
}

function closeDeactivateDialog() {
  if (deactivateLoading.value) return
  showDeactivateConfirm.value = false
}

const { containerRef: pwdDialogRef } = useDialog({ open: showPwdModal, onClose: closePwdDialog })
const { containerRef: deactivateDialogRef } = useDialog({ open: showDeactivateConfirm, onClose: closeDeactivateDialog })

interface JointInteraction {
  targetType: InteractionItem['targetType']
  targetId: number
  title: string
  imageUrl: string | null
  createdAt: string
  favorited: boolean
  liked: boolean
}

const jointInteractions = computed(() => {
  const map = new Map<string, JointInteraction>()
  const append = (item: InteractionItem, kind: 'favorited' | 'liked') => {
    const key = `${item.targetType}-${item.targetId}`
    const current = map.get(key)
    if (current) {
      current[kind] = true
      if (+new Date(item.createdAt) > +new Date(current.createdAt)) current.createdAt = item.createdAt
      return
    }
    map.set(key, {
      targetType: item.targetType, targetId: item.targetId, title: item.title || '未命名内容',
      imageUrl: item.imageUrl || item.coverUrl, createdAt: item.createdAt,
      favorited: kind === 'favorited', liked: kind === 'liked',
    })
  }
  favorites.value.forEach((item) => append(item, 'favorited'))
  likes.value.forEach((item) => append(item, 'liked'))
  return [...map.values()].sort((a, b) => +new Date(b.createdAt) - +new Date(a.createdAt))
})
const visibleInteractions = computed(() => jointInteractions.value.filter((item) => {
  if (interactionFilter.value === 'FAVORITE') return item.favorited
  if (interactionFilter.value === 'LIKE') return item.liked
  return true
}))
const folderActionBusy = computed(() => creatingFolder.value || renamingFolder.value || deletingFolderId.value !== null || movingFavorites.value)
const activeFolderName = computed(() => folders.value.find((folder) => folder.id === activeFolderId.value)?.name ?? '全部收藏')
const allFavoritesSelected = computed({
  get: () => folderFavorites.value.length > 0 && folderFavorites.value.every((item) => selectedFavoriteIds.value.has(item.id)),
  set: (checked: boolean) => {
    selectedFavoriteIds.value = checked ? new Set(folderFavorites.value.map((item) => item.id)) : new Set()
  },
})
const activeBookings = computed(() => bookings.value.filter((item) => item.status === 'PENDING' || item.status === 'CONFIRMED'))
const roleText = computed(() => ({ ADMIN: '管理员', MASTER: '传承人', LEARNER: '学员' }[auth.user?.role ?? 'LEARNER']))
const statusText: Record<string, string> = {
  DRAFT: '草稿', PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过', PUBLISHED: '已公开', HIDDEN: '已隐藏',
  CONFIRMED: '已确认', COMPLETED: '已完成', CANCELLED: '已取消',
}
const taskStatus: Record<string, string> = { PENDING: '排队中', RUNNING: '处理中', SUCCESS: '已完成', FAILED: '失败', CANCELED: '已取消' }
const targetLabel: Record<string, string> = { WORK: '作品', ARCHIVE: '档案', POST: '动态', COMMENT: '评论', COURSE: '课程' }

function errorText(error: unknown) {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { message?: string } | undefined
    return data?.message || (error.response?.status === 403 ? '当前账号无权查看此内容' : '数据加载失败，请稍后重试')
  }
  return '数据加载失败，请稍后重试'
}

function formatDate(value?: string | null) {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

function interactionPath(item: Pick<InteractionItem, 'targetType' | 'targetId'>) {
  if (item.targetType === 'WORK') return `/gallery/${item.targetId}`
  if (item.targetType === 'ARCHIVE') return `/archives/${item.targetId}`
  if (item.targetType === 'COURSE') return `/courses/${item.targetId}`
  return '/posts'
}

function taskScore(result: unknown) {
  if (result && typeof result === 'object' && 'score' in result) {
    const score = (result as { score?: unknown }).score
    return typeof score === 'number' ? score : null
  }
  return null
}

function progress(completed: number, total: number) {
  return total > 0 ? Math.min(100, Math.round(completed / total * 100)) : 0
}

function startEdit() {
  nickname.value = auth.user?.nickname ?? ''
  editing.value = true
  message.value = ''
}

async function save() {
  const next = nickname.value.trim()
  if (!next) {
    message.value = '昵称不能为空'
    return
  }
  saving.value = true
  try {
    const user = await updateProfile({ nickname: next })
    auth.updateUser(user)
    editing.value = false
    message.value = '资料已更新'
  } catch (error) {
    message.value = errorText(error)
  } finally {
    saving.value = false
  }
}

function openChangePassword() {
  pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  pwdError.value = ''
  pwdSuccess.value = ''
  showPwdModal.value = true
}

async function submitChangePassword() {
  pwdError.value = ''
  pwdSuccess.value = ''
  const { oldPassword, newPassword, confirmPassword } = pwdForm.value
  if (!oldPassword || !newPassword || !confirmPassword) {
    pwdError.value = '请完整填写旧密码、新密码、确认新密码'
    return
  }
  if (newPassword.length < 6) {
    pwdError.value = '新密码至少 6 位'
    return
  }
  if (newPassword !== confirmPassword) {
    pwdError.value = '两次输入的新密码不一致'
    return
  }
  if (oldPassword === newPassword) {
    pwdError.value = '新密码不能与旧密码相同'
    return
  }
  pwdLoading.value = true
  try {
    await changePassword({ oldPassword, newPassword, confirmPassword })
    pwdSuccess.value = '密码修改成功，请使用新密码登录'
    showPwdModal.value = false
    setTimeout(() => {
      auth.logout()
      void router.push('/login')
    }, 1200)
  } catch (error) {
    pwdError.value = errorText(error)
  } finally {
    pwdLoading.value = false
  }
}

function goApplyMaster() {
  void router.push(auth.isLoggedIn ? '/apply-master' : '/login')
}

async function confirmDeactivate() {
  deactivateLoading.value = true
  try {
    await deactivateAccount()
    auth.logout()
    showDeactivateConfirm.value = false
    void router.push('/')
  } catch (error) {
    toast(errorText(error), 'error')
  } finally {
    deactivateLoading.value = false
  }
}

async function loadFolders() {
  folderListError.value = ''
  try {
    folders.value = await fetchFavoriteFolders()
  } catch (error) {
    folderListError.value = errorText(error)
  }
}

async function loadFolderFavorites() {
  if (folderLoading.value) return
  folderLoading.value = true
  folderContentError.value = ''
  selectedFavoriteIds.value = new Set()
  try {
    folderFavorites.value = await myFavorites(undefined, activeFolderId.value ?? undefined)
  } catch (error) {
    folderFavorites.value = []
    folderContentError.value = errorText(error)
  } finally {
    folderLoading.value = false
  }
}

function openInteractionView(view: InteractionView) {
  if (interactionView.value === view) return
  interactionView.value = view
  if (view === 'folders') {
    folderNotice.value = ''
    void loadFolderFavorites()
  }
}

async function selectFolder(folderId: number | null) {
  if (folderLoading.value || folderActionBusy.value || activeFolderId.value === folderId) return
  activeFolderId.value = folderId
  moveTargetId.value = ''
  folderNotice.value = ''
  await loadFolderFavorites()
}

async function submitNewFolder() {
  const name = newFolderName.value.trim()
  if (!name) {
    folderError.value = '请输入收藏夹名称'
    return
  }
  if (folderActionBusy.value) return
  creatingFolder.value = true
  folderError.value = ''
  folderNotice.value = ''
  try {
    const folder = await createFavoriteFolder(name)
    folders.value = [folder, ...folders.value]
    newFolderName.value = ''
    folderNotice.value = `收藏夹“${folder.name}”已创建`
  } catch (error) {
    folderError.value = errorText(error)
  } finally {
    creatingFolder.value = false
  }
}

function startRenameFolder(folder: FavoriteFolder) {
  if (folderActionBusy.value) return
  editingFolderId.value = folder.id
  editingFolderName.value = folder.name
  folderError.value = ''
  folderNotice.value = ''
}

async function submitRenameFolder() {
  const id = editingFolderId.value
  if (id === null || folderActionBusy.value) return
  const name = editingFolderName.value.trim()
  if (!name) {
    folderError.value = '收藏夹名称不能为空'
    return
  }
  const current = folders.value.find((folder) => folder.id === id)
  if (current?.name === name) {
    editingFolderId.value = null
    return
  }
  renamingFolder.value = true
  folderError.value = ''
  try {
    const updated = await renameFavoriteFolder(id, name)
    folders.value = folders.value.map((folder) => folder.id === id ? updated : folder)
    editingFolderId.value = null
    folderNotice.value = `收藏夹已重命名为“${updated.name}”`
  } catch (error) {
    folderError.value = errorText(error)
  } finally {
    renamingFolder.value = false
  }
}

async function removeFolder(folder: FavoriteFolder) {
  if (folderActionBusy.value) return
  deletingFolderId.value = folder.id
  folderError.value = ''
  folderNotice.value = ''
  try {
    const confirmed = await confirmDialog({
      title: '删除收藏夹',
      message: `确认删除收藏夹“${folder.name}”吗？删除收藏夹不会删除收藏，夹内收藏将保留并移出该收藏夹。`,
      confirmText: '删除收藏夹',
      danger: true,
    })
    if (!confirmed) return
    await deleteFavoriteFolder(folder.id)
    folders.value = folders.value.filter((item) => item.id !== folder.id)
    if (moveTargetId.value === String(folder.id)) moveTargetId.value = ''
    if (activeFolderId.value === folder.id) {
      activeFolderId.value = null
      await loadFolderFavorites()
    }
    folderNotice.value = `收藏夹“${folder.name}”已删除，原有收藏均已保留`
  } catch (error) {
    folderError.value = errorText(error)
  } finally {
    deletingFolderId.value = null
  }
}

function toggleFavoriteSelection(id: number) {
  if (movingFavorites.value) return
  const next = new Set(selectedFavoriteIds.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  selectedFavoriteIds.value = next
}

async function moveSelectedFavorites(removeFromFolder: boolean) {
  if (folderActionBusy.value || !selectedFavoriteIds.value.size) return
  const targetId = removeFromFolder ? null : Number(moveTargetId.value)
  if (!removeFromFolder && (!moveTargetId.value || !Number.isInteger(targetId))) {
    folderError.value = '请选择目标收藏夹'
    return
  }
  const targetName = targetId === null ? '' : folders.value.find((folder) => folder.id === targetId)?.name ?? ''
  movingFavorites.value = true
  folderError.value = ''
  folderNotice.value = ''
  try {
    await moveFavoritesToFolder([...selectedFavoriteIds.value], targetId)
    moveTargetId.value = ''
    await loadFolderFavorites()
    folderNotice.value = targetId === null ? '所选收藏已移出收藏夹，收藏记录仍然保留' : `所选收藏已移入“${targetName}”`
  } catch (error) {
    folderError.value = errorText(error)
  } finally {
    movingFavorites.value = false
  }
}

async function load() {
  loading.value = true
  moduleErrors.value = { learning: '', works: '', posts: '', bookings: '', interactions: '', tasks: '' }
  folderError.value = ''
  await Promise.all([
    loadFolders(),
    fetchLearningDashboard().then((data) => { dashboard.value = data }).catch((error) => { moduleErrors.value.learning = errorText(error) }),
    fetchMyWorks({ page: 1, size: 50 }).then((data) => { works.value = data.records; workTotal.value = data.total }).catch((error) => { moduleErrors.value.works = errorText(error) }),
    fetchMyPosts({ page: 1, size: 50 }).then((data) => { posts.value = data.records; postTotal.value = data.total }).catch((error) => { moduleErrors.value.posts = errorText(error) }),
    fetchMyTasks<unknown>({ page: 1, size: 50 }).then((data) => { tasks.value = data.records; taskTotal.value = data.total }).catch((error) => { moduleErrors.value.tasks = errorText(error) }),
    Promise.all([myFavorites(), myLikes()]).then(([favoriteData, likeData]) => {
      favorites.value = favoriteData
      likes.value = likeData
    }).catch((error) => { moduleErrors.value.interactions = errorText(error) }),
    fetchMyBookings().then((data) => { bookings.value = data }).catch((error) => { moduleErrors.value.bookings = errorText(error) }),
  ])
  loading.value = false
}

async function removeBooking(item: Booking) {
  if (!(await confirmDialog({ title: '取消预约', message: `确认取消 ${item.slotDate} ${item.startTime} 的预约吗？`, confirmText: '取消预约', danger: false }))) return
  bookingActing.value = item.id
  message.value = ''
  try {
    await cancelBooking(item.id)
    message.value = '预约已取消'
    bookings.value = await fetchMyBookings()
  } catch (error) {
    message.value = errorText(error)
  } finally {
    bookingActing.value = null
  }
}

function logout() {
  auth.logout()
  void router.push('/')
}

onMounted(() => { void load() })
</script>

<template>
  <div class="me-page">
    <PageHero
      eyebrow="账户 / PROFILE"
      title="个人中心"
      description="你的练习、收藏、预约与学习进度，都在这里。"
    >
      <div class="hero-profile">
        <div class="hero-avatar" aria-hidden="true">{{ (auth.user?.nickname ?? '承').slice(0, 1) }}</div>
        <div class="hero-id">
          <strong class="hero-name">{{ auth.user?.nickname ?? '未登录' }}</strong>
          <span class="hero-role">{{ roleText }}<template v-if="auth.user?.phone"> · {{ auth.user.phone }}</template></span>
          <span v-if="auth.user?.points != null" class="hero-points">
            Lv.{{ auth.user.level ?? 1 }} · {{ auth.user.points }} 积分
          </span>
        </div>
      </div>
    </PageHero>

    <div class="cy-container me-body">
      <section class="profile-bar" aria-label="账户资料">
        <div class="profile-meta">
          <template v-if="editing">
            <input v-model="nickname" class="nick-input" maxlength="30" placeholder="输入昵称" />
            <button type="button" class="btn-solid" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</button>
            <button type="button" class="btn-text" :disabled="saving" @click="editing = false">取消</button>
          </template>
          <template v-else>
            <button type="button" class="btn-text" @click="startEdit">编辑资料</button>
            <RouterLink v-if="auth.user" class="btn-text" :to="`/portfolio/${auth.user.id}`">查看公开主页</RouterLink>
            <button type="button" class="btn-text" @click="openChangePassword">修改密码</button>
            <button v-if="auth.user?.role === 'LEARNER'" type="button" class="btn-text" @click="goApplyMaster">申请成为传承人</button>
            <button type="button" class="btn-text" @click="logout">退出登录</button>
            <button type="button" class="btn-text danger" @click="showDeactivateConfirm = true">注销账号</button>
          </template>
        </div>
      </section>

      <nav class="account-shortcuts" aria-label="个人服务入口">
        <RouterLink to="/growth-report" class="account-shortcut growth-shortcut">
          <span><small>个人成长</small><strong>个人成长报告</strong></span><span aria-hidden="true">查看报告 →</span>
        </RouterLink>
        <RouterLink to="/notifications" class="account-shortcut">
          <span><small>消息中心</small><strong>站内消息</strong></span><span aria-hidden="true">查看消息 →</span>
        </RouterLink>
        <RouterLink to="/messages" class="account-shortcut">
          <span><small>私信交流</small><strong>我的私信</strong></span><span aria-hidden="true">查看会话 →</span>
        </RouterLink>
        <RouterLink to="/points" class="account-shortcut">
          <span><small>传承荣誉</small><strong>积分与勋章</strong></span><span aria-hidden="true">查看积分 →</span>
        </RouterLink>
        <RouterLink to="/reports/mine" class="account-shortcut">
          <span><small>反馈记录</small><strong>我的举报</strong></span><span aria-hidden="true">查看进度 →</span>
        </RouterLink>
        <RouterLink to="/learning/plans" class="account-shortcut">
          <span><small>学习目标</small><strong>学习计划</strong></span><span aria-hidden="true">查看周目标 →</span>
        </RouterLink>
        <RouterLink to="/learning/wrong-questions" class="account-shortcut">
          <span><small>练习巩固</small><strong>错题本</strong></span><span aria-hidden="true">重新练习 →</span>
        </RouterLink>
        <RouterLink to="/curations/mine" class="account-shortcut">
          <span><small>公开展示</small><strong>我的策展</strong></span><span aria-hidden="true">管理专题 →</span>
        </RouterLink>
        <RouterLink to="/appeals/mine" class="account-shortcut">
          <span><small>审核反馈</small><strong>我的申诉</strong></span><span aria-hidden="true">查看复审 →</span>
        </RouterLink>
      </nav>

      <section v-if="dashboard || activeBookings.length" class="overview" aria-label="账户概览">
        <button v-if="dashboard" type="button" class="overview-item" @click="tab = 'learning'">
          <span class="stat-label">学习课程</span>
          <strong class="stat-num">{{ dashboard.courseCount }}</strong>
          <small>已完成 {{ dashboard.completedCourseCount }} 门 · {{ dashboard.completedChapterCount }} 章节</small>
        </button>
        <button type="button" class="overview-item" @click="tab = 'works'">
          <span class="stat-label">练习作品</span>
          <strong class="stat-num">{{ workTotal }}</strong>
          <small>已评分 {{ scoredWorkCount }} 件 · 已展出 {{ approvedWorkCount }} 件</small>
        </button>
        <button type="button" class="overview-item" @click="tab = 'bookings'">
          <span class="stat-label">进行中预约</span>
          <strong class="stat-num">{{ activeBookings.length }}</strong>
          <small>查看全部预约与状态</small>
        </button>
      </section>

      <p v-if="message" class="notice" role="status">{{ message }}</p>

      <nav class="tabs" aria-label="个人中心内容">
        <button type="button" :class="{ on: tab === 'learning' }" @click="tab = 'learning'"><strong>学习看板</strong></button>
        <button type="button" :class="{ on: tab === 'works' }" @click="tab = 'works'"><strong>我的作品</strong><span>{{ workTotal }}</span></button>
        <button type="button" :class="{ on: tab === 'posts' }" @click="tab = 'posts'"><strong>我的动态</strong><span>{{ postTotal }}</span></button>
        <button type="button" :class="{ on: tab === 'bookings' }" @click="tab = 'bookings'"><strong>我的预约</strong><span>{{ bookings.length }}</span></button>
        <button type="button" :class="{ on: tab === 'interactions' }" @click="tab = 'interactions'"><strong>收藏与点赞</strong><span>{{ jointInteractions.length }}</span></button>
        <button type="button" :class="{ on: tab === 'tasks' }" @click="tab = 'tasks'"><strong>AI 任务</strong><span>{{ taskTotal }}</span></button>
      </nav>

      <div v-if="loading" class="state">正在汇总个人数据…</div>
      <div v-else-if="moduleErrors[tab]" class="state error-state"><p>{{ moduleErrors[tab] }}</p><button type="button" class="btn-text" @click="load">重新加载</button></div>

      <template v-else-if="tab === 'learning'">
        <div v-if="!dashboard || !dashboard.courses.length" class="state"><p>还没有学习记录。</p><RouterLink to="/courses" class="btn-solid">浏览课程</RouterLink></div>
        <template v-else>
          <div class="learning-stats">
            <div class="stat"><span class="stat-label">在学课程</span><strong class="stat-num">{{ dashboard.courseCount }}</strong></div>
            <div class="stat"><span class="stat-label">完成课程</span><strong class="stat-num">{{ dashboard.completedCourseCount }}</strong></div>
            <div class="stat"><span class="stat-label">完成章节</span><strong class="stat-num">{{ dashboard.completedChapterCount }}</strong></div>
          </div>
          <div class="course-list">
            <RouterLink v-for="item in dashboard.courses" :key="item.course.id" :to="`/courses/${item.course.id}`" class="course-row">
              <span v-if="item.course.coverUrl" class="row-thumb"><img :src="fileThumb(item.course.coverUrl, 640)" :alt="item.course.title" /></span>
              <span v-else class="row-thumb row-fallback">课程</span>
              <div class="course-main">
                <h3>{{ item.course.title }}</h3>
                <p><span class="meta-gold">{{ item.course.teacherName || '传承人课程' }}</span> · 最近学习 {{ formatDate(item.lastLearnedAt) }}</p>
                <div class="progress"><i :style="{ width: `${progress(item.completedChapters, item.totalChapters)}%` }" /></div>
                <small>{{ item.completedChapters }} / {{ item.totalChapters }} 章节 · {{ progress(item.completedChapters, item.totalChapters) }}%</small>
              </div>
              <span class="row-go">继续学习</span>
            </RouterLink>
          </div>
        </template>
      </template>

      <template v-else-if="tab === 'works'">
        <div v-if="!works.length" class="state"><p>还没有作品。</p><RouterLink to="/studio" class="btn-solid">去 AI 工坊创作</RouterLink></div>
        <div v-else class="record-list">
          <RouterLink v-for="work in works" :key="work.id" :to="`/gallery/${work.id}`" class="record">
            <span class="record-thumb"><img :src="fileThumb(work.imageUrl, 480)" :alt="work.title" loading="lazy" decoding="async" /></span>
            <div class="record-main">
              <h3>{{ work.title }}</h3>
              <p><span class="meta-gold">{{ work.courseTitle ? `课程《${work.courseTitle}》` : work.archiveName || '未关联课程/档案' }}</span> · {{ formatDate(work.createdAt) }}</p>
              <p v-if="work.auditRemark" class="audit-remark">审核意见：{{ work.auditRemark }}</p>
              <button
                v-if="work.status === 'REJECTED'"
                type="button"
                class="btn-text appeal-entry"
                @click.prevent.stop="openWorkAppeal(work)"
              >对审核结果申诉</button>
            </div>
            <span class="badge" :class="work.status.toLowerCase()">{{ statusText[work.status] }}</span>
            <strong v-if="work.aiScore != null" class="score">{{ work.aiScore }}</strong>
          </RouterLink>
        </div>
      </template>

      <template v-else-if="tab === 'posts'">
        <div v-if="!posts.length" class="state"><p>还没有发布动态。</p><RouterLink to="/posts" class="btn-solid">去社区发布</RouterLink></div>
        <div v-else class="record-list">
          <article v-for="post in posts" :key="post.id" class="record static">
            <span v-if="post.imageUrls?.length" class="record-thumb"><img :src="fileThumb(post.imageUrls[0], 720)" alt="动态图片" loading="lazy" decoding="async" /></span>
            <span v-else class="record-thumb row-fallback">动态</span>
            <div class="record-main">
              <h3>{{ post.topic ? `# ${post.topic}` : `动态 #${post.id}` }}</h3>
              <p class="content">{{ post.content }}</p>
              <p>{{ formatDate(post.createdAt) }} · 点赞 {{ post.likeCount }} · 评论 {{ post.commentCount }}</p>
              <p v-if="post.reviewRemark" class="audit-remark">审核意见：{{ post.reviewRemark }}</p>
            </div>
            <span class="badge" :class="post.status.toLowerCase()">{{ statusText[post.status] }}</span>
          </article>
        </div>
      </template>

      <template v-else-if="tab === 'bookings'">
        <div v-if="!bookings.length" class="state"><p>暂无预约记录。</p><RouterLink to="/archives" class="btn-solid">浏览非遗档案与传承人</RouterLink></div>
        <div v-else class="booking-list">
          <article v-for="item in bookings" :key="item.id" class="booking">
            <div class="booking-date"><strong>{{ item.slotDate }}</strong><span>{{ item.startTime }}–{{ item.endTime }}</span></div>
            <div class="record-main">
              <h3>{{ item.masterName || `传承人 #${item.masterUserId}` }}</h3>
              <p>预约号 #{{ item.id }} · 创建于 {{ formatDate(item.createdAt) }}</p>
              <p v-if="item.remark">备注：{{ item.remark }}</p>
            </div>
            <span class="badge" :class="item.status.toLowerCase()">{{ statusText[item.status] || item.status }}</span>
            <button v-if="item.status === 'PENDING' || item.status === 'CONFIRMED'" type="button" class="btn-text danger" :disabled="bookingActing === item.id" @click="removeBooking(item)">{{ bookingActing === item.id ? '取消中…' : '取消预约' }}</button>
          </article>
        </div>
      </template>

      <template v-else-if="tab === 'interactions'">
        <div class="interaction-filters interaction-view-switch" role="group" aria-label="互动内容视图">
          <button type="button" :class="{ on: interactionView === 'combined' }" @click="openInteractionView('combined')">收藏与点赞</button>
          <button type="button" :class="{ on: interactionView === 'folders' }" @click="openInteractionView('folders')">收藏分组</button>
        </div>

        <template v-if="interactionView === 'combined'">
          <div class="interaction-filters combined-filters" role="group" aria-label="收藏与点赞筛选">
            <button type="button" :class="{ on: interactionFilter === 'ALL' }" @click="interactionFilter = 'ALL'">全部</button>
            <button type="button" :class="{ on: interactionFilter === 'FAVORITE' }" @click="interactionFilter = 'FAVORITE'">仅收藏（{{ favorites.length }}）</button>
            <button type="button" :class="{ on: interactionFilter === 'LIKE' }" @click="interactionFilter = 'LIKE'">仅点赞（{{ likes.length }}）</button>
          </div>
          <div v-if="!visibleInteractions.length" class="state"><p>{{ jointInteractions.length ? '当前筛选下没有记录。' : '还没有收藏或点赞记录。' }}</p><RouterLink to="/gallery" class="btn-text">数字展厅</RouterLink></div>
          <div v-else class="fav-grid">
            <RouterLink v-for="item in visibleInteractions" :key="`${item.targetType}-${item.targetId}`" :to="interactionPath(item)" class="fav-card">
              <div class="fav-cover">
                <img v-if="item.imageUrl" :src="fileThumb(item.imageUrl, 480)" :alt="item.title" loading="lazy" decoding="async" />
                <div v-else class="fav-fallback">{{ targetLabel[item.targetType] }}</div>
                <span class="fav-type">{{ targetLabel[item.targetType] }}</span>
              </div>
              <div class="fav-body">
                <h3>{{ item.title }}</h3>
                <p>{{ formatDate(item.createdAt) }}</p>
                <div class="interaction-tags"><span v-if="item.favorited">已收藏</span><span v-if="item.liked">已点赞</span></div>
              </div>
            </RouterLink>
          </div>
        </template>

        <section v-else class="folder-manager" aria-labelledby="folder-manager-title">
          <div class="folder-manager-heading">
            <div>
              <h3 id="folder-manager-title">我的收藏夹</h3>
              <p>按主题整理收藏；删除收藏夹不会删除收藏，夹内内容会自动移出。</p>
            </div>
            <form class="folder-create-form" @submit.prevent="submitNewFolder">
              <label class="sr-only" for="new-folder-name">新收藏夹名称</label>
              <input id="new-folder-name" v-model="newFolderName" maxlength="30" placeholder="新收藏夹名称" :disabled="folderActionBusy" />
              <button type="submit" class="btn-solid" :disabled="creatingFolder || folderActionBusy || !newFolderName.trim()">{{ creatingFolder ? '创建中…' : '创建收藏夹' }}</button>
            </form>
          </div>

          <div v-if="folderListError" class="folder-message error" role="alert">
            <span>{{ folderListError }}</span><button type="button" @click="loadFolders">重新加载收藏夹</button>
          </div>
          <div v-if="folderNotice" class="folder-message" role="status">{{ folderNotice }}</div>
          <div v-if="folderError" class="folder-message error" role="alert">{{ folderError }}</div>

          <div class="folder-layout">
            <aside class="folder-list" aria-label="收藏夹筛选">
              <button type="button" class="folder-filter" :class="{ on: activeFolderId === null }" :disabled="folderLoading || folderActionBusy" @click="selectFolder(null)">
                <span>全部收藏</span><small>{{ favorites.length }}</small>
              </button>
              <div v-for="folder in folders" :key="folder.id" class="folder-item" :class="{ on: activeFolderId === folder.id }">
                <form v-if="editingFolderId === folder.id" class="folder-rename-form" @submit.prevent="submitRenameFolder">
                  <label class="sr-only" :for="`rename-folder-${folder.id}`">重命名 {{ folder.name }}</label>
                  <input :id="`rename-folder-${folder.id}`" v-model="editingFolderName" maxlength="30" :disabled="renamingFolder" />
                  <div>
                    <button type="submit" :disabled="renamingFolder || !editingFolderName.trim()">{{ renamingFolder ? '保存中…' : '保存' }}</button>
                    <button type="button" :disabled="renamingFolder" @click="editingFolderId = null">取消</button>
                  </div>
                </form>
                <template v-else>
                  <button type="button" class="folder-filter" :class="{ on: activeFolderId === folder.id }" :disabled="folderLoading || folderActionBusy" @click="selectFolder(folder.id)">
                    <span>{{ folder.name }}</span>
                  </button>
                  <div class="folder-actions">
                    <button type="button" :disabled="folderActionBusy" @click="startRenameFolder(folder)">重命名</button>
                    <button type="button" class="danger" :disabled="folderActionBusy" @click="removeFolder(folder)">{{ deletingFolderId === folder.id ? '删除中…' : '删除' }}</button>
                  </div>
                </template>
              </div>
              <p v-if="!folders.length && !folderListError" class="folder-list-empty">还没有收藏夹，请先创建。</p>
            </aside>

            <div class="folder-content">
              <div class="folder-content-heading"><h3>{{ activeFolderName }}</h3><span>{{ folderFavorites.length }} 条收藏</span></div>
              <div v-if="folderLoading" class="state compact" aria-busy="true">收藏加载中…</div>
              <div v-else-if="folderContentError" class="state compact error-state" role="alert">
                <p>{{ folderContentError }}</p><button type="button" class="btn-text" @click="loadFolderFavorites">重新加载</button>
              </div>
              <div v-else-if="!folderFavorites.length" class="state compact">
                <p>{{ activeFolderId === null ? '还没有收藏记录。' : '这个收藏夹还是空的。' }}</p><RouterLink to="/gallery" class="btn-text">去数字展厅看看</RouterLink>
              </div>
              <template v-else>
                <div class="batch-toolbar">
                  <div class="selection-summary">
                    <label><input v-model="allFavoritesSelected" type="checkbox" :disabled="movingFavorites" /> 全选当前列表</label>
                    <span>已选 {{ selectedFavoriteIds.size }} 条</span>
                  </div>
                  <div class="batch-actions">
                    <label class="sr-only" for="move-target-folder">目标收藏夹</label>
                    <select id="move-target-folder" v-model="moveTargetId" :disabled="folderActionBusy">
                      <option value="" disabled>选择目标收藏夹</option>
                      <option v-for="folder in folders" :key="folder.id" :value="String(folder.id)">{{ folder.name }}</option>
                    </select>
                    <button type="button" class="btn-solid" :disabled="folderActionBusy || !selectedFavoriteIds.size || !moveTargetId || moveTargetId === String(activeFolderId)" @click="moveSelectedFavorites(false)">{{ movingFavorites ? '移动中…' : '批量移动' }}</button>
                    <button type="button" class="btn-text" :disabled="folderActionBusy || !selectedFavoriteIds.size" @click="moveSelectedFavorites(true)">{{ movingFavorites ? '处理中…' : '移出收藏夹' }}</button>
                  </div>
                  <p>移出收藏夹仅取消分组，不会取消收藏。单次最多移动 100 条。</p>
                </div>

                <div class="fav-grid folder-fav-grid">
                  <article v-for="item in folderFavorites" :key="item.id" class="fav-card favorite-select-card">
                    <label class="favorite-check">
                      <input type="checkbox" :checked="selectedFavoriteIds.has(item.id)" :disabled="movingFavorites" :aria-label="`选择收藏 ${item.title}`" @change="toggleFavoriteSelection(item.id)" />
                    </label>
                    <RouterLink :to="interactionPath(item)" class="favorite-select-link">
                      <div class="fav-cover">
                        <img v-if="item.imageUrl || item.coverUrl" :src="fileThumb(item.imageUrl || item.coverUrl || '', 480)" :alt="item.title" loading="lazy" decoding="async" />
                        <div v-else class="fav-fallback">{{ targetLabel[item.targetType] }}</div>
                        <span class="fav-type">{{ targetLabel[item.targetType] }}</span>
                      </div>
                      <div class="fav-body">
                        <h3>{{ item.title || '未命名内容' }}</h3>
                        <p>{{ formatDate(item.createdAt) }}</p>
                        <div class="interaction-tags"><span>已收藏</span></div>
                      </div>
                    </RouterLink>
                  </article>
                </div>
              </template>
            </div>
          </div>
        </section>
      </template>

      <template v-else-if="tab === 'tasks'">
        <div v-if="!tasks.length" class="state">还没有 AI 任务记录。</div>
        <div v-else class="record-list">
          <article v-for="task in tasks" :key="task.id" class="record static">
            <div class="record-main">
              <h3>{{ task.taskType }} · 任务 #{{ task.id }}</h3>
              <p><template v-if="task.workId">作品 #{{ task.workId }} · </template>{{ formatDate(task.createdAt) }} · {{ task.provider || '模型待分配' }}</p>
              <p v-if="task.errorMsg" class="audit-remark">{{ task.errorMsg }}</p>
            </div>
            <span class="badge" :class="task.status.toLowerCase()">{{ taskStatus[task.status] }}</span>
            <strong v-if="taskScore(task.result) != null" class="score">{{ taskScore(task.result) }}</strong>
          </article>
        </div>
      </template>
    </div>

    <div v-if="showPwdModal" class="modal-mask" @click.self="closePwdDialog">
      <div ref="pwdDialogRef" class="modal" role="dialog" aria-modal="true" aria-labelledby="pwd-modal-title" tabindex="-1">
        <h3 id="pwd-modal-title">修改密码</h3>
        <form class="pwd-form" @submit.prevent="submitChangePassword">
          <label><span>原密码</span><input v-model="pwdForm.oldPassword" type="password" autocomplete="current-password" /></label>
          <label><span>新密码</span><input v-model="pwdForm.newPassword" type="password" autocomplete="new-password" placeholder="至少 6 位" /></label>
          <label><span>确认新密码</span><input v-model="pwdForm.confirmPassword" type="password" autocomplete="new-password" /></label>
          <p v-if="pwdError" class="form-error">{{ pwdError }}</p>
          <p v-if="pwdSuccess" class="success">{{ pwdSuccess }}</p>
          <div class="modal-actions">
            <button type="button" class="btn-text" :disabled="pwdLoading" @click="closePwdDialog">取消</button>
            <button type="submit" class="btn-solid" :disabled="pwdLoading">{{ pwdLoading ? '提交中…' : '确认修改' }}</button>
          </div>
        </form>
      </div>
    </div>

    <div v-if="showDeactivateConfirm" class="modal-mask" @click.self="closeDeactivateDialog">
      <div ref="deactivateDialogRef" class="modal" role="dialog" aria-modal="true" aria-labelledby="deactivate-modal-title" tabindex="-1">
        <h3 id="deactivate-modal-title">确认注销账号？</h3>
        <p class="muted">注销后账号将被停用，个人信息可能无法恢复。此操作需要再次确认。</p>
        <div class="modal-actions">
          <button type="button" class="btn-text" :disabled="deactivateLoading" @click="closeDeactivateDialog">再想想</button>
          <button type="button" class="btn-text danger" :disabled="deactivateLoading" @click="confirmDeactivate">{{ deactivateLoading ? '提交中…' : '确认注销' }}</button>
        </div>
      </div>
    </div>

    <AppealDialog
      v-if="appealTarget"
      :open="Boolean(appealTarget)"
      target-type="WORK"
      :target-id="appealTarget.id"
      :target-title="appealTarget.title"
      @close="appealTarget = null"
      @submitted="appealTarget = null"
    />
  </div>
</template>
<style scoped src="../styles/me/profile.css"></style>
<style scoped src="../styles/me/lists.css"></style>
<style scoped src="../styles/me/favorites.css"></style>
<style scoped src="../styles/me/dialog.css"></style>
<style scoped>
.hero-points {
  display: inline-block;
  margin-top: 6px;
  padding: 2px 10px;
  border: 1px solid rgba(183, 137, 69, 0.4);
  border-radius: var(--radius-xs);
  background: rgba(248, 243, 231, 0.08);
  color: var(--gold);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.06em;
}
</style>
