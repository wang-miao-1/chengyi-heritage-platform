import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CheckInPanel from './CheckInPanel.vue'
import CertificatePanel from './CertificatePanel.vue'
import type { CourseChapter } from '@/api/course'
import type { LearningCheckIn } from '@/api/learning'

const api = vi.hoisted(() => ({
  createCheckIn: vi.fn(),
  fetchCheckIns: vi.fn(),
  fetchCheckInStats: vi.fn(),
  fetchCertificates: vi.fn(),
  issueCertificate: vi.fn(),
}))

vi.mock('@/api/learning', () => api)

const chapters: CourseChapter[] = [
  { id: 10, courseId: 1, title: '第一章：折纸', seq: 1 },
  { id: 11, courseId: 1, title: '第二章：剪裁', seq: 2 },
]

function localDate() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

function checkIn(overrides: Partial<LearningCheckIn> = {}): LearningCheckIn {
  return {
    id: 5,
    courseId: 1,
    chapterId: 10,
    checkInDate: localDate(),
    durationMinutes: 45,
    reflection: '已掌握基础折法',
    createdAt: '2026-11-28T08:00:00',
    updatedAt: '2026-11-28T08:00:00',
    ...overrides,
  }
}

beforeEach(() => {
  vi.clearAllMocks()
  api.fetchCheckIns.mockResolvedValue([])
  api.fetchCheckInStats.mockResolvedValue({ checkInCount: 0, currentStreakDays: 0, totalDurationMinutes: 0 })
  api.fetchCertificates.mockResolvedValue([])
})

describe('学习打卡与结业证书', () => {
  it('同日打卡回填真实记录，重复点击只提交一次并提示更新', async () => {
    const existing = checkIn()
    api.fetchCheckIns.mockResolvedValue([existing])
    api.fetchCheckInStats.mockResolvedValue({ checkInCount: 1, currentStreakDays: 1, totalDurationMinutes: 45 })
    let finishSubmit!: (value: LearningCheckIn) => void
    api.createCheckIn.mockImplementation(() => new Promise<LearningCheckIn>(resolve => { finishSubmit = resolve }))
    const wrapper = mount(CheckInPanel, {
      props: { courseId: 1, courseTitle: '剪纸入门', chapters, activeChapterId: 11 },
    })
    await flushPromises()

    expect((wrapper.find('select').element as HTMLSelectElement).value).toBe('10')
    expect((wrapper.find('input[type="number"]').element as HTMLInputElement).value).toBe('45')
    expect(wrapper.text()).toContain('今日已打卡')

    const submit = wrapper.find('button[type="submit"]')
    await submit.trigger('submit')
    await submit.trigger('submit')
    expect(api.createCheckIn).toHaveBeenCalledOnce()
    expect(api.createCheckIn).toHaveBeenCalledWith({
      courseId: 1,
      chapterId: 10,
      durationMinutes: 45,
      reflection: '已掌握基础折法',
    })

    finishSubmit(existing)
    await flushPromises()
    expect(wrapper.text()).toContain('今日打卡已更新')
  })

  it('服务端拒绝签发时展示真实原因，不生成前端证书', async () => {
    api.issueCertificate.mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: '尚有 2 个章节未完成' } },
    })
    const wrapper = mount(CertificatePanel, {
      props: { courseId: 1, courseTitle: '剪纸入门' },
      global: { stubs: { RouterLink: true } },
    })
    await flushPromises()

    const issue = wrapper.findAll('button').find(button => button.text() === '签发本课程结业证书')
    await issue!.trigger('click')
    await flushPromises()

    expect(api.issueCertificate).toHaveBeenCalledWith(1)
    expect(wrapper.text()).toContain('尚有 2 个章节未完成')
    expect(wrapper.text()).toContain('暂未取得结业证书')
    expect(wrapper.find('.certificate-item').exists()).toBe(false)
  })
})
