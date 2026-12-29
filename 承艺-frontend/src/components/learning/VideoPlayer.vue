<script setup lang="ts">
import { ref } from 'vue'

const props = defineProps<{
  chapterId: number
  src?: string
  initialPosition?: number
}>()

const emit = defineEmits<{
  timeupdate: [position: number]
  pause: [position: number]
  ended: []
}>()

const videoElement = ref<HTMLVideoElement | null>(null)

/** 元数据就绪后恢复到上次播放位置，避免用户重新找进度。 */
function restorePosition() {
  const el = videoElement.value
  if (!el) return
  const position = Math.max(0, props.initialPosition ?? 0)
  if (position > 0 && Number.isFinite(el.duration) && position < el.duration) {
    el.currentTime = position
  }
}

function handleTimeUpdate() {
  emit('timeupdate', Math.floor(videoElement.value?.currentTime ?? 0))
}

function handlePause() {
  emit('pause', Math.floor(videoElement.value?.currentTime ?? 0))
}
</script>

<template>
  <div class="player-shell">
    <video
      v-if="src"
      ref="videoElement"
      class="course-video"
      controls
      playsinline
      preload="metadata"
      :src="src"
      :aria-label="`第 ${chapterId} 章课程视频`"
      @loadedmetadata="restorePosition"
      @timeupdate="handleTimeUpdate"
      @pause="handlePause"
      @ended="emit('ended')"
    >
      您的浏览器不支持视频播放。
    </video>
    <div v-else class="no-video">本章节暂未上传视频，可阅读下方课程正文。</div>
  </div>
</template>

<style scoped>
.player-shell {
  overflow: hidden;
  background: #111;
  border-radius: 4px;
}

.course-video {
  display: block;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #111;
}

.no-video {
  padding: 48px 20px;
  color: #ddd;
  text-align: center;
  font-size: 14px;
}
</style>
