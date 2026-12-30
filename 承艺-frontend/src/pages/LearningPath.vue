<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, reactive, ref } from 'vue'
import {
  addLearningPathNode,
  createLearningPath,
  deleteLearningPathNode,
  fetchLearningPath,
  fetchLearningPaths,
  fetchManagedCourses,
  updateLearningPathNode,
  type Course,
  type LearningPathDetail,
  type LearningPathNode,
  type LearningPathSummary,
} from '@/api/course'
import { useAuthStore } from '@/stores/auth'
import LearningPathTree from '@/components/learning/LearningPathTree.vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'
import { confirmDialog } from '@/composables/useConfirm'

const auth = useAuthStore()
const paths = ref<LearningPathSummary[]>([])
const selectedId = ref<number | null>(null)
const detail = ref<LearningPathDetail | null>(null)
const courses = ref<Course[]>([])
const loading = ref(false)
const message = ref('')
const showPathForm = ref(false)
const editingNodeId = ref<number | null>(null)
const pathForm = reactive({ title: '', description: '' })
const nodeForm = reactive<{ courseId: number; title: string; description: string; prerequisiteId: number | ''; seq: number }>({
  courseId: 0, title: '', description: '', prerequisiteId: '', seq: 0,
})
const canManage = computed(() => auth.user?.role === 'MASTER' || auth.user?.role === 'ADMIN')

function errorText(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.message ?? '操作失败' : '操作失败'
}

async function selectPath(id: number) {
  selectedId.value = id
  loading.value = true
  message.value = ''
  editingNodeId.value = null
  try {
    detail.value = await fetchLearningPath(id)
  } catch (error) {
    message.value = errorText(error)
  } finally {
    loading.value = false
  }
}

async function loadPaths() {
  try {
    paths.value = await fetchLearningPaths()
    if (paths.value.length && !paths.value.some((item) => item.id === selectedId.value)) {
      await selectPath(paths.value[0].id)
    } else if (!paths.value.length) {
      selectedId.value = null
      detail.value = null
    }
  } catch (error) {
    message.value = errorText(error)
  }
}

async function savePath() {
  try {
    const created = await createLearningPath({ title: pathForm.title.trim(), description: pathForm.description.trim() || undefined })
    pathForm.title = ''
    pathForm.description = ''
    showPathForm.value = false
    await loadPaths()
    await selectPath(created.id)
  } catch (error) {
    message.value = errorText(error)
  }
}

function editNode(node: LearningPathNode) {
  editingNodeId.value = node.id
  Object.assign(nodeForm, {
    courseId: node.courseId,
    title: node.title,
    description: node.description ?? '',
    prerequisiteId: node.prerequisiteId ?? '',
    seq: node.seq,
  })
}

function resetNodeForm() {
  editingNodeId.value = null
  Object.assign(nodeForm, { courseId: courses.value[0]?.id ?? 0, title: '', description: '', prerequisiteId: '', seq: detail.value?.nodes.length ?? 0 })
}

async function saveNode() {
  if (!selectedId.value || !nodeForm.courseId) return
  const payload = {
    courseId: nodeForm.courseId,
    title: nodeForm.title.trim(),
    description: nodeForm.description.trim() || undefined,
    prerequisiteId: nodeForm.prerequisiteId || undefined,
    seq: nodeForm.seq,
  }
  try {
    detail.value = editingNodeId.value
      ? await updateLearningPathNode(selectedId.value, editingNodeId.value, payload)
      : await addLearningPathNode(selectedId.value, payload)
    resetNodeForm()
    paths.value = await fetchLearningPaths()
  } catch (error) {
    message.value = errorText(error)
  }
}

async function removeNode(node: LearningPathNode) {
  if (!selectedId.value || !(await confirmDialog({ title: '删除节点', message: `确定删除节点“${node.title}”吗？`, confirmText: '删除' }))) return
  try {
    await deleteLearningPathNode(selectedId.value, node.id)
    await selectPath(selectedId.value)
    paths.value = await fetchLearningPaths()
  } catch (error) {
    message.value = errorText(error)
  }
}

