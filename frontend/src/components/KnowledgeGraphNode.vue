<template>
  <div
    class="kg-node"
    :class="[`kg-node--${data.type}`, { selected: selected, 'search-matched': data.searchMatched, 'search-active': data.searchActive }]"
    :style="nodeStyle"
  >
    <div class="kg-node-surface" :title="tooltipText">
      <div class="kg-node-icon">{{ iconText }}</div>
      <div class="kg-node-content">
        <div class="kg-node-label">{{ data.label }}</div>
        <div class="kg-node-meta">{{ data.meta }}</div>
      </div>
    </div>
    <Handle id="source-top" class="kg-node-handle kg-node-handle--top" type="source" :position="Position.Top" />
    <Handle id="source-right" class="kg-node-handle kg-node-handle--right" type="source" :position="Position.Right" />
    <Handle id="source-bottom" class="kg-node-handle kg-node-handle--bottom" type="source" :position="Position.Bottom" />
    <Handle id="source-left" class="kg-node-handle kg-node-handle--left" type="source" :position="Position.Left" />
    <Handle id="target-top" class="kg-node-handle kg-node-handle--top" type="target" :position="Position.Top" />
    <Handle id="target-right" class="kg-node-handle kg-node-handle--right" type="target" :position="Position.Right" />
    <Handle id="target-bottom" class="kg-node-handle kg-node-handle--bottom" type="target" :position="Position.Bottom" />
    <Handle id="target-left" class="kg-node-handle kg-node-handle--left" type="target" :position="Position.Left" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Handle, Position } from '@vue-flow/core'

const props = defineProps({
  id: { type: String, required: true },
  data: { type: Object, required: true },
  selected: { type: Boolean, default: false },
})

const iconText = computed(() => props.data.icon || '●')
const tooltipText = computed(() => (props.data.meta ? `${props.data.label}\n${props.data.meta}` : props.data.label))
const outlineColor = computed(() => {
  if (props.data.searchActive) return '#f97316'
  if (props.selected) return '#3b82f6'
  if (props.data.searchMatched) return '#f59e0b'
  return props.data.stroke
})
const outlineWidth = computed(() => {
  if (props.data.searchActive || props.selected) return 3
  if (props.data.searchMatched) return 2.5
  return 2
})
const nodeStyle = computed(() => ({
  '--kg-node-shadow': props.data.searchActive
    ? 'rgba(249, 115, 22, 0.26)'
    : props.selected
      ? 'rgba(59, 130, 246, 0.24)'
      : props.data.searchMatched
        ? 'rgba(245, 158, 11, 0.22)'
        : 'rgba(15, 23, 42, 0.12)',
  '--kg-node-size': `${props.data.size}px`,
  '--kg-node-padding': `${Math.max(10, Math.round(props.data.size * 0.125))}px`,
  '--kg-node-gap': `${Math.max(4, Math.round(props.data.size * 0.075))}px`,
  '--kg-node-icon-size': `${Math.max(24, Math.round(props.data.size * 0.28))}px`,
  '--kg-node-icon-font-size': `${Math.max(12, Math.round(props.data.size * 0.125))}px`,
  '--kg-node-label-font-size': `${Math.max(10, Math.round(props.data.size * 0.094))}px`,
  '--kg-node-meta-font-size': `${Math.max(9, Math.round(props.data.size * 0.078))}px`,
  '--kg-node-fill': props.data.fill,
  '--kg-node-stroke': outlineColor.value,
  '--kg-node-outline-width': `${outlineWidth.value}px`,
  '--kg-node-icon-stroke': props.data.stroke,
}))
</script>

<style scoped>
.kg-node {
  width: var(--kg-node-size);
  height: var(--kg-node-size);
  position: relative;
  background: transparent;
  box-sizing: border-box;
  transition: transform 0.15s ease;
}

.kg-node:hover,
.kg-node.search-active {
  transform: translateY(-1px);
}

.kg-node-surface {
  width: 100%;
  height: 100%;
  box-sizing: border-box;
  border-radius: 50%;
  border: var(--kg-node-outline-width) solid var(--kg-node-stroke);
  background: linear-gradient(145deg, #ffffff 0%, var(--kg-node-fill) 78%);
  box-shadow: 0 4px 14px var(--kg-node-shadow);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--kg-node-gap);
  padding: var(--kg-node-padding);
  text-align: center;
  transition: box-shadow 0.15s ease;
  position: relative;
}

.kg-node:hover .kg-node-surface {
  box-shadow: 0 8px 18px var(--kg-node-shadow);
}

.kg-node.selected .kg-node-surface::after,
.kg-node.search-active .kg-node-surface::after,
.kg-node.search-matched .kg-node-surface::after {
  content: '';
  position: absolute;
  inset: -6px;
  border-radius: 50%;
  border: 2px solid var(--kg-node-stroke);
  pointer-events: none;
}

.kg-node-icon {
  width: var(--kg-node-icon-size);
  height: var(--kg-node-icon-size);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.78);
  border: 2px solid var(--kg-node-icon-stroke);
  color: #0f172a;
  font-size: var(--kg-node-icon-font-size);
  font-family: 'Apple Color Emoji', 'Segoe UI Emoji', 'Noto Color Emoji', sans-serif;
}

.kg-node-content {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 100%;
}

.kg-node-label {
  color: #0f172a;
  font-size: var(--kg-node-label-font-size);
  font-weight: 600;
  line-height: 1.2;
  display: -webkit-box;
  line-clamp: 2;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-align: center;
}

.kg-node-meta {
  color: #64748b;
  font-size: var(--kg-node-meta-font-size);
  line-height: 1.2;
  display: -webkit-box;
  line-clamp: 2;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-align: center;
}

.kg-node-handle {
  width: 8px;
  height: 8px;
  opacity: 0;
  pointer-events: none;
}

.kg-node-handle--top {
  top: 0;
  left: 50%;
  transform: translate(-50%, -50%);
}

.kg-node-handle--right {
  top: 50%;
  right: 0;
  transform: translate(50%, -50%);
}

.kg-node-handle--bottom {
  bottom: 0;
  left: 50%;
  transform: translate(-50%, 50%);
}

.kg-node-handle--left {
  top: 50%;
  left: 0;
  transform: translate(-50%, -50%);
}
</style>
