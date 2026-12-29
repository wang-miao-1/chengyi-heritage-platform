import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ArchiveManager from './ArchiveManager.vue'
import type { Archive } from '@/api/archive'

const api = vi.hoisted(() => ({
  createArchive: vi.fn(),
  deleteArchive: vi.fn(),
  fetchArchive: vi.fn(),
  fetchArchiveCategories: vi.fn(),
  fetchArchiveTags: vi.fn(),
  fetchMyArchives: vi.fn(),
  submitArchive: vi.fn(),
  updateArchive: vi.fn(),
}))

const categoryApi = vi.hoisted(() => ({ fetchCraftTypes: vi.fn() }))

vi.mock('@/api/archive', () => api)
vi.mock('@/api/work', () => ({ uploadFile: vi.fn() }))
// 技艺类型来自后台分类接口；restoreMocks 会清空工厂里的实现，故在 beforeEach 中重新给定
vi.mock('@/api/category', () => categoryApi)

function archive(overrides: Partial<Archive> = {}): Archive {
  return {
    id: 1,
    name: '剪纸档案',
    craftType: '剪纸',
    categoryId: 1,
    categoryName: '传统美术',
    intro: '档案简介',
    richContent: '<p>正文</p>',
    history: '历史',
    toolsMaterial: '剪刀、红纸',
    region: '江苏',
    heritageLevel: '国家级',
    coverUrl: null,
    coverVideoUrl: null,
    galleryUrls: [],
    videoClips: [],
    tags: ['剪纸'],
    masterId: 7,
    master: null,
    status: 'DRAFT',
    reviewRemark: null,
    viewCount: 0,
    createdBy: 7,
    createdAt: '2026-01-01T00:00:00',
    updatedAt: null,
    steps: [{ seq: 1, title: '折叠', content: '沿中线折叠', startSeconds: null, endSeconds: null, mediaFileId: null, mediaUrl: null }],
    ...overrides,
  }
}

async function mountManager() {
  const wrapper = mount(ArchiveManager, { global: { stubs: { RouterLink: true } } })
  await flushPromises()
  return wrapper
}

describe('ArchiveManager', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.fetchMyArchives.mockResolvedValue({ records: [], total: 0, page: 1, size: 12 })
    api.fetchArchiveCategories.mockResolvedValue([{ id: 1, parentId: null, name: '传统美术', level: 1, children: [] }])
    api.fetchArchiveTags.mockResolvedValue([{ id: 1, name: '剪纸' }])
    api.createArchive.mockResolvedValue(archive())
    api.updateArchive.mockResolvedValue(archive())
    api.submitArchive.mockResolvedValue(archive({ status: 'PENDING' }))
    categoryApi.fetchCraftTypes.mockResolvedValue(['剪纸', '刺绣'])
  })

  it('新建档案时提交分类、标签和连续工序', async () => {
    const wrapper = await mountManager()
    await wrapper.find('.toolbar > button').trigger('click')

    await wrapper.find('.form-grid input').setValue('新剪纸档案')
    const categorySelect = wrapper.findAll('select').find(select => select.find('option[value="1"]').exists())
    expect(categorySelect).toBeDefined()
    await categorySelect!.setValue('1')
    await wrapper.find('textarea').setValue('完整档案简介')
    await wrapper.find('.repeat-card input').setValue('准备纸张')
    const save = wrapper.findAll('button').find(button => button.text() === '保存草稿')
    await save!.trigger('click')
    await flushPromises()

    expect(api.createArchive).toHaveBeenCalledOnce()
    expect(api.createArchive.mock.calls[0][0]).toMatchObject({
      name: '新剪纸档案',
      categoryId: 1,
      intro: '完整档案简介',
      tags: [],
      steps: [{ seq: 1, title: '准备纸张' }],
    })
  })

  it('重复点击提审只发送一次请求', async () => {
    const existing = archive()
    api.fetchMyArchives.mockResolvedValue({ records: [existing], total: 1, page: 1, size: 12 })
    let finishSubmit!: (value: Archive) => void
    api.submitArchive.mockImplementation(() => new Promise<Archive>(resolve => { finishSubmit = resolve }))
    const wrapper = await mountManager()
    const submit = wrapper.findAll('button').find(button => button.text() === '提审')

    await submit!.trigger('click')
    await submit!.trigger('click')

    expect(api.submitArchive).toHaveBeenCalledOnce()
    finishSubmit(archive({ status: 'PENDING' }))
    await flushPromises()
  })

  it('加载完整详情并支持保存后提审', async () => {
    const existing = archive()
    api.fetchMyArchives.mockResolvedValue({ records: [existing], total: 1, page: 1, size: 12 })
    api.fetchArchive.mockResolvedValue(existing)
    const wrapper = await mountManager()

    const edit = wrapper.findAll('button').find(button => button.text() === '编辑')
    await edit!.trigger('click')
    await flushPromises()
    expect(wrapper.find('.editor').exists()).toBe(true)
    expect(api.fetchArchive).toHaveBeenCalledWith(1)

    const saveAndSubmit = wrapper.findAll('button').find(button => button.text() === '保存并提交审核')
    await saveAndSubmit!.trigger('click')
    await flushPromises()

    expect(api.updateArchive).toHaveBeenCalledWith(1, expect.objectContaining({
      name: '剪纸档案',
      richContent: '<p>正文</p>',
      steps: [expect.objectContaining({ seq: 1, title: '折叠' })],
    }))
    expect(api.submitArchive).toHaveBeenCalledWith(1)
  })
})