onMounted(async () => {
  await loadPaths()
  if (canManage.value) {
    try {
      courses.value = (await fetchManagedCourses({ page: 1, size: 50 })).records
      resetNodeForm()
    } catch (error) {
      message.value = errorText(error)
    }
  }
})
</script>

<template>
  <div class="path-page">
    <PageHero
      eyebrow="路径 / LEARNING"
      title="学习路径"
      description="依次完成前置课程，逐步点亮你的非遗技艺学习节点。"
    />

    <div class="cy-container path-body">
      <p v-if="message" class="message">{{ message }}</p>
      <div class="path-layout">
        <aside class="path-list">
          <div class="list-title"><h2>路径目录</h2><button v-if="canManage" class="text-btn" type="button" @click="showPathForm = !showPathForm">新建</button></div>
          <form v-if="showPathForm" class="path-form" @submit.prevent="savePath"><input v-model="pathForm.title" required maxlength="100" placeholder="路径名称" /><textarea v-model="pathForm.description" rows="2" placeholder="路径说明" /><button type="submit" class="solid-btn">创建路径</button></form>
          <button v-for="path in paths" :key="path.id" type="button" :class="{ active: selectedId === path.id }" @click="selectPath(path.id)"><strong>{{ path.title }}</strong><small>{{ path.nodeCount }} 个节点</small></button>
          <p v-if="!paths.length" class="muted">暂无学习路径。</p>
        </aside>

        <main class="path-detail">
          <template v-if="detail"><div class="detail-head"><div><h2>{{ detail.title }}</h2><p>{{ detail.description }}</p></div><span class="progress">{{ detail.nodes.filter((node) => node.completed).length }}/{{ detail.nodes.length }} 已点亮</span></div>
            <LearningPathTree v-if="detail.nodes.length" :nodes="detail.nodes" />
            <p v-else class="muted">路径尚未配置节点。</p>
          </template>
          <CySkeleton v-else-if="loading" variant="detail" /><p v-else class="muted">选择一条学习路径。</p>
        </main>
      </div>

      <section v-if="canManage && detail" class="node-config">
        <h2>节点配置</h2><p class="muted">前置节点必须属于同一路径，系统会拒绝循环依赖；传承人只能选择自己的课程。</p>
        <form class="node-form" @submit.prevent="saveNode">
          <label>关联课程<select v-model.number="nodeForm.courseId" required><option :value="0" disabled>选择课程</option><option v-for="course in courses" :key="course.id" :value="course.id">{{ course.title }}{{ course.status === 'DRAFT' ? '（草稿）' : '' }}</option></select></label>
          <label>节点名称<input v-model="nodeForm.title" required maxlength="100" /></label>
          <label>前置节点<select v-model="nodeForm.prerequisiteId"><option value="">无（根节点）</option><option v-for="node in detail.nodes.filter((item) => item.id !== editingNodeId)" :key="node.id" :value="node.id">{{ node.title }}</option></select></label>
          <label>排序<input v-model.number="nodeForm.seq" type="number" min="0" /></label>
          <label class="wide">节点说明<input v-model="nodeForm.description" maxlength="500" /></label>
          <div class="form-actions"><button v-if="editingNodeId" class="text-btn" type="button" @click="resetNodeForm">取消编辑</button><button type="submit" class="solid-btn">{{ editingNodeId ? '保存节点' : '添加节点' }}</button></div>
        </form>
        <div class="config-list"><div v-for="node in detail.nodes" :key="node.id"><span>{{ node.title }}<small> → {{ node.courseTitle }}</small></span><div><button class="text-btn" type="button" @click="editNode(node)">编辑</button><button class="text-btn danger" type="button" @click="removeNode(node)">删除</button></div></div></div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.path-body {
  padding-block: clamp(48px, 5vw, 72px) clamp(64px, 8vw, 96px);
}

