<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'
import { RouterView } from 'vue-router'
import ConfirmDialog from '@/components/ConfirmDialog.vue'

// 懒加载图片加载完成后淡入；失败时也恢复可见，避免占位被隐藏
function markLoaded(event: Event) {
  const target = event.target
  if (target instanceof HTMLImageElement && target.loading === 'lazy') {
    target.classList.add('is-loaded')
  }
}

onMounted(() => {
  document.addEventListener('load', markLoaded, true)
  document.addEventListener('error', markLoaded, true)
})

onUnmounted(() => {
  document.removeEventListener('load', markLoaded, true)
  document.removeEventListener('error', markLoaded, true)
})
</script>

<template>
  <div class="app-shell">
    <RouterView />
    <ConfirmDialog />
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
}
</style>
