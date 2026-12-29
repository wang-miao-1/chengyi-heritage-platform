<script setup lang="ts">
import { computed, ref } from 'vue'
import { confirmState, resolveConfirm } from '@/composables/useConfirm'
import { useDialog } from '@/composables/useDialog'

const open = computed(() => confirmState.open)
const cancelRef = ref<HTMLButtonElement | null>(null)

const { containerRef } = useDialog({
  open,
  onClose: () => resolveConfirm(false),
  initialFocus: cancelRef,
})
</script>

<template>
  <Teleport to="body">
    <Transition name="confirm">
      <div v-if="confirmState.open" class="confirm-mask" @click.self="resolveConfirm(false)">
        <div
          ref="containerRef"
          class="confirm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="cy-confirm-title"
          aria-describedby="cy-confirm-desc"
          tabindex="-1"
        >
          <p class="confirm-eyebrow">确认 / CONFIRM</p>
          <h2 id="cy-confirm-title" class="confirm-title">{{ confirmState.title }}</h2>
          <p id="cy-confirm-desc" class="confirm-msg">{{ confirmState.message }}</p>
          <div class="confirm-actions">
            <button ref="cancelRef" type="button" class="confirm-cancel" @click="resolveConfirm(false)">
              {{ confirmState.cancelText }}
            </button>
            <button
              type="button"
              class="confirm-ok"
              :class="{ 'is-danger': confirmState.danger }"
              @click="resolveConfirm(true)"
            >
              {{ confirmState.confirmText }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.confirm-mask {
  position: fixed;
  inset: 0;
  z-index: 1100;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(18, 17, 13, 0.56);
  backdrop-filter: blur(4px);
}

.confirm {
  width: min(420px, 100%);
  padding: 30px 30px 24px;
  border: 1px solid var(--hair);
  border-radius: 2px;
  background: var(--paper);
  box-shadow: 0 24px 60px rgba(18, 17, 13, 0.24);
}

.confirm:focus {
  outline: none;
}

.confirm-eyebrow {
  margin: 0 0 14px;
  color: var(--gold-deep);
  font-family: "Cormorant Garamond", var(--sans);
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.24em;
  text-transform: uppercase;
}

.confirm-title {
  margin: 0;
  color: var(--ink);
  font-family: var(--serif);
  font-size: 22px;
  font-weight: 600;
  letter-spacing: 0.02em;
  line-height: 1.4;
}

.confirm-msg {
  margin: 12px 0 0;
  color: var(--ink-3);
  font-size: 14px;
  line-height: 1.85;
}

.confirm-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 20px;
  margin-top: 28px;
  padding-top: 18px;
  border-top: 1px solid var(--hair);
}

.confirm-cancel {
  border: 0;
  background: none;
  color: var(--ink-3);
  font-size: 13px;
  cursor: pointer;
  padding: 8px 0;
}

.confirm-cancel:hover {
  color: var(--ink);
}

.confirm-ok {
  min-width: 88px;
  padding: 10px 20px;
  border: 1px solid var(--ink);
  border-radius: 1px;
  background: var(--ink);
  color: var(--cream);
  font-size: 13px;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition:
    background-color var(--dur) ease,
    border-color var(--dur) ease,
    transform var(--dur) var(--ease-out);
}

.confirm-ok:hover {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.confirm-ok:active {
  transform: translateY(1px);
}

.confirm-ok.is-danger {
  border-color: var(--cinnabar);
  background: var(--cinnabar);
}

.confirm-ok.is-danger:hover {
  background: color-mix(in srgb, var(--cinnabar) 86%, #000);
}

.confirm-cancel:focus-visible,
.confirm-ok:focus-visible {
  outline: 2px solid var(--gold);
  outline-offset: 3px;
}

.confirm-enter-active,
.confirm-leave-active {
  transition: opacity 200ms ease;
}

.confirm-enter-active .confirm,
.confirm-leave-active .confirm {
  transition: transform 220ms var(--ease-out);
}

.confirm-enter-from,
.confirm-leave-to {
  opacity: 0;
}

.confirm-enter-from .confirm,
.confirm-leave-to .confirm {
  transform: translateY(8px) scale(0.985);
}

@media (max-width: 640px) {
  .confirm {
    padding: 24px 22px 20px;
  }

  .confirm-title {
    font-size: 20px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .confirm-enter-active,
  .confirm-leave-active,
  .confirm-enter-active .confirm,
  .confirm-leave-active .confirm {
    transition: none;
  }
}
</style>
