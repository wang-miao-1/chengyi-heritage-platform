<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import axios from 'axios'
import {
  auditWork,
  fetchAdminAiQuota,
  fetchAdminAiTasks,
  fetchAdminUsers,
  fetchAdminWorks,
  updateAdminAiQuota,
  updateAdminUserRole,
  updateAdminUserStatus,
  type AdminAiTask,
  type AdminUser,
  type AiQuota,
} from '@/api/admin'
import type { Work } from '@/api/work'
import {
  auditArchive,
  auditPost,
  createCategory,
  createTag,
  deleteCategory,
  deleteTag,
  fetchAdminArchives,
  fetchAdminPosts,
  fetchAdminTags,
  fetchCategoryTree,
  updateCategory,
  updateCategoryStatus,
  updatePostVisibility,
  updateTag,
  updateTagStatus,
  type ArchiveTag,
  type CategoryNode,
  type CategoryPayload,
  type TagPayload,
  type ContentArchive,
  type ContentPost,
} from '@/api/admin-content'
import {
  createOperationConfig,
  createPlacement,
  deleteOperationConfig,
  deletePlacement,
  fetchOperationConfigs,
  fetchOperationsStats,
  fetchPlacements,
  updateOperationConfig,
  updatePlacement,
  type OperationConfig,
  type OperationConfigPayload,
  type OperationPlacement,
  type OperationsStats,
  type PlacementPayload,
  type PlacementPosition,
} from '@/api/admin-operations'
import { listApplications, reviewApplication, type MasterApplication } from '@/api/master-application'
import AdminDashboard from '@/components/admin/AdminDashboard.vue'
import AdminUsers from '@/components/admin/AdminUsers.vue'
import AdminMasters from '@/components/admin/AdminMasters.vue'
import AdminWorks from '@/components/admin/AdminWorks.vue'
import AdminArchives from '@/components/admin/AdminArchives.vue'
import AdminPosts from '@/components/admin/AdminPosts.vue'
import AdminCategories from '@/components/admin/AdminCategories.vue'
import AdminTags from '@/components/admin/AdminTags.vue'
import AdminPlacements from '@/components/admin/AdminPlacements.vue'
import AdminConfigs from '@/components/admin/AdminConfigs.vue'
import AdminAi from '@/components/admin/AdminAi.vue'
import AdminReportPanel from '@/components/admin/AdminReportPanel.vue'
import AdminAppealPanel from '@/components/admin/AdminAppealPanel.vue'
import { PAGE_SIZE } from '@/components/admin/shared'
import { useDialog } from '@/composables/useDialog'
import { confirmDialog } from '@/composables/useConfirm'

type Section = 'dashboard' | 'users' | 'masters' | 'archives' | 'works' | 'posts' | 'reports' | 'appeals' | 'categories' | 'tags' | 'placements' | 'configs' | 'ai'
type AuditKind = 'work' | 'archive' | 'post' | 'master'

const sections: Array<{ key: Section; label: string }> = [
  { key: 'dashboard', label: '数据看板' },
  { key: 'users', label: '用户管理' },
  { key: 'masters', label: '传承人入驻' },
  { key: 'archives', label: '档案审核' },
  { key: 'works', label: '作品审核' },
  { key: 'posts', label: '动态审核' },
  { key: 'reports', label: '举报处理' },
  { key: 'appeals', label: '申诉复审' },
  { key: 'categories', label: '分类树' },
  { key: 'tags', label: '标签管理' },
  { key: 'placements', label: 'Banner / 推荐位' },
  { key: 'configs', label: '运营配置' },
  { key: 'ai', label: 'AI 日志与配额' },
]
const section = ref<Section>('dashboard')
const loading = ref(false)
const panelError = ref('')
const message = ref('')
const acting = ref('')

const stats = ref<OperationsStats | null>(null)

