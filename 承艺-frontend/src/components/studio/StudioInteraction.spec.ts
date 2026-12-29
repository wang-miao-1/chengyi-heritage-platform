import { afterEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, nextTick } from 'vue'
import { flushPromises, mount } from '@vue/test-utils'
import { fetchTask, type AiTask } from '@/api/ai'
import TaskStatus from './TaskStatus.vue'
import { useAiTask } from './useAiTask'

vi.mock('@/api/ai', () => ({
  fetchTask: vi.fn(),
  retryTask: vi.fn(),
}))

const fetchTaskMock = vi.mocked(fetchTask)

function task(overrides: Partial<AiTask<unknown>> = {}): AiTask<unknown> {
  return {
    id: 7,
    workId: null,
    taskType: 'GENERATE',
    archiveId: null,
    inputUrl: null,
    status: 'RUNNING',
    provider: 'demo',
    model: 'demo',
    result: null,
    errorMsg: null,
    durationMs: null,
    tokens: null,
    retryCount: 0,
    retryable: true,
    createdAt: '2026-01-01T00:00:00',
    finishedAt: null,
    ...overrides,
  }
}

function mountTask() {
  const wrapper = mount(defineComponent({
    setup() {
      const ai = useAiTask<unknown>()
      return { ai }
    },
    template: '<div />',
  }))
  return { wrapper, ai: wrapper.vm.ai }
}

afterEach(() => {
  vi.useRealTimers()
  vi.clearAllMocks()
})

describe('AI 任务连续交互', () => {
  it('首次查询断网时保持等待态，并自动重连到成功', async () => {
    vi.useFakeTimers()
    fetchTaskMock
      .mockRejectedValueOnce(new Error('网络波动'))
      .mockResolvedValueOnce(task())
      .mockResolvedValueOnce(task({ status: 'SUCCESS', result: { ok: true } }))
    const { wrapper, ai } = mountTask()

    ai.start(7)
    await flushPromises()
    expect(ai.busy.value).toBe(true)
    expect(ai.error.value).toContain('正在自动重连')

    await vi.advanceTimersByTimeAsync(3000)
    expect(ai.task.value?.status).toBe('RUNNING')
    expect(ai.error.value).toBe('')

    await vi.advanceTimersByTimeAsync(1500)
    expect(ai.task.value?.status).toBe('SUCCESS')
    expect(ai.busy.value).toBe(false)
    wrapper.unmount()
  })

  it('新任务启动后，旧请求不能覆盖状态或恢复轮询', async () => {
    vi.useFakeTimers()
    let resolveOld!: (value: AiTask<unknown>) => void
    const oldRequest = new Promise<AiTask<unknown>>((resolve) => { resolveOld = resolve })
    fetchTaskMock
      .mockImplementationOnce(() => oldRequest)
      .mockResolvedValueOnce(task({ id: 8, status: 'SUCCESS' }))
    const { wrapper, ai } = mountTask()

    ai.start(7)
    ai.start(8)
    await flushPromises()
    expect(ai.task.value?.id).toBe(8)
    expect(ai.busy.value).toBe(false)

    resolveOld(task({ id: 7 }))
    await flushPromises()
    expect(ai.task.value?.id).toBe(8)
    expect(vi.getTimerCount()).toBe(0)
    wrapper.unmount()
  })
})

describe('AI 等待反馈', () => {
  it('展示真实状态、等待秒数，结束后清理计时', async () => {
    vi.useFakeTimers()
    const wrapper = mount(TaskStatus, { props: { show: true, status: 'RUNNING' } })
    expect(wrapper.text()).toContain('AI 正在处理')
    expect(wrapper.text()).toContain('已等待 0 秒')

    await vi.advanceTimersByTimeAsync(2100)
    await nextTick()
    expect(wrapper.text()).toContain('已等待 2 秒')

    await wrapper.setProps({ show: false, error: '网络波动，正在自动重连' })
    expect(wrapper.find('[role="alert"]').text()).toContain('网络波动')
    expect(vi.getTimerCount()).toBe(0)
    wrapper.unmount()
  })
})
