<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { Canvas, FabricImage } from 'fabric'

const props = defineProps<{ practiceUrl: string; standardUrl: string }>()
const canvasElement = ref<HTMLCanvasElement | null>(null)
// 默认 0：先完整显示练习图，由用户拖动滑块自行叠出标准图做比对
const opacity = ref(0)
const error = ref('')
let canvas: Canvas | null = null
let standard: FabricImage | null = null
let generation = 0

async function load() {
  if (!canvas) return
  const current = ++generation
  error.value = ''
  standard = null
  canvas.clear()
  canvas.backgroundColor = '#f5f0e7'
  try {
    const [practiceImage, standardImage] = await Promise.all([
      FabricImage.fromURL(props.practiceUrl),
      FabricImage.fromURL(props.standardUrl),
    ])
    if (current !== generation || !canvas) return
    const width = 640
    const height = 480
    canvas.setDimensions({ width, height })
    for (const image of [practiceImage, standardImage]) {
      const scale = Math.min(width / image.width, height / image.height)
      image.scale(scale)
      image.set({
        left: (width - image.getScaledWidth()) / 2,
        top: (height - image.getScaledHeight()) / 2,
        selectable: false,
        evented: false,
      })
    }
    standardImage.set({ opacity: opacity.value / 100 })
    canvas.add(practiceImage)
    canvas.add(standardImage)
    standard = standardImage
    canvas.renderAll()
  } catch {
    if (current === generation) error.value = '标准图或练习图加载失败，请检查档案封面是否可访问'
  }
}

watch(opacity, (value) => {
  if (standard && canvas) {
    standard.set({ opacity: value / 100 })
    canvas.renderAll()
  }
})
watch(() => [props.practiceUrl, props.standardUrl], () => void load())

onMounted(async () => {
  await nextTick()
  if (canvasElement.value) {
    canvas = new Canvas(canvasElement.value, { width: 640, height: 480, selection: false })
    await load()
  }
})
onUnmounted(() => {
  generation += 1
  if (canvas) void canvas.dispose()
  canvas = null
})
</script>

<template>
  <div class="overlay-block">
    <div class="overlay-title"><h3>练习图 / 标准图叠加</h3><span>标准图来自当前档案真实封面</span></div>
    <div class="fabric-wrap"><canvas ref="canvasElement" /></div>
    <div class="compare">
      <div class="compare-head">
        <span>标准图叠加</span>
        <strong>{{ opacity }}%</strong>
      </div>
      <input
        v-model.number="opacity"
        class="compare-range"
        type="range"
        min="0"
        max="100"
        aria-label="标准图叠加透明度"
        :style="{ '--fill': opacity + '%' }"
      />
      <p class="compare-hint">0% 只看练习图，向右拖动逐步叠出标准图，方便对齐纹样与刀口细节。</p>
    </div>
    <p v-if="error" class="overlay-error">{{ error }}</p>
  </div>
</template>

<style scoped>
.overlay-block { margin: 24px 0; }
.overlay-title { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.overlay-title h3 { margin: 0 0 10px; }
.overlay-title span { color: var(--dai-soft); font-size: 11px; }
.fabric-wrap { width: 100%; overflow: hidden; background: #f5f0e7; }
.fabric-wrap :deep(.canvas-container) { max-width: 100%; margin: 0 auto; }
.fabric-wrap canvas { max-width: 100%; height: auto !important; }
.compare { margin-top: 14px; }
.compare-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; color: var(--dai-soft); font-size: 12px; letter-spacing: 0.04em; }
.compare-head strong { color: var(--cinnabar); font-family: var(--serif); font-size: 15px; font-weight: 500; }
.compare-range { width: 100%; height: 18px; margin: 0; cursor: pointer; }
/* 自定义滑块：一条细线 + 朱砂色进度，避免原生控件在我们这套版式里显得突兀 */
.compare-range {
  -webkit-appearance: none;
  appearance: none;
  background: transparent;
}
.compare-range::-webkit-slider-runnable-track {
  height: 2px;
  border-radius: 2px;
  background: linear-gradient(to right, var(--cinnabar) var(--fill), var(--line) var(--fill));
}
.compare-range::-webkit-slider-thumb {
  width: 14px;
  height: 14px;
  margin-top: -6px;
  -webkit-appearance: none;
  appearance: none;
  border: 2px solid var(--paper);
  border-radius: 50%;
  background: var(--cinnabar);
  box-shadow: 0 1px 4px rgba(38, 34, 28, 0.28);
}
.compare-range::-moz-range-track { height: 2px; border-radius: 2px; background: var(--line); }
.compare-range::-moz-range-progress { height: 2px; border-radius: 2px; background: var(--cinnabar); }
.compare-range::-moz-range-thumb {
  width: 14px;
  height: 14px;
  border: 2px solid var(--paper);
  border-radius: 50%;
  background: var(--cinnabar);
}
.compare-hint { margin: 6px 0 0; color: var(--dai-soft); font-size: 11px; line-height: 1.6; }
.overlay-error { color: var(--cinnabar); font-size: 12px; }
</style>