const users = ref<AdminUser[]>([])
const userPage = ref(1)
const userTotal = ref(0)
const applications = ref<MasterApplication[]>([])
const works = ref<Work[]>([])
const workPage = ref(1)
const workTotal = ref(0)
const workFilter = ref('PENDING')
const archives = ref<ContentArchive[]>([])
const archivePage = ref(1)
const archiveTotal = ref(0)
const archiveFilter = ref('PENDING')
const posts = ref<ContentPost[]>([])
const postPage = ref(1)
const postTotal = ref(0)
const postFilter = ref('PENDING')
const aiTasks = ref<AdminAiTask[]>([])
const aiPage = ref(1)
const aiTotal = ref(0)
const aiQuota = ref<AiQuota | null>(null)
const aiQuotaInput = ref(50)
const aiUserId = ref('')
const aiTaskType = ref('')
const aiStatus = ref('')
const reportReloadKey = ref(0)
const appealReloadKey = ref(0)

const categories = ref<CategoryNode[]>([])
const categoryFormOpen = ref(false)
const editingCategoryId = ref<number | null>(null)
const categoryForm = ref<CategoryPayload>({ parentId: null, name: '', sort: 0, enabled: true })
const tags = ref<ArchiveTag[]>([])
const tagPage = ref(1)
const tagTotal = ref(0)
const tagKeyword = ref('')
const tagFormOpen = ref(false)
const editingTagId = ref<number | null>(null)
const tagForm = ref<TagPayload>({ name: '', sort: 0, enabled: true })
const placements = ref<OperationPlacement[]>([])
const placementPosition = ref<PlacementPosition | ''>('')
const placementFormOpen = ref(false)
const editingPlacementId = ref<number | null>(null)
const placementForm = ref<PlacementPayload>(blankPlacement())
const configs = ref<OperationConfig[]>([])
const configFormOpen = ref(false)
const editingConfigId = ref<number | null>(null)
const configForm = ref<OperationConfigPayload>({ key: '', value: '', description: '', isPublic: false })

const auditTarget = ref<{ kind: AuditKind; id: number; title: string; approved: boolean } | null>(null)
const auditRemark = ref('')

function closeAudit() {
  if (acting.value.startsWith('audit-')) return
  auditTarget.value = null
}

const { containerRef: auditDialogRef } = useDialog({
  open: computed(() => auditTarget.value !== null),
  onClose: closeAudit,
})

const roleText: Record<string, string> = { LEARNER: '学员', MASTER: '传承人', ADMIN: '管理员' }
const flatCategories = computed(() => flattenCategories(categories.value))
const parentCategories = computed(() => flatCategories.value.filter((item) => item.id !== editingCategoryId.value))

function blankPlacement(): PlacementPayload {
  return {
    position: 'HOME_BANNER', title: '', subtitle: '', imageUrl: '', targetType: 'NONE',
    targetId: null, linkUrl: '', sort: 0, enabled: true, startAt: null, endAt: null,
  }
}

function flattenCategories(nodes: CategoryNode[], depth = 0): Array<CategoryNode & { depth: number }> {
  return nodes.flatMap((node) => [{ ...node, depth }, ...flattenCategories(node.children ?? [], depth + 1)])
}

function errorText(error: unknown) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 403) return '当前账号没有管理员权限'
    const data = error.response?.data as { message?: string } | undefined
    return data?.message || `请求失败（${error.response?.status ?? '网络异常'}）`
  }
  return '操作失败，请稍后重试'
}

function fail(error: unknown) {
  panelError.value = errorText(error)
}

function notify(error: unknown) {
  message.value = errorText(error)
}

