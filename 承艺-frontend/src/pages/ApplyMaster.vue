<script setup lang="ts">
import axios from 'axios'
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { applyMaster, myApplications, type MasterApplication } from '@/api/master-application'
import { fetchCraftTypes } from '@/api/category'
import RepresentativeWorkPicker from '@/components/master/RepresentativeWorkPicker.vue'
import PageHero from '@/components/PageHero.vue'
import CySkeleton from '@/components/ui/CySkeleton.vue'

const loading = ref(false)
const submitting = ref(false)
const successMsg = ref('')
const errorMsg = ref('')
const realName = ref('')
const craftType = ref('')
const bio = ref('')
const workIds = ref<number[]>([])
const imageFileIds = ref<number[]>([])
const pickerKey = ref(0)
const myApps = ref<MasterApplication[]>([])
const craftTypes = ref<string[]>([])
const statusText = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过' }

async function loadMyApps() {
  loading.value = true
  try {
    myApps.value = await myApplications()
  } catch {
    myApps.value = []
  } finally {
    loading.value = false
  }
}

async function submit() {
  errorMsg.value = ''
  successMsg.value = ''
  if (!realName.value.trim()) {
    errorMsg.value = '请填写真实姓名'
    return
  }
  if (!craftType.value) {
    errorMsg.value = '请选择工艺类别'
    return
  }
  submitting.value = true
  try {
    await applyMaster({
      realName: realName.value.trim(),
      craftType: craftType.value,
      bio: bio.value.trim() || undefined,
      workIds: workIds.value,
      imageFileIds: imageFileIds.value,
    })
    successMsg.value = '申请已提交，请等待审核'
    realName.value = ''
    craftType.value = ''
    bio.value = ''
    workIds.value = []
    imageFileIds.value = []
    pickerKey.value += 1
    await loadMyApps()
  } catch (error) {
    errorMsg.value = axios.isAxiosError(error)
      ? error.response?.data?.message ?? '提交失败'
      : '提交失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

async function loadCraftTypes() {
  try {
    craftTypes.value = await fetchCraftTypes()
  } catch {
    craftTypes.value = []
  }
}

onMounted(() => {
  void loadMyApps()
  void loadCraftTypes()
})
</script>

<template>
  <div class="apply-page">
    <PageHero
      eyebrow="申请 / APPLY"
      title="成为传承人"
      description="如果你在某门非遗技艺上有深厚造诣，欢迎申请成为传承人，参与课程建设与社区指导。"
    />

    <div class="cy-container page-body">
      <section class="form-section" aria-labelledby="apply-form-title">
        <header class="section-head">
          <span class="seq" aria-hidden="true">01</span>
          <h2 id="apply-form-title">填写申请信息</h2>
        </header>

        <div class="field">
          <label for="apply-real-name">真实姓名 <span class="req" aria-hidden="true">*</span></label>
          <input id="apply-real-name" v-model="realName" type="text" maxlength="50" placeholder="请输入真实姓名" />
        </div>
        <div class="field">
          <label for="apply-craft-type">工艺类别 <span class="req" aria-hidden="true">*</span></label>
          <select id="apply-craft-type" v-model="craftType">
            <option value="">请选择</option>
            <option v-for="item in craftTypes" :key="item" :value="item">{{ item }}</option>
          </select>
        </div>
        <div class="field">
          <label for="apply-bio">个人简介</label>
          <textarea id="apply-bio" v-model="bio" rows="4" maxlength="1000" placeholder="介绍你的学艺经历、擅长领域等" />
        </div>
        <div class="field">
          <span class="field-label">代表作品</span>
          <div class="picker-shell">
            <RepresentativeWorkPicker :key="pickerKey" v-model:work-ids="workIds" v-model:image-file-ids="imageFileIds" />
          </div>
          <p class="hint">可选择自己已上传的作品，也可直接上传图片，无需填写链接。</p>
        </div>

        <p v-if="errorMsg" class="notice err" role="alert">{{ errorMsg }}</p>
        <p v-if="successMsg" class="notice ok" role="status">{{ successMsg }}</p>

        <div class="form-actions">
          <button class="btn-ink" type="button" :disabled="submitting" @click="submit">
            {{ submitting ? '提交中…' : '提交申请' }}
          </button>
          <RouterLink to="/me" class="text-btn">返回个人中心</RouterLink>
        </div>
      </section>

      <section class="history-section" aria-labelledby="apply-history-title">
        <header class="section-head">
          <span class="seq" aria-hidden="true">02</span>
          <h2 id="apply-history-title">我的申请记录</h2>
        </header>
        <CySkeleton v-if="loading" variant="rows" :count="3" />
        <div v-else-if="myApps.length === 0" class="state">暂无申请记录。</div>
        <ul v-else class="app-list">
          <li v-for="app in myApps" :key="app.id" class="app-row">
            <div class="app-main">
              <h3>{{ app.craftType }}</h3>
              <p>{{ new Date(app.createdAt).toLocaleString('zh-CN') }}</p>
              <p v-if="app.reviewRemark" class="remark">审核意见：{{ app.reviewRemark }}</p>
            </div>
            <span class="status" :class="app.status.toLowerCase()">{{ statusText[app.status] }}</span>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
.apply-page {
  background: transparent;
}

.page-body {
  padding-block: clamp(64px, 6vw, 88px) clamp(64px, 8vw, 96px);
}

/* 分组标题：金色序号 + 衬线标题，仅以发丝线分区 */
.section-head {
  display: flex;
  align-items: baseline;
  gap: 18px;
  padding: 24px 0 18px;
  border-bottom: 1px solid var(--hair);
}

.seq {
  color: var(--gold-deep);
  font-family: "Cormorant Garamond", var(--serif);
  font-size: 22px;
  font-weight: 600;
  letter-spacing: 0.08em;
  line-height: 1;
}

.section-head h2 {
  margin: 0;
  font-family: var(--serif);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.03em;
}

.field {
  padding-block: 22px;
  border-bottom: 1px solid var(--hair);
}

.field label,
.field-label {
  display: block;
  margin-bottom: 10px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.16em;
}

.field .req {
  color: var(--cinnabar);
}

.field input,
.field select,
.field textarea {
  width: 100%;
  padding: 0 2px 10px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  border-radius: 0;
  background: transparent;
  color: var(--ink);
  font-family: inherit;
  font-size: 15px;
  line-height: 1.7;
  outline-offset: 4px;
  transition: border-color var(--dur) ease;
}

.field textarea {
  min-height: 96px;
  padding-top: 2px;
  resize: vertical;
}

.field select {
  padding-right: 22px;
  appearance: none;
  background-image:
    linear-gradient(45deg, transparent 50%, var(--ink-3) 50%),
    linear-gradient(135deg, var(--ink-3) 50%, transparent 50%);
  background-position: calc(100% - 9px) calc(100% - 15px), calc(100% - 4px) calc(100% - 15px);
  background-size: 5px 5px, 5px 5px;
  background-repeat: no-repeat;
}

.field input::placeholder,
.field textarea::placeholder {
  color: rgba(38, 34, 28, 0.32);
}

.field input:focus-visible,
.field select:focus-visible,
.field textarea:focus-visible {
  border-bottom-color: var(--gold);
}

.field .hint {
  margin: 12px 0 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

/* 代表作选择：细发丝线 + 2px 圆角，去掉卡片感 */
.picker-shell :deep(.picker-head) {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.06em;
}

.picker-shell :deep(.picker-head strong) {
  color: var(--gold-deep);
  font-weight: 600;
  letter-spacing: 0.12em;
  white-space: nowrap;
}

.picker-shell :deep(.work-grid) {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(120px, 1fr));
  gap: 10px;
}

.picker-shell :deep(.work-option) {
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: transparent;
  transition: border-color var(--dur) ease;
}

.picker-shell :deep(.work-option:hover) {
  border-color: var(--gold);
}

.picker-shell :deep(.work-option.selected) {
  border-color: var(--gold);
}

.picker-shell :deep(.work-option img) {
  border-radius: 1px;
}

.picker-shell :deep(.work-option .image-placeholder) {
  display: grid;
  aspect-ratio: 1;
  place-items: center;
  padding: 8px;
  background: repeating-linear-gradient(45deg, #f1ebdf, #f1ebdf 8px, #eae2d2 8px, #eae2d2 16px);
  color: var(--ink-3);
  font-size: 11px;
  line-height: 1.6;
  text-align: center;
  white-space: normal;
}

.picker-shell :deep(.work-option span) {
  color: var(--ink);
  font-size: 12px;
}

.picker-shell :deep(.work-option i) {
  color: var(--ink-3);
  font-size: 11px;
}

.picker-shell :deep(.work-option.selected i) {
  color: var(--gold-deep);
}

.picker-shell :deep(.upload-btn) {
  margin-top: 16px;
  padding: 10px 16px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.08em;
  transition: border-color var(--dur) ease, color var(--dur) ease;
}

.picker-shell :deep(.upload-btn:hover) {
  border-color: var(--gold);
  color: var(--gold-deep);
}

.picker-shell :deep(.upload-btn.disabled) {
  opacity: 0.55;
  cursor: not-allowed;
}

.picker-shell :deep(.upload-item img),
.picker-shell :deep(.upload-item button) {
  border-radius: 2px;
}

.picker-shell :deep(.hint) {
  color: var(--ink-3);
  font-size: 12px;
}

.picker-shell :deep(.error) {
  margin: 12px 0 0;
  color: var(--cinnabar);
  font-size: 12px;
}

/* 提示：细线 + 左侧 2px 强调，不使用填充色块 */
.notice {
  margin: 20px 0 0;
  padding: 10px 14px;
  border: 1px solid var(--hair);
  border-left: 2px solid var(--gold);
  border-radius: 2px;
  font-size: 12px;
  letter-spacing: 0.04em;
  line-height: 1.7;
}

.notice.err {
  border-left-color: var(--cinnabar);
  color: var(--cinnabar);
}

.notice.ok {
  border-left-color: #567f63;
  color: #567f63;
}

.form-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px 28px;
  padding-top: 28px;
}

.btn-ink {
  display: inline-flex;
  min-height: 46px;
  align-items: center;
  justify-content: center;
  padding: 0 46px;
  border: 1px solid var(--ink);
  border-radius: 0;
  background: var(--ink);
  color: var(--cream);
  cursor: pointer;
  font-size: 12px;
  letter-spacing: 0.2em;
  transition: background-color var(--dur) ease, border-color var(--dur) ease;
}

.btn-ink:hover:not(:disabled) {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.btn-ink:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.text-btn {
  padding: 0 0 4px;
  border: 0;
  border-bottom: 1px solid var(--hair);
  background: none;
  color: var(--ink-3);
  font-size: 12px;
  letter-spacing: 0.12em;
  text-decoration: none;
  transition: color var(--dur) ease, border-color var(--dur) ease;
}

.text-btn:hover {
  border-bottom-color: var(--gold);
  color: var(--gold-deep);
}

/* 申请记录：发丝线行 */
.history-section {
  margin-top: clamp(64px, 7vw, 88px);
  border-top: 1px solid var(--hair);
}

.app-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.app-row {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 20px 0;
  border-bottom: 1px solid var(--hair);
}

.app-main {
  flex: 1;
  min-width: 0;
}

.app-main h3 {
  margin: 0 0 5px;
  font-family: var(--serif);
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.app-main p {
  margin: 0;
  color: var(--ink-3);
  font-size: 12px;
  line-height: 1.7;
}

.app-main .remark {
  color: var(--cinnabar);
}

.status {
  padding: 4px 10px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  color: var(--ink-3);
  font-size: 11px;
  letter-spacing: 0.12em;
  white-space: nowrap;
}

.status.pending {
  border-color: rgba(183, 137, 69, 0.45);
  color: var(--gold-deep);
}

.status.approved {
  border-color: rgba(86, 127, 99, 0.42);
  color: #567f63;
}

.status.rejected {
  border-color: rgba(166, 75, 60, 0.4);
  color: var(--cinnabar);
}

.state {
  display: flex;
  min-height: 140px;
  align-items: center;
  justify-content: center;
  border-bottom: 1px solid var(--hair);
  color: var(--ink-3);
  font-size: 13px;
}

@media (max-width: 900px) {
  .picker-shell :deep(.work-grid) {
    grid-template-columns: repeat(auto-fill, minmax(104px, 1fr));
  }
}

@media (max-width: 640px) {
  .page-body {
    padding-block: 40px 64px;
  }

  .section-head {
    gap: 12px;
    padding: 20px 0 15px;
  }

  .seq {
    font-size: 19px;
  }

  .section-head h2 {
    font-size: 18px;
  }

  .field {
    padding-block: 18px;
  }

  .form-actions {
    gap: 14px;
  }

  .btn-ink {
    width: 100%;
  }

  .app-row {
    flex-wrap: wrap;
    gap: 10px 16px;
  }
}
</style>
