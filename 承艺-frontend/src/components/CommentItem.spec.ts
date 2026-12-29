import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import CommentItem from './CommentItem.vue'
import type { CommentNode } from '@/api/community'

function comment(overrides: Partial<CommentNode> = {}): CommentNode {
  return {
    id: 1,
    targetType: 'POST',
    targetId: 10,
    userId: 20,
    content: '根评论',
    likeCount: 0,
    createdAt: '2026-01-01T00:00:00',
    userNickname: '学习者',
    children: [],
    ...overrides,
  }
}

describe('CommentItem', () => {
  it('递归渲染回复并向上传递回复事件', async () => {
    const nested = comment({ id: 2, parentId: 1, content: '嵌套回复' })
    const root = comment({ children: [nested] })
    const wrapper = mount(CommentItem, {
      props: { comment: root, currentUserId: 20, isAdmin: false },
    })

    expect(wrapper.text()).toContain('根评论')
    expect(wrapper.text()).toContain('嵌套回复')
    const child = wrapper.findAllComponents(CommentItem).find((item) => item.props('comment').id === 2)
    expect(child).toBeDefined()
    await child!.find('.actions button').trigger('click')
    expect(child!.emitted('reply')?.[0]?.[0]).toMatchObject({ id: 2 })
  })

  it('只允许作者或管理员看到删除入口', () => {
    const root = comment()
    const stranger = mount(CommentItem, {
      props: { comment: root, currentUserId: 99, isAdmin: false },
    })
    const admin = mount(CommentItem, {
      props: { comment: root, currentUserId: 99, isAdmin: true },
    })

    expect(stranger.text()).not.toContain('删除')
    expect(admin.text()).toContain('删除')
  })
})
