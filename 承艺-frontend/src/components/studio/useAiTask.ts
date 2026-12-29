import { computed, onUnmounted, ref } from 'vue'
import { fetchTask, retryTask, type AiTask } from '@/api/ai'
import axios from 'axios'

export function aiErrorMessage(cause: unknown) {
  if (axios.isAxiosError(cause)) {
    const data = cause.response?.data as { message?: string } | undefined
    return data?.message || (!cause.response ? '无法连接 AI 服务' : cause.message)
  }
  return cause instanceof Error ? cause.message : '操作失败，请稍后重试'
}

export function useAiTask<T>() {
  const task = ref<AiTask<T> | null>(null)
  const error = ref('')
  const loading = ref(false)
  const active = ref(false)
  let timer: number | undefined
  let polls = 0
  let generation = 0

  const busy = computed(() => loading.value || active.value || task.value?.status === 'PENDING' || task.value?.status === 'RUNNING')

  function stop() {
    generation += 1
    active.value = false
    if (timer) window.clearTimeout(timer)
    timer = undefined
  }

  function start(id: number) {
    stop()
    const current = generation
    active.value = true
    task.value = null
    error.value = ''
    polls = 0
    void poll(id, current)
  }

  function schedule(id: number, current: number, delay: number) {
    timer = window.setTimeout(() => void poll(id, current), delay)
  }

  async function poll(id: number, current: number) {
    if (current !== generation) return
    polls += 1
    try {
      const data = await fetchTask<T>(id)
      if (current !== generation) return
      task.value = data
      error.value = ''
      if (data.status === 'SUCCESS' || data.status === 'FAILED' || data.status === 'CANCELED') {
        active.value = false
        if (data.status !== 'SUCCESS') error.value = data.errorMsg || '任务失败，请重试'
        return
      }
      schedule(id, current, polls < 20 ? 1500 : polls < 60 ? 3000 : 5000)
    } catch (cause) {
      if (current !== generation) return
      error.value = `${aiErrorMessage(cause)}，正在自动重连`
      schedule(id, current, 3000)
    }
  }

  async function retry() {
    if (!task.value) return
    loading.value = true
    error.value = ''
    try {
      await retryTask(task.value.id)
      start(task.value.id)
    } catch (cause) {
      error.value = aiErrorMessage(cause)
    } finally {
      loading.value = false
    }
  }

  function reset() {
    stop()
    task.value = null
    error.value = ''
    polls = 0
  }

  onUnmounted(stop)
  return { task, error, loading, busy, start, retry, reset, stop }
}
