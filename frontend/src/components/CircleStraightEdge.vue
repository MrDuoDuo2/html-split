<template>
  <BaseEdge :path="edgePath" :marker-end="props.markerEnd" :style="props.style" />
  <EdgeLabelRenderer v-if="props.label">
    <div class="kg-edge-label" :style="labelStyle">{{ props.label }}</div>
  </EdgeLabelRenderer>
</template>

<script setup>
import { computed } from 'vue'
import { BaseEdge, EdgeLabelRenderer } from '@vue-flow/core'

const props = defineProps({
  sourceX: { type: Number, required: true },
  sourceY: { type: Number, required: true },
  targetX: { type: Number, required: true },
  targetY: { type: Number, required: true },
  label: { type: String, default: '' },
  style: { type: Object, default: () => ({}) },
  markerEnd: { type: [String, Object], default: undefined },
  data: { type: Object, default: () => ({}) },
})

const geometry = computed(() => {
  const sourceCenterX = props.data?.sourceCenter?.x ?? props.sourceX
  const sourceCenterY = props.data?.sourceCenter?.y ?? props.sourceY
  const targetCenterX = props.data?.targetCenter?.x ?? props.targetX
  const targetCenterY = props.data?.targetCenter?.y ?? props.targetY
  const dx = targetCenterX - sourceCenterX
  const dy = targetCenterY - sourceCenterY
  const distance = Math.sqrt(dx * dx + dy * dy) || 1
  const radius = props.data?.radius ?? 64
  const effectiveRadius = Math.min(radius, Math.max(distance / 2 - 1, 0))
  const unitX = dx / distance
  const unitY = dy / distance
  const startX = sourceCenterX + unitX * effectiveRadius
  const startY = sourceCenterY + unitY * effectiveRadius
  const endX = targetCenterX - unitX * effectiveRadius
  const endY = targetCenterY - unitY * effectiveRadius
  const labelX = (startX + endX) / 2
  const labelY = (startY + endY) / 2

  return {
    startX,
    startY,
    endX,
    endY,
    labelX,
    labelY,
  }
})

const edgePath = computed(() => {
  const { startX, startY, endX, endY } = geometry.value
  return `M ${startX},${startY} L ${endX},${endY}`
})

const labelStyle = computed(() => ({
  position: 'absolute',
  transform: `translate(-50%, -50%) translate(${geometry.value.labelX}px, ${geometry.value.labelY}px)`,
  pointerEvents: 'all',
}))
</script>

<style scoped>
.kg-edge-label {
  padding: 2px 6px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid rgba(226, 232, 240, 0.9);
  color: #64748b;
  font-size: 10px;
  line-height: 1.2;
  white-space: nowrap;
}
</style>
