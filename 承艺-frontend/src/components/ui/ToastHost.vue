<script setup lang="ts">
import { useToast } from '@/composables/useToast'

const { items, dismiss } = useToast()
</script>

<template>
  <Teleport to="body">
    <div class="toast-host" role="status" aria-live="polite">
      <TransitionGroup name="toast">
        <div
          v-for="item in items"
          :key="item.id"
          class="toast"
          :class="item.type"
          role="alert"
        >
          <span class="toast-icon" aria-hidden="true">
            <svg v-if="item.type === 'success'" viewBox="0 0 20 20" fill="none">
              <path d="M4.5 10.5L8.2 14.2L15.5 6.8" stroke="currentColor" stroke-width="1.8" stroke-linecap="square" />
            </svg>
            <svg v-else-if="item.type === 'error'" viewBox="0 0 20 20" fill="none">
              <path d="M10 5.5V11M10 14.2V14.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="square" />
              <circle cx="10" cy="10" r="7.5" stroke="currentColor" stroke-width="1.3" />
            </svg>
            <svg v-else viewBox="0 0 20 20" fill="none">
              <circle cx="10" cy="10" r="7.5" stroke="currentColor" stroke-width="1.3" />
              <path d="M10 9V14M10 6.2V6.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="square" />
            </svg>
          </span>
          <span class="toast-text">{{ item.message }}</span>
          <button
            type="button"
            class="toast-close"
            aria-label="关闭提示"
            @click="dismiss(item.id)"
          >
            <svg viewBox="0 0 16 16" fill="none" aria-hidden="true">
              <path d="M4 4L12 12M12 4L4 12" stroke="currentColor" stroke-width="1.4" />
            </svg>
          </button>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-host {
  position: fixed;
  right: 20px;
  bottom: 24px;
  z-index: var(--z-toast);
  display: flex;
  max-width: min(380px, calc(100vw - 32px));
  flex-direction: column;
  gap: 10px;
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  pointer-events: auto;
  padding: 13px 14px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--dai);
  border-radius: var(--radius-xs);
  background: var(--surface-elevated);
  box-shadow: var(--shadow-lift);
  color: var(--ink);
  font-size: var(--fs-sm);
  line-height: 1.55;
  text-align: left;
}

.toast.success {
  border-left-color: var(--jade);
}

.toast.success .toast-icon {
  color: var(--jade);
}

.toast.error {
  border-left-color: var(--cinnabar);
}

.toast.error .toast-icon {
  color: var(--cinnabar);
}

.toast.info .toast-icon {
  color: var(--dai);
}

.toast-icon {
  display: inline-flex;
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-top: 1px;
}

.toast-icon svg {
  width: 100%;
  height: 100%;
}

.toast-text {
  flex: 1;
  min-width: 0;
  word-break: break-word;
}

.toast-close {
  display: inline-flex;
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--dai-soft);
  cursor: pointer;
}

.toast-close:hover {
  color: var(--ink);
}

.toast-close svg {
  width: 12px;
  height: 12px;
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity var(--dur) var(--ease-out), transform var(--dur) var(--ease-out);
}

.toast-enter-from {
  opacity: 0;
  transform: translateY(10px) scale(0.98);
}

.toast-leave-to {
  opacity: 0;
  transform: translateX(14px);
}

@media (max-width: 640px) {
  .toast-host {
    right: 12px;
    bottom: 16px;
    left: 12px;
    max-width: none;
  }
}
</style>