.message {
  margin: 0 0 28px;
  padding: 10px 0 10px 14px;
  border-left: 2px solid var(--cinnabar);
  background: transparent;
  color: var(--cinnabar);
  font-size: 13px;
  line-height: 1.8;
}

.path-layout {
  display: grid;
  grid-template-columns: 250px minmax(0, 1fr);
  gap: clamp(32px, 4vw, 56px);
  align-items: start;
}

.path-list {
  padding-right: clamp(24px, 3vw, 36px);
  border-right: 1px solid var(--hair);
}

.path-detail {
  min-width: 0;
}

.list-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--hair);
}

.list-title h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.path-list > button {
  display: block;
  box-sizing: border-box;
  width: 100%;
  padding: 14px 0 14px 12px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: transparent;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
  transition: color var(--dur) ease, box-shadow var(--dur) ease;
}

.path-list > button:hover {
  color: var(--cinnabar);
}

.path-list > button.active {
  color: var(--cinnabar);
  box-shadow: inset 2px 0 0 var(--gold);
}

.path-list strong {
  display: block;
  font-family: var(--serif);
  font-size: 15px;
  font-weight: 600;
  line-height: 1.45;
}

.path-list small {
  display: block;
  margin-top: 6px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.path-form {
  display: grid;
  gap: 12px;
  margin: 18px 0 10px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--hair);
}

.path-form textarea {
  resize: vertical;
}

.path-body input:not([type='file']),
.path-body textarea,
.path-body select {
  width: 100%;
  box-sizing: border-box;
  padding: 8px 2px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-size: 13px;
  outline-offset: 4px;
  transition: border-color var(--dur) ease;
}

.path-body select {
  padding-right: 18px;
}

.path-body input:not([type='file']):focus-visible,
.path-body textarea:focus-visible,
.path-body select:focus-visible {
  border-bottom-color: var(--gold);
}

.text-btn {
  padding: 0 0 3px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: none;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.1em;
  cursor: pointer;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.text-btn:hover {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

.text-btn.danger {
  color: var(--cinnabar);
}

.text-btn.danger:hover {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar-deep);
}

.solid-btn {
  min-height: 36px;
  padding: 0 22px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  font-size: 12px;
  letter-spacing: 0.14em;
  cursor: pointer;
  justify-self: start;
  transition: background-color var(--dur) ease, border-color var(--dur) ease;
}

.solid-btn:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: clamp(16px, 3vw, 32px);
  padding-bottom: 12px;
}

.detail-head h2 {
  margin: 0 0 10px;
  font-family: var(--serif);
  font-size: clamp(22px, 2.4vw, 27px);
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 0.01em;
}

.detail-head p {
  max-width: 56ch;
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.85;
}

.detail-head .progress {
  flex-shrink: 0;
  padding-bottom: 2px;
  border-bottom: 1px solid var(--hair);
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.14em;
  white-space: nowrap;
}

/* 步骤时间线：金色序号 + 衬线标题 + 发丝连线（覆盖子组件卡片样式） */
.path-detail > :deep(.path-tree) {
  margin: 0;
  padding: 0;
  border: 0;
  list-style: none;
  counter-reset: path-step;
}

.path-detail :deep(.path-tree li) {
  position: relative;
  padding: 0;
  counter-increment: path-step;
}

.path-detail :deep(.path-tree .path-tree) {
  margin-left: 26px;
  padding-left: 24px;
  border-left: 1px solid var(--hair);
}

.path-detail :deep(.path-tree .path-tree > li::before) {
  top: 30px;
  left: -25px;
  width: 24px;
  height: 1px;
  background: var(--hair);
}

.path-detail :deep(.path-tree .node) {
  display: flex;
  max-width: none;
  gap: 18px;
  padding: 18px 0;
  border: 0;
  border-top: 1px solid var(--hair);
  background: transparent;
}

