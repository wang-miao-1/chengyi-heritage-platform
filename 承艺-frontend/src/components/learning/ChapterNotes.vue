<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { createNote, deleteNote, fetchNotes, updateNote, type LearningNote } from '@/api/course'
import { confirmDialog } from '@/composables/useConfirm'

const props = defineProps<{ courseId: number; chapterId: number; position: number }>()
const notes = ref<LearningNote[]>([])
const content = ref('')
const editingId = ref<number | null>(null)
const loading = ref(false)
const saving = ref(false)
const message = ref('')

async function load() {
  loading.value = true
  message.value = ''
  try {
    notes.value = await fetchNotes(props.courseId, props.chapterId)
  } catch {
    message.value = '笔记加载失败'
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!content.value.trim() || saving.value) return
  saving.value = true
  message.value = ''
  const existing = notes.value.find((item) => item.id === editingId.value)
  const payload = {
    courseId: props.courseId,
    chapterId: props.chapterId,
    content: content.value.trim(),
    position: existing?.position ?? Math.floor(props.position),
  }
  try {
    if (editingId.value) {
      const updated = await updateNote(editingId.value, payload)
      notes.value = notes.value.map((item) => item.id === updated.id ? updated : item)
    } else {
      notes.value.unshift(await createNote(payload))
      notes.value.sort((a, b) => a.position - b.position)
    }
    content.value = ''
    editingId.value = null
  } catch {
    message.value = '保存失败，请稍后重试'
  } finally {
    saving.value = false
  }
}

function edit(note: LearningNote) {
  editingId.value = note.id
  content.value = note.content
}

async function remove(id: number) {
  if (!(await confirmDialog({ title: '删除笔记', message: '确定删除这条笔记吗？', confirmText: '删除' }))) return
  try {
    await deleteNote(id)
    notes.value = notes.value.filter((item) => item.id !== id)
    if (editingId.value === id) {
      editingId.value = null
      content.value = ''
    }
  } catch {
    message.value = '删除失败，请稍后重试'
  }
}

function formatPosition(seconds: number) {
  return `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`
}

watch(() => props.chapterId, () => {
  editingId.value = null
  content.value = ''
  load()
})
onMounted(load)
</script>

<template>
  <section class="learning-panel">
    <h3>章节笔记 <small>记录于 {{ formatPosition(position) }}</small></h3>
    <textarea v-model="content" rows="3" maxlength="2000" placeholder="记录这一章的要点与疑问…" />
    <div class="note-actions">
      <button v-if="editingId" type="button" @click="editingId = null; content = ''">取消编辑</button>
      <button class="primary" type="button" :disabled="saving || !content.trim()" @click="save">
        {{ saving ? '保存中…' : editingId ? '保存修改' : '添加笔记' }}
      </button>
    </div>
    <p v-if="message" class="message">{{ message }}</p>
    <p v-else-if="loading" class="muted">加载中…</p>
    <ul v-else class="note-list">
      <li v-for="note in notes" :key="note.id">
        <span class="position">{{ formatPosition(note.position) }}</span>
        <p>{{ note.content }}</p>
        <div><button type="button" @click="edit(note)">编辑</button><button type="button" @click="remove(note.id)">删除</button></div>
      </li>
      <li v-if="!notes.length" class="muted">还没有笔记。</li>
    </ul>
  </section>
</template>

<style scoped>
.learning-panel h3 { margin: 0 0 14px; font-size: 17px; }
.learning-panel small { margin-left: 8px; color: var(--dai-soft); font-weight: 400; }
textarea { box-sizing: border-box; width: 100%; resize: vertical; padding: 10px; border: 1px solid var(--line); background: #fff; line-height: 1.7; }
button { padding: 5px 10px; border: 1px solid var(--line); background: transparent; cursor: pointer; }
button.primary { border-color: var(--cinnabar); background: var(--cinnabar); color: white; }
button:disabled { opacity: .5; cursor: not-allowed; }
.note-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 8px; }
.note-list { padding: 0; margin: 16px 0 0; list-style: none; }
.note-list li { display: grid; grid-template-columns: 48px 1fr auto; gap: 12px; align-items: start; padding: 12px 0; border-top: 1px solid var(--line); }
.note-list p { margin: 0; white-space: pre-wrap; line-height: 1.7; }
.position { color: var(--cinnabar); font-variant-numeric: tabular-nums; }
.note-list div { display: flex; gap: 4px; }
.message { color: var(--cinnabar); }
.muted { color: var(--dai-soft); }
</style>
