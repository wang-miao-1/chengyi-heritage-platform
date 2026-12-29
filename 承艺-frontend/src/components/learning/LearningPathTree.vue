<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import type { LearningPathNode } from '@/api/course'

defineOptions({ name: 'LearningPathTree' })
const props = defineProps<{ nodes: LearningPathNode[]; parentId?: number }>()
const children = computed(() => props.nodes
  .filter((node) => props.parentId ? node.prerequisiteId === props.parentId : !node.prerequisiteId)
  .sort((a, b) => a.seq - b.seq || a.id - b.id))
</script>

<template>
  <ul class="path-tree">
    <li v-for="node in children" :key="node.id" :class="{ completed: node.completed, locked: !node.unlocked }">
      <div class="node">
        <span class="node-light">{{ node.completed ? '✓' : node.unlocked ? '●' : '◇' }}</span>
        <div class="node-body">
          <div class="node-title"><h3>{{ node.title }}</h3><span>{{ node.completed ? '已完成' : node.unlocked ? '可学习' : '待解锁' }}</span></div>
          <p>{{ node.description || node.courseTitle }}</p>
          <RouterLink v-if="node.unlocked" :to="`/courses/${node.courseId}`">{{ node.completed ? '复习课程' : '进入课程' }} →</RouterLink>
          <small v-else>完成前置节点后点亮</small>
        </div>
      </div>
      <LearningPathTree :nodes="nodes" :parent-id="node.id" />
    </li>
  </ul>
</template>

<style scoped>
.path-tree { margin: 0; padding: 0 0 0 12px; list-style: none; }
.path-tree .path-tree { margin-left: 20px; padding-left: 28px; border-left: 1px solid var(--line); }
li { position: relative; padding: 10px 0; }
.path-tree .path-tree > li::before { content: ''; position: absolute; left: -29px; top: 39px; width: 28px; height: 1px; background: var(--line); }
.node { display: flex; gap: 14px; max-width: 680px; padding: 16px 18px; border: 1px solid var(--line); background: #fff; }
.node-light { display: grid; place-items: center; width: 30px; height: 30px; flex-shrink: 0; border: 1px solid var(--cinnabar); border-radius: 50%; color: var(--cinnabar); }
.completed .node { border-color: #7e9b82; background: #f4f8f2; }
.completed .node-light { border-color: #568064; background: #568064; color: white; box-shadow: 0 0 14px rgba(86, 128, 100, .3); }
.locked .node { background: #f5f3ee; opacity: .75; }
.locked .node-light { border-color: #aaa; color: #888; }
.node-body { flex: 1; }
.node-title { display: flex; justify-content: space-between; gap: 10px; }
.node-title h3 { margin: 0; font-family: var(--serif); font-size: 17px; }
.node-title span { color: var(--dai-soft); font-size: 11px; }
.node-body p { margin: 7px 0; color: var(--dai-soft); font-size: 13px; line-height: 1.7; }
.node-body a { color: var(--cinnabar); font-size: 13px; text-decoration: none; }
.node-body small { color: var(--dai-soft); }
</style>
