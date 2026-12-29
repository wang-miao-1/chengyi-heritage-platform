<script setup lang="ts">
import type { Archive } from '@/api/archive'
defineProps<{ archives: Archive[]; modelValue: number | null; disabled?: boolean; required?: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: number | null] }>()
function update(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  emit('update:modelValue', value ? Number(value) : null)
}
</script>

<template>
  <select class="input" :value="modelValue ?? ''" :disabled="disabled" :required="required" @change="update">
    <option value="">不指定档案（通用分析）</option>
    <option v-for="item in archives" :key="item.id" :value="item.id">{{ item.name }} · {{ item.craftType }}</option>
  </select>
</template>

<style scoped>
.input { width: 100%; min-height: 40px; padding: 8px 10px; border: 1px solid var(--line); background: #fff; color: var(--ink); box-sizing: border-box; }
</style>
