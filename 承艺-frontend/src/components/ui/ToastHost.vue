<script setup lang="ts">
import { useToast } from '@/composables/useToast'

const { items, dismiss } = useToast()
</script>

<template>
  <Teleport to="body">
    <div class="toast-host" role="status" aria-live="polite">
      <TransitionGroup name="toast">
        <button
          v-for="item in items"
          :key="item.id"
          type="button"
          class="toast"
          :class="item.type"
          @click="dismiss(item.id)"
        >
          {{ item.message }}
        </button>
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
  max-width: min(360px, calc(100vw - 32px));
  flex-direction: column;
  gap: 10px;
  pointer-events: none;
}

.toast {
  pointer-events: auto;
  padding: 12px 16px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--dai);
  border-radius: var(--radius-xs);
  background: var(--paper);
  box-shadow: var(--shadow-lift);
  color: var(--ink);
  font-size: var(--fs-sm);
  line-height: 1.6;
  text-align: left;
  cursor: pointer;
}

.toast.success {
  border-left-color: #4f7a5b;
}

.toast.error {
  border-left-color: var(--cinnabar);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity var(--dur) var(--ease-out), transform var(--dur) var(--ease-out);
}

.toast-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.toast-leave-to {
  opacity: 0;
  transform: translateX(12px);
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