.path-detail :deep(.path-tree .completed .node),
.path-detail :deep(.path-tree .locked .node) {
  border-top: 1px solid var(--hair);
  background: transparent;
}

.path-detail :deep(.path-tree .locked .node) {
  opacity: 0.72;
}

.path-detail :deep(.path-tree .node-light) {
  display: block;
  width: 30px;
  height: auto;
  flex-shrink: 0;
  border: 0;
  border-radius: 0;
  background: none;
  box-shadow: none;
  color: var(--gold);
  font-size: 0;
  line-height: 1.8;
}

.path-detail :deep(.path-tree .node-light)::before {
  color: var(--gold);
  content: counter(path-step, decimal-leading-zero);
  font-family: var(--sans);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.08em;
}

.path-detail :deep(.path-tree .completed .node-light) {
  border: 0;
  background: none;
  box-shadow: none;
}

.path-detail :deep(.path-tree .locked .node-light) {
  border: 0;
  color: var(--gold);
}

.path-detail :deep(.path-tree .node-body) {
  flex: 1;
  min-width: 0;
}

.path-detail :deep(.path-tree .node-title) {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
}

.path-detail :deep(.path-tree .node-title h3) {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: 0.01em;
}

.path-detail :deep(.path-tree .node-title span) {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--gold-deep);
  font-size: 11px;
  letter-spacing: 0.14em;
  white-space: nowrap;
}

.path-detail :deep(.path-tree .node-title span)::before {
  width: 18px;
  height: 1px;
  background: currentColor;
  content: '';
  opacity: 0.45;
}

.path-detail :deep(.path-tree .completed .node-title span) {
  color: #567f63;
}

.path-detail :deep(.path-tree .locked .node-title span) {
  color: var(--ink-3);
}

.path-detail :deep(.path-tree .node-body p) {
  margin: 8px 0 10px;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.85;
}

.path-detail :deep(.path-tree .node-body a) {
  padding-bottom: 2px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-2);
  font-size: 12px;
  letter-spacing: 0.08em;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.path-detail :deep(.path-tree .node-body a:hover) {
  border-bottom-color: var(--cinnabar);
  color: var(--cinnabar);
}

.path-detail :deep(.path-tree .node-body small) {
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.node-config {
  margin-top: clamp(40px, 5vw, 64px);
  padding-top: clamp(28px, 3vw, 36px);
  border-top: 1px solid var(--hair);
}

.node-config h2 {
  margin: 0 0 8px;
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.node-form {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px 24px;
  margin-top: 24px;
}

.node-form label {
  display: flex;
  flex-direction: column;
  gap: 8px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.14em;
}

.node-form .wide {
  grid-column: span 3;
}

.form-actions {
  display: flex;
  align-items: flex-end;
  gap: 18px;
}

.config-list {
  margin-top: 26px;
}

.config-list > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
  border-top: 1px solid var(--hair);
}

.config-list span {
  font-size: 13px;
}

.config-list small {
  color: var(--ink-3);
  font-size: 12px;
}

.config-list > div > div {
  display: flex;
  gap: 16px;
  flex-shrink: 0;
}

.muted {
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.9;
}

@media (max-width: 900px) {
  .path-layout {
    grid-template-columns: 220px minmax(0, 1fr);
  }

  .node-form {
    grid-template-columns: repeat(2, 1fr);
  }

  .node-form .wide {
    grid-column: span 1;
  }
}

@media (max-width: 700px) {
  .path-layout {
    grid-template-columns: 1fr;
  }

  .path-list {
    padding: 0 0 20px;
    border-right: 0;
    border-bottom: 1px solid var(--hair);
  }

  .detail-head {
    flex-direction: column;
    gap: 10px;
  }

  .node-form {
    grid-template-columns: 1fr;
  }

  .config-list > div {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }
}
</style>
