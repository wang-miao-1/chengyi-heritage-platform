<script setup lang="ts">
import type { AdminUser } from '@/api/admin'
import { formatDate, totalPages } from './shared'

defineProps<{
  users: AdminUser[]
  page: number
  total: number
  acting: string
}>()

const emit = defineEmits<{
  (e: 'page', next: number): void
  (e: 'change-role', user: AdminUser, event: Event): void
  (e: 'toggle', user: AdminUser): void
}>()

const statusText: Record<string, string> = {
  DRAFT: '草稿', PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回',
  PUBLISHED: '已公开', HIDDEN: '已隐藏', ACTIVE: '正常', INACTIVE: '已停用',
  RUNNING: '执行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消',
}
</script>

<template>
  <div v-if="!users.length" class="cy-card state">暂无用户记录。</div>
  <div v-else class="cy-card table-wrap">
    <table>
      <thead><tr><th>用户</th><th>手机号</th><th>角色</th><th>状态</th><th>注册时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="user in users" :key="user.id">
        <td><strong>{{ user.nickname || '未设置昵称' }}</strong><small>ID {{ user.id }}</small></td>
        <td>{{ user.phone }}</td>
        <td><select :value="user.role" :disabled="acting === `user-role-${user.id}`" @change="emit('change-role', user, $event)">
          <option value="LEARNER">学员</option><option value="MASTER">传承人</option><option value="ADMIN">管理员</option>
        </select></td>
        <td><span class="badge" :class="user.status.toLowerCase()">{{ statusText[user.status] }}</span></td>
        <td>{{ formatDate(user.createdAt) }}</td>
        <td><button class="cy-btn" :class="{ danger: user.status === 'ACTIVE' }" type="button" :disabled="acting === `user-status-${user.id}`" @click="emit('toggle', user)">{{ user.status === 'ACTIVE' ? '停用' : '恢复' }}</button></td>
      </tr></tbody>
    </table>
  </div>
  <nav class="pager"><button class="cy-btn" :disabled="page <= 1" @click="emit('page', page - 1)">上一页</button><span>{{ page }} / {{ totalPages(total) }} · 共 {{ total }} 条</span><button class="cy-btn" :disabled="page >= totalPages(total)" @click="emit('page', page + 1)">下一页</button></nav>
</template>

<style scoped>
.state { min-height: 180px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 14px; color: var(--dai-soft); }
.table-wrap { overflow-x: auto; padding: 0; }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th { padding: 13px 14px; background: #f1eee7; color: var(--dai-soft); text-align: left; font-weight: 500; white-space: nowrap; }
td { padding: 13px 14px; border-top: 1px solid var(--line); vertical-align: middle; }
td strong { display: block; }
td small { display: block; margin-top: 4px; color: var(--dai-soft); }
select { box-sizing: border-box; border: 1px solid var(--line); background: #fff; color: var(--ink); border-radius: 0; font: inherit; min-height: 34px; padding: 5px 9px; }
select:focus { outline: 1px solid var(--dai); border-color: var(--dai); }
.badge { display: inline-block; padding: 3px 8px; border: 1px solid var(--line); color: var(--dai-soft); font-size: 12px; white-space: nowrap; }
.badge.active, .badge.approved, .badge.published, .badge.success { border-color: var(--dai); color: var(--dai); }
.badge.pending, .badge.running { border-color: #b78945; color: #967038; }
.badge.inactive, .badge.rejected, .badge.failed, .badge.hidden { border-color: var(--cinnabar); color: var(--cinnabar); }
.cy-btn.danger, .cy-btn-solid.danger { border-color: var(--cinnabar); color: var(--cinnabar); }
.pager { display: flex; align-items: center; justify-content: center; gap: 13px; margin-top: 17px; color: var(--dai-soft); font-size: 12px; }
.pager .cy-btn { cursor: pointer; }
.pager button:disabled { opacity: .4; cursor: not-allowed; }
</style>