async function loadDashboard() {
  loading.value = true
  panelError.value = ''
  try {
    stats.value = await fetchOperationsStats()
    loading.value = false
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadUsers() {
  loading.value = true
  panelError.value = ''
  try {
    const result = await fetchAdminUsers({ page: userPage.value, size: PAGE_SIZE })
    users.value = result.records
    userTotal.value = result.total
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadMasters() {
  loading.value = true
  panelError.value = ''
  try {
    applications.value = await listApplications()
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadWorks() {
  loading.value = true
  panelError.value = ''
  try {
    const result = await fetchAdminWorks({ status: workFilter.value || undefined, page: workPage.value, size: PAGE_SIZE })
    works.value = result.records
    workTotal.value = result.total
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadArchives() {
  loading.value = true
  panelError.value = ''
  try {
    const result = await fetchAdminArchives({ status: archiveFilter.value || undefined, page: archivePage.value, size: PAGE_SIZE })
    archives.value = result.records
    archiveTotal.value = result.total
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadPosts() {
  loading.value = true
  panelError.value = ''
  try {
    const result = await fetchAdminPosts({ status: postFilter.value || undefined, page: postPage.value, size: PAGE_SIZE })
    posts.value = result.records
    postTotal.value = result.total
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  loading.value = true
  panelError.value = ''
  try {
    categories.value = await fetchCategoryTree()
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadTags() {
  loading.value = true
  panelError.value = ''
  try {
    const result = await fetchAdminTags({ keyword: tagKeyword.value.trim() || undefined, page: tagPage.value, size: PAGE_SIZE })
    tags.value = result.records
    tagTotal.value = result.total
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadPlacements() {
  loading.value = true
  panelError.value = ''
  try {
    placements.value = await fetchPlacements(placementPosition.value || undefined)
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadConfigs() {
  loading.value = true
  panelError.value = ''
  try {
    configs.value = await fetchOperationConfigs()
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

async function loadAi() {
  loading.value = true
  panelError.value = ''
  const rawUserId = aiUserId.value.trim()
  const userId = rawUserId ? Number(rawUserId) : undefined
  if (userId !== undefined && (!Number.isInteger(userId) || userId < 1)) {
    panelError.value = '用户 ID 必须是正整数'
    loading.value = false
    return
  }
  try {
    const [result, quota] = await Promise.all([
      fetchAdminAiTasks({
        userId,
        taskType: aiTaskType.value || undefined,
        status: aiStatus.value || undefined,
        page: aiPage.value,
        size: PAGE_SIZE,
      }),
      fetchAdminAiQuota(),
    ])
    aiTasks.value = result.records
    aiTotal.value = result.total
    aiQuota.value = quota
    aiQuotaInput.value = quota.dailyQuota
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}

function applyAiFilters() {
  aiPage.value = 1
  void loadAi()
}

async function saveAiQuota() {
  const dailyQuota = Number(aiQuotaInput.value)
  if (!Number.isInteger(dailyQuota) || dailyQuota < 1 || dailyQuota > 100000) {
    message.value = '每日配额必须是 1～100000 的整数'
    return
  }
  acting.value = 'ai-quota'
  message.value = ''
  try {
    aiQuota.value = await updateAdminAiQuota(dailyQuota)
    aiQuotaInput.value = aiQuota.value.dailyQuota
    message.value = 'AI 每日配额已更新，新任务立即按新额度预占'
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function loadReports() {
  loading.value = false
  panelError.value = ''
  reportReloadKey.value += 1
}

async function loadAppeals() {
  loading.value = false
  panelError.value = ''
  appealReloadKey.value += 1
}

const loaders: Record<Section, () => Promise<void>> = {
  dashboard: loadDashboard, users: loadUsers, masters: loadMasters, archives: loadArchives,
  works: loadWorks, posts: loadPosts, reports: loadReports, appeals: loadAppeals,
  categories: loadCategories, tags: loadTags,
  placements: loadPlacements, configs: loadConfigs, ai: loadAi,
}

function switchSection(next: Section) {
  section.value = next
  message.value = ''
  void loaders[next]()
}

function reloadCurrent() {
  void loaders[section.value]()
}

function changePage(kind: 'users' | 'works' | 'archives' | 'posts' | 'tags' | 'ai', next: number) {
  const refs = { users: userPage, works: workPage, archives: archivePage, posts: postPage, tags: tagPage, ai: aiPage }
  refs[kind].value = next
  void loaders[kind]()
}

function changeFilter(kind: 'works' | 'archives' | 'posts') {
  if (kind === 'works') workPage.value = 1
  if (kind === 'archives') archivePage.value = 1
  if (kind === 'posts') postPage.value = 1
  void loaders[kind]()
}

async function changeUserRole(user: AdminUser, event: Event) {
  const select = event.target as HTMLSelectElement
  const role = select.value as AdminUser['role']
  if (role === user.role) return
  if (!(await confirmDialog({ title: '调整用户角色', message: `确认将用户「${user.nickname || user.phone}」调整为${roleText[role]}吗？该用户的登录状态将失效。`, confirmText: '调整' }))) {
    select.value = user.role
    return
  }
  acting.value = `user-role-${user.id}`
  message.value = ''
  try {
    await updateAdminUserRole(user.id, role)
    message.value = '用户角色已更新'
    await loadUsers()
  } catch (error) {
    select.value = user.role
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function toggleUser(user: AdminUser) {
  const status = user.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
  if (!(await confirmDialog({ title: status === 'INACTIVE' ? '停用用户' : '恢复用户', message: `确认${status === 'INACTIVE' ? '停用' : '恢复'}用户「${user.nickname || user.phone}」吗？`, confirmText: status === 'INACTIVE' ? '停用' : '恢复', danger: false }))) return
  acting.value = `user-status-${user.id}`
  try {
    await updateAdminUserStatus(user.id, status)
    message.value = status === 'INACTIVE' ? '用户已停用' : '用户已恢复'
    await loadUsers()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

function openAudit(kind: AuditKind, id: number, title: string, approved: boolean) {
  auditTarget.value = { kind, id, title, approved }
  auditRemark.value = ''
}

async function submitAudit() {
  const target = auditTarget.value
  if (!target) return
  const remark = auditRemark.value.trim()
  if (!target.approved && !remark) {
    message.value = '驳回时必须填写审核意见'
    return
  }
  acting.value = `audit-${target.kind}-${target.id}`
  try {
    if (target.kind === 'work') await auditWork(target.id, target.approved, remark || undefined)
    if (target.kind === 'archive') await auditArchive(target.id, target.approved, remark || undefined)
    if (target.kind === 'post') await auditPost(target.id, target.approved, remark || undefined)
    if (target.kind === 'master') await reviewApplication(target.id, target.approved, remark || undefined)
    message.value = target.approved ? '审核已通过' : '已驳回并记录审核意见'
    auditTarget.value = null
    const loader = { work: loadWorks, archive: loadArchives, post: loadPosts, master: loadMasters }[target.kind]
    await loader()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function togglePost(post: ContentPost) {
  const next = post.status === 'PUBLISHED' ? 'HIDDEN' : 'PUBLISHED'
  if (!(await confirmDialog({ title: next === 'HIDDEN' ? '隐藏动态' : '重新公开动态', message: `确认${next === 'HIDDEN' ? '隐藏' : '重新公开'}这条动态吗？`, confirmText: next === 'HIDDEN' ? '隐藏' : '公开', danger: false }))) return
  acting.value = `post-${post.id}`
  try {
    await updatePostVisibility(post.id, next)
    message.value = next === 'HIDDEN' ? '动态已隐藏' : '动态已公开'
    await loadPosts()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

function openCategoryForm(item?: CategoryNode, parentId: number | null = null) {
  editingCategoryId.value = item?.id ?? null
  categoryForm.value = item
    ? { parentId: item.parentId, name: item.name, sort: item.sort, enabled: item.enabled }
    : { parentId, name: '', sort: 0, enabled: true }
  categoryFormOpen.value = true
}

async function saveCategory() {
  if (!categoryForm.value.name.trim()) {
    message.value = '请填写分类名称'
    return
  }
  acting.value = 'category-save'
  try {
    const payload = { ...categoryForm.value, name: categoryForm.value.name.trim() }
    if (editingCategoryId.value) await updateCategory(editingCategoryId.value, payload)
    else await createCategory(payload)
    message.value = editingCategoryId.value ? '分类已更新' : '分类已创建'
    categoryFormOpen.value = false
    await loadCategories()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function toggleCategory(item: CategoryNode) {
  const warning = item.enabled ? '停用会级联停用子分类并撤回公开档案，' : ''
  if (!(await confirmDialog({ title: item.enabled ? '停用分类' : '启用分类', message: `${warning}确认${item.enabled ? '停用' : '启用'}分类「${item.name}」吗？`, confirmText: item.enabled ? '停用' : '启用', danger: false }))) return
  acting.value = `category-${item.id}`
  try {
    await updateCategoryStatus(item.id, !item.enabled)
    message.value = '分类状态已更新'
    await loadCategories()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function removeCategory(item: CategoryNode) {
  if (!(await confirmDialog({ title: '删除分类', message: `确认永久删除分类「${item.name}」吗？仅无子级且无档案引用时可删除。`, confirmText: '删除' }))) return
  acting.value = `category-${item.id}`
  try {
    await deleteCategory(item.id)
    message.value = '分类已删除'
    await loadCategories()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

function applyTagFilter() {
  tagPage.value = 1
  void loadTags()
}

function openTagForm(item?: ArchiveTag) {
  editingTagId.value = item?.id ?? null
  tagForm.value = item ? { name: item.name, sort: item.sort, enabled: item.enabled } : { name: '', sort: 0, enabled: true }
  tagFormOpen.value = true
}

async function saveTag() {
  const name = tagForm.value.name.trim()
  if (!name || name.length > 30) {
    message.value = '标签名称须为 1～30 个字符'
    return
  }
  if (name.includes(',')) {
    message.value = '标签名称不能包含逗号'
    return
  }
  acting.value = 'tag-save'
  try {
    const payload = { ...tagForm.value, name }
    if (editingTagId.value) await updateTag(editingTagId.value, payload)
    else await createTag(payload)
    message.value = editingTagId.value ? '标签已更新' : '标签已创建'
    tagFormOpen.value = false
    await loadTags()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function toggleTag(item: ArchiveTag) {
  acting.value = `tag-${item.id}`
  try {
    await updateTagStatus(item.id, !item.enabled)
    message.value = item.enabled ? '标签已停用，历史档案标签保留' : '标签已启用'
    await loadTags()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function removeTag(item: ArchiveTag) {
  if (!(await confirmDialog({ title: '删除标签', message: `确认永久删除标签「${item.name}」吗？被档案引用的标签无法删除。`, confirmText: '删除' }))) return
  acting.value = `tag-${item.id}`
  try {
    await deleteTag(item.id)
    message.value = '标签已删除'
    await loadTags()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

function placementPayload(item: OperationPlacement): PlacementPayload {
  return {
    position: item.position, title: item.title, subtitle: item.subtitle ?? '', imageUrl: item.imageUrl ?? '',
    targetType: item.targetType, targetId: item.targetId, linkUrl: item.linkUrl ?? '', sort: item.sort,
    enabled: item.enabled === 1, startAt: item.startAt, endAt: item.endAt,
  }
}

function openPlacementForm(item?: OperationPlacement) {
  editingPlacementId.value = item?.id ?? null
  placementForm.value = item ? placementPayload(item) : blankPlacement()
  if (item?.startAt) placementForm.value.startAt = item.startAt.slice(0, 16)
  if (item?.endAt) placementForm.value.endAt = item.endAt.slice(0, 16)
  placementFormOpen.value = true
}

async function savePlacement() {
  const form = placementForm.value
  if (!form.title.trim()) {
    message.value = '请填写推荐位标题'
    return
  }
  if (!['NONE', 'EXTERNAL'].includes(form.targetType) && !form.targetId) {
    message.value = '请填写跳转内容 ID'
    return
  }
  if (form.targetType === 'EXTERNAL' && !form.linkUrl.trim()) {
    message.value = '外部链接类型必须填写链接地址'
    return
  }
  if (form.startAt && form.endAt && form.startAt >= form.endAt) {
    message.value = '结束时间必须晚于开始时间'
    return
  }
  acting.value = 'placement-save'
  try {
    const payload = { ...form, title: form.title.trim() }
    if (editingPlacementId.value) await updatePlacement(editingPlacementId.value, payload)
    else await createPlacement(payload)
    message.value = editingPlacementId.value ? '推荐位已更新' : '推荐位已创建'
    placementFormOpen.value = false
    await loadPlacements()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function togglePlacement(item: OperationPlacement) {
  if (!(await confirmDialog({ title: item.enabled === 1 ? '停用推荐位' : '启用推荐位', message: `确认${item.enabled === 1 ? '停用' : '启用'}推荐位「${item.title}」吗？`, confirmText: item.enabled === 1 ? '停用' : '启用', danger: false }))) return
  acting.value = `placement-${item.id}`
  try {
    await updatePlacement(item.id, { ...placementPayload(item), enabled: item.enabled !== 1 })
    message.value = '推荐位状态已更新'
    await loadPlacements()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function removePlacement(item: OperationPlacement) {
  if (!(await confirmDialog({ title: '删除推荐位', message: `确认永久删除推荐位「${item.title}」吗？`, confirmText: '删除' }))) return
  acting.value = `placement-${item.id}`
  try {
    await deletePlacement(item.id)
    message.value = '推荐位已删除'
    await loadPlacements()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

function openConfigForm(item?: OperationConfig) {
  editingConfigId.value = item?.id ?? null
  configForm.value = item
    ? { key: item.configKey, value: item.configValue ?? '', description: item.description ?? '', isPublic: item.isPublic === 1 }
    : { key: '', value: '', description: '', isPublic: false }
  configFormOpen.value = true
}

async function saveConfig() {
  const form = configForm.value
  if (!/^[A-Za-z][A-Za-z0-9_.-]{0,79}$/.test(form.key)) {
    message.value = '配置键须以字母开头，仅含字母、数字、点、下划线或连字符'
    return
  }
  acting.value = 'config-save'
  try {
    const payload = { ...form, key: form.key.trim() }
    if (editingConfigId.value) await updateOperationConfig(editingConfigId.value, payload)
    else await createOperationConfig(payload)
    message.value = editingConfigId.value ? '配置已更新' : '配置已创建'
    configFormOpen.value = false
    await loadConfigs()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

async function removeConfig(item: OperationConfig) {
  if (!(await confirmDialog({ title: '删除配置', message: `确认永久删除配置「${item.configKey}」吗？`, confirmText: '删除' }))) return
  acting.value = `config-${item.id}`
  try {
    await deleteOperationConfig(item.id)
    message.value = '配置已删除'
    await loadConfigs()
  } catch (error) {
    notify(error)
  } finally {
    acting.value = ''
  }
}

onMounted(() => {
  void loadDashboard()
})
</script>

<template>
  <div class="cy-page admin-page">
    <div class="admin-container">
      <header class="cy-page-head">
        <h1>运营管理后台</h1>
        <p>内容审核、用户治理与运营位配置均直接读取平台实时数据。</p>
      </header>

      <div class="admin-layout">
        <aside class="admin-nav cy-card" aria-label="后台功能">
          <button v-for="item in sections" :key="item.key" type="button" :class="{ on: section === item.key }" @click="switchSection(item.key)">
            {{ item.label }}
          </button>
        </aside>

        <main class="admin-main">
          <div class="section-head">
            <div>
              <h2>{{ sections.find((item) => item.key === section)?.label }}</h2>
              <p v-if="section === 'masters'">此处展示后端返回的全部待审核入驻申请。</p>
              <p v-else-if="section === 'ai'">每日配额按成功任务结算，失败任务释放预占额度；日志仅用于管理员审计。</p>
              <p v-else-if="section === 'reports'">核查用户举报并填写处理意见，结果会通过站内消息反馈给举报人。</p>
              <p v-else-if="section === 'appeals'">复审被驳回内容的申诉；通过仅恢复为待审核，不会直接公开。</p>
            </div>
            <button class="cy-btn" type="button" :disabled="loading" @click="reloadCurrent">刷新</button>
          </div>

          <p v-if="message" class="notice" role="status">{{ message }}</p>
          <div v-if="loading" class="cy-card state">正在加载真实数据…</div>
          <div v-else-if="panelError" class="cy-card state error-state">
            <p>{{ panelError }}</p>
            <button class="cy-btn" type="button" @click="reloadCurrent">重试</button>
          </div>

          <AdminDashboard v-else-if="section === 'dashboard'" :stats="stats" />

          <AdminUsers
            v-else-if="section === 'users'"
            :users="users"
            :page="userPage"
            :total="userTotal"
            :acting="acting"
            @page="changePage('users', $event)"
            @change-role="changeUserRole"
            @toggle="toggleUser"
          />

          <AdminMasters
            v-else-if="section === 'masters'"
            :applications="applications"
            @open-audit="openAudit"
          />

          <AdminWorks
            v-else-if="section === 'works'"
            :works="works"
            :page="workPage"
            :total="workTotal"
            :filter="workFilter"
            @update:filter="workFilter = $event"
            @filter-change="changeFilter('works')"
            @page="changePage('works', $event)"
            @open-audit="openAudit"
          />

          <AdminArchives
            v-else-if="section === 'archives'"
            :archives="archives"
            :page="archivePage"
            :total="archiveTotal"
            :filter="archiveFilter"
            @update:filter="archiveFilter = $event"
            @filter-change="changeFilter('archives')"
            @page="changePage('archives', $event)"
            @open-audit="openAudit"
          />

          <AdminPosts
            v-else-if="section === 'posts'"
            :posts="posts"
            :page="postPage"
            :total="postTotal"
            :filter="postFilter"
            @update:filter="postFilter = $event"
            @filter-change="changeFilter('posts')"
            @page="changePage('posts', $event)"
            @open-audit="openAudit"
            @toggle="togglePost"
          />

          <AdminCategories
            v-else-if="section === 'categories'"
            :flat-categories="flatCategories"
            :parent-categories="parentCategories"
            :form-open="categoryFormOpen"
            :editing-id="editingCategoryId"
            :form="categoryForm"
            :acting="acting"
            @update:form-open="categoryFormOpen = $event"
            @update:form="categoryForm = $event"
            @create-root="openCategoryForm()"
            @add-child="openCategoryForm(undefined, $event)"
            @edit="openCategoryForm"
            @save="saveCategory"
            @toggle="toggleCategory"
            @remove="removeCategory"
          />

          <AdminTags
            v-else-if="section === 'tags'"
            :tags="tags"
            :page="tagPage"
            :total="tagTotal"
            :keyword="tagKeyword"
            :form-open="tagFormOpen"
            :editing-id="editingTagId"
            :form="tagForm"
            :acting="acting"
            @update:keyword="tagKeyword = $event"
            @update:form-open="tagFormOpen = $event"
            @update:form="tagForm = $event"
            @query="applyTagFilter"
            @create="openTagForm()"
            @edit="openTagForm"
            @save="saveTag"
            @toggle="toggleTag"
            @remove="removeTag"
            @page="changePage('tags', $event)"
          />

          <AdminPlacements
            v-else-if="section === 'placements'"
            :placements="placements"
            :position="placementPosition"
            :form-open="placementFormOpen"
            :editing-id="editingPlacementId"
            :form="placementForm"
            :acting="acting"
            @update:position="placementPosition = $event"
            @update:form-open="placementFormOpen = $event"
            @update:form="placementForm = $event"
            @reload="loadPlacements"
            @create="openPlacementForm()"
            @edit="openPlacementForm"
            @save="savePlacement"
            @toggle="togglePlacement"
            @remove="removePlacement"
          />

          <AdminConfigs
            v-else-if="section === 'configs'"
            :configs="configs"
            :form-open="configFormOpen"
            :editing-id="editingConfigId"
            :form="configForm"
            :acting="acting"
            @update:form-open="configFormOpen = $event"
            @update:form="configForm = $event"
            @create="openConfigForm()"
            @edit="openConfigForm"
            @save="saveConfig"
            @remove="removeConfig"
          />

          <AdminReportPanel v-else-if="section === 'reports'" :reload-key="reportReloadKey" />

          <AdminAppealPanel v-else-if="section === 'appeals'" :reload-key="appealReloadKey" />

          <AdminAi
            v-else-if="section === 'ai'"
            :tasks="aiTasks"
            :page="aiPage"
            :total="aiTotal"
            :quota="aiQuota"
            :quota-input="aiQuotaInput"
            :user-id="aiUserId"
            :task-type="aiTaskType"
            :status="aiStatus"
            :acting="acting"
            @update:quota-input="aiQuotaInput = $event"
            @update:user-id="aiUserId = $event"
            @update:task-type="aiTaskType = $event"
            @update:status="aiStatus = $event"
            @query="applyAiFilters"
            @save-quota="saveAiQuota"
            @page="changePage('ai', $event)"
          />
        </main>
      </div>
    </div>

    <div v-if="auditTarget" class="modal-mask" @click.self="closeAudit">
      <section ref="auditDialogRef" class="cy-card modal" role="dialog" aria-modal="true" aria-labelledby="audit-title" tabindex="-1">
        <h3 id="audit-title">确认{{ auditTarget.approved ? '通过' : '驳回' }}审核？</h3>
        <p>对象：{{ auditTarget.title }}</p>
        <label>审核意见<textarea v-model="auditRemark" rows="4" :placeholder="auditTarget.approved ? '通过意见（可留空）' : '请填写驳回原因（必填）'" /></label>
        <div class="form-actions"><button class="cy-btn" :disabled="!!acting" @click="closeAudit">取消</button><button class="cy-btn-solid" :class="{ danger: !auditTarget.approved }" :disabled="!!acting" @click="submitAudit">{{ acting ? '提交中…' : '确认提交' }}</button></div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.admin-page { background: #f7f5f0; }
.admin-container { width: min(1480px, calc(100% - 48px)); margin: 0 auto; }
.admin-layout { display: grid; grid-template-columns: 190px minmax(0, 1fr); gap: 22px; align-items: start; }
.admin-nav { position: sticky; top: 84px; display: flex; flex-direction: column; padding: 10px; gap: 3px; }
.admin-nav button { border: 0; border-left: 3px solid transparent; background: transparent; padding: 11px 12px; text-align: left; color: var(--dai-soft); cursor: pointer; }
.admin-nav button:hover { background: #f3f0e9; color: var(--ink); }
.admin-nav button.on { border-left-color: var(--cinnabar); background: #f1ede4; color: var(--ink); font-weight: 600; }
.admin-main { min-width: 0; }
.section-head { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 16px; }
.section-head h2 { margin: 0; font-family: var(--serif); font-size: 22px; }
.section-head p { margin: 5px 0 0; color: var(--dai-soft); font-size: 12px; }
.notice { margin: 0 0 14px; padding: 11px 14px; border-left: 3px solid var(--dai); background: #edf2f0; color: var(--dai); font-size: 13px; white-space: pre-wrap; }
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.error-state { color: var(--cinnabar); }
.form-actions { display: flex; justify-content: flex-end; gap: 9px; margin-top: 16px; }
.form-actions button { cursor: pointer; }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.cy-btn-solid.danger { background: var(--cinnabar); color: #fff; }
.modal-mask { position: fixed; inset: 0; z-index: 60; display: grid; place-items: center; padding: 20px; background: rgba(30, 26, 20, .48); }
.modal { width: min(460px, 100%); padding: 24px; }
.modal h3 { margin: 0 0 10px; font-family: var(--serif); }
.modal p { color: var(--dai-soft); font-size: 13px; }
.modal label { display: flex; flex-direction: column; gap: 6px; color: var(--dai-soft); font-size: 12px; }
.modal textarea { box-sizing: border-box; border: 1px solid var(--line); background: #fff; color: var(--ink); border-radius: 0; font: inherit; width: 100%; padding: 9px; resize: vertical; }
.modal textarea:focus { outline: 1px solid var(--dai); border-color: var(--dai); }
@media (max-width: 1100px) {
  .admin-layout { grid-template-columns: 155px minmax(0, 1fr); gap: 14px; }
}
@media (max-width: 800px) {
  .admin-container { width: min(100% - 28px, 1480px); }
  .admin-layout { grid-template-columns: 1fr; }
  .admin-nav { position: static; flex-direction: row; overflow-x: auto; }
  .admin-nav button { flex: 0 0 auto; border-left: 0; border-bottom: 3px solid transparent; }
  .admin-nav button.on { border-bottom-color: var(--cinnabar); }
}
</style>
