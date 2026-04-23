<template>
  <div class="graph-wrap">
    <div v-if="!hasData" class="graph-empty">
      <div class="ge-icon">🕸️</div>
      <div class="ge-title">知识图谱</div>
      <div class="ge-desc">上传文件后，将基于当前 XML 结构自动生成知识图谱节点与关系</div>
      <div class="ge-hint">
        <span class="ge-hint-step">Step 1 上传文件</span>
        <span class="ge-hint-arrow">→</span>
        <span class="ge-hint-step">Step 2 XML 清洗</span>
        <span class="ge-hint-arrow">→</span>
        <span class="ge-hint-step">图谱自动生成</span>
      </div>
    </div>

    <div v-else class="graph-canvas">
      <div class="graph-toolbar">
        <span class="badge">节点：{{ nodes.length }}</span>
        <span class="badge">关系：{{ edges.length }}</span>
        <span v-if="selectedNodeCount" class="badge badge-warning">已选 {{ selectedNodeCount }} 个节点</span>
        <button class="toolbar-btn" type="button" @click="restoreLayout">恢复布局</button>
        <div class="graph-search">
          <input
            v-model="searchKeyword"
            class="graph-search-input"
            type="text"
            placeholder="搜索节点名称"
            @keyup.enter.prevent="focusNextSearchMatch"
          />
          <span class="graph-search-status">{{ searchMatchStatusText }}</span>
          <button class="graph-search-nav" type="button" :disabled="!searchMatchedNodeIds.length" @click="focusPreviousSearchMatch">↑</button>
          <button class="graph-search-nav" type="button" :disabled="!searchMatchedNodeIds.length" @click="focusNextSearchMatch">↓</button>
        </div>
        <span class="graph-hint">单击节点查看高亮，搜索可快速定位 XML 关键结构</span>
      </div>

      <div class="graph-stage">
        <VueFlow
          v-model:nodes="nodes"
          v-model:edges="edges"
          class="kg-flow"
          :node-types="nodeTypes"
          :edge-types="edgeTypes"
          :fit-view-on-init="true"
          :default-viewport="{ zoom: 0.9 }"
          :min-zoom="0.35"
          :max-zoom="1.7"
          :nodes-draggable="true"
          :translate-extent="translateExtent"
          :pan-on-drag="true"
          :elements-selectable="true"
          :selection-on-drag="false"
          @node-click="handleNodeClick"
          @pane-click="clearSelection"
        >
          <Background :gap="20" :size="1" pattern-color="#e2e8f0" />
          <Controls position="bottom-left" />
        </VueFlow>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, markRaw, ref, watch, nextTick } from 'vue'
import { MarkerType } from '@vue-flow/core'
import { VueFlow, useVueFlow } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import KnowledgeGraphNode from './KnowledgeGraphNode.vue'
import CircleStraightEdge from './CircleStraightEdge.vue'

const props = defineProps({
  xmlContent: { type: String, default: '' },
  partName: { type: String, default: '' },
  fileName: { type: String, default: '' },
})

const ROOT_NODE_SIZE = 126
const MIN_NODE_SIZE = 72
const NODE_SIZE_STEP = 14
const STAR_LAYOUT_CENTER = { x: 420, y: 200 }
const STAR_LAYOUT_START_ANGLE = (-5 * Math.PI) / 6
const STAR_LAYOUT_BASE_RADIUS = 225
const STAR_LAYOUT_RADIUS_STEP = 165
const FULL_CIRCLE = Math.PI * 2
const SEARCH_VIEW_PADDING = 40
const MAX_GRAPH_NODES = 44
const MAX_CHILDREN_PER_NODE = 7
const MAX_DEPTH = 3

const hasData = ref(false)
const nodes = ref([])
const edges = ref([])
const searchKeyword = ref('')
const searchMatchedNodeIds = ref([])
const activeSearchMatchIndex = ref(-1)
const selectedNodeId = ref('')
const graphModel = ref({ rawNodes: [], rawEdges: [] })

const { fitView } = useVueFlow()

const nodeTypes = {
  kgNode: markRaw(KnowledgeGraphNode),
}

const edgeTypes = {
  circleStraight: markRaw(CircleStraightEdge),
}

const translateExtent = computed(() => {
  if (!nodes.value.length) return [[-30, -30], [30, 30]]
  const minX = Math.min(...nodes.value.map((node) => node.position.x)) - SEARCH_VIEW_PADDING
  const minY = Math.min(...nodes.value.map((node) => node.position.y)) - SEARCH_VIEW_PADDING
  const maxX = Math.max(...nodes.value.map((node) => node.position.x + node.data.size)) + SEARCH_VIEW_PADDING
  const maxY = Math.max(...nodes.value.map((node) => node.position.y + node.data.size)) + SEARCH_VIEW_PADDING
  return [[minX, minY], [maxX, maxY]]
})

const selectedNodeCount = computed(() => nodes.value.filter((node) => node.selected).length)
const searchMatchStatusText = computed(() => (!searchMatchedNodeIds.value.length ? '0 / 0' : `${activeSearchMatchIndex.value + 1} / ${searchMatchedNodeIds.value.length}`))

const nodeTypeMeta = {
  document: { icon: '📄', fill: '#dbeafe', stroke: '#2563eb', meta: 'XML 文档' },
  part: { icon: '🧩', fill: '#ede9fe', stroke: '#7c3aed', meta: 'XML 节点' },
  paragraph: { icon: '¶', fill: '#dcfce7', stroke: '#16a34a', meta: '段落内容' },
  heading: { icon: '📌', fill: '#fef3c7', stroke: '#d97706', meta: '标题' },
  h1: { icon: 'H1', fill: '#fee2e2', stroke: '#dc2626', meta: '一级标题' },
  h2: { icon: 'H2', fill: '#ffedd5', stroke: '#ea580c', meta: '二级标题' },
  h3: { icon: 'H3', fill: '#fef9c3', stroke: '#ca8a04', meta: '三级标题' },
  h4: { icon: 'H4', fill: '#ecfccb', stroke: '#65a30d', meta: '四级标题' },
  h5: { icon: 'H5', fill: '#d1fae5', stroke: '#059669', meta: '五级标题' },
  h6: { icon: 'H6', fill: '#cffafe', stroke: '#0891b2', meta: '六级标题' },
  attribute: { icon: '#', fill: '#fef3c7', stroke: '#d97706', meta: '属性' },
  text: { icon: 'T', fill: '#f8fafc', stroke: '#64748b', meta: '文本片段' },
}

const getNodeSizeByDepth = (depth) => Math.max(MIN_NODE_SIZE, ROOT_NODE_SIZE - depth * NODE_SIZE_STEP)

const createNodeData = (node, depth) => {
  const visual = nodeTypeMeta[node.kind] ?? nodeTypeMeta.part
  return {
    label: node.label,
    meta: node.meta || visual.meta,
    type: depth === 0 ? 'root' : depth === 1 ? 'parent' : 'child',
    depth,
    size: getNodeSizeByDepth(depth),
    fill: visual.fill,
    stroke: visual.stroke,
    icon: visual.icon,
    searchMatched: false,
    searchActive: false,
  }
}

const buildCanvasNode = (node, depth, position) => ({
  id: node.id,
  type: 'kgNode',
  position,
  data: createNodeData(node, depth),
  selected: false,
})

const getNodeRadius = (node) => node.data.size / 2
const getNodeCenter = (node) => ({ x: node.position.x + getNodeRadius(node), y: node.position.y + getNodeRadius(node) })

const buildGraphEdges = (baseEdges, graphNodes) => {
  const nodeMap = new Map(graphNodes.map((node) => [node.id, node]))
  return baseEdges.map((edge) => {
    const sourceNode = nodeMap.get(edge.source)
    const targetNode = nodeMap.get(edge.target)
    if (!sourceNode || !targetNode) {
      return {
        ...edge,
        type: 'circleStraight',
      }
    }

    return {
      ...edge,
      type: 'circleStraight',
      data: {
        sourceCenter: getNodeCenter(sourceNode),
        targetCenter: getNodeCenter(targetNode),
        radius: Math.min(getNodeRadius(sourceNode), getNodeRadius(targetNode)),
      },
    }
  })
}

const buildRingLayout = (rawNodes, rawEdges) => {
  if (!rawNodes.length) return { nodes: [], edges: [] }

  const rootNodeId = rawNodes[0].id
  const nodeMap = new Map(rawNodes.map((node) => [node.id, node]))
  const adjacency = new Map(rawNodes.map((node) => [node.id, []]))

  rawEdges.forEach((edge) => {
    adjacency.get(edge.source)?.push(edge.target)
    adjacency.get(edge.target)?.push(edge.source)
  })

  const depthMap = new Map([[rootNodeId, 0]])
  const queue = [rootNodeId]
  while (queue.length) {
    const currentId = queue.shift()
    const currentDepth = depthMap.get(currentId) ?? 0
    ;(adjacency.get(currentId) ?? []).forEach((nextId) => {
      if (depthMap.has(nextId)) return
      depthMap.set(nextId, currentDepth + 1)
      queue.push(nextId)
    })
  }

  rawNodes.forEach((node) => {
    if (!depthMap.has(node.id)) {
      depthMap.set(node.id, 1)
    }
  })

  const nodesByDepth = new Map()
  rawNodes.forEach((node) => {
    const depth = depthMap.get(node.id) ?? 1
    const levelNodes = nodesByDepth.get(depth) ?? []
    levelNodes.push(node)
    nodesByDepth.set(depth, levelNodes)
  })

  const placedNodes = []
  ;[...nodesByDepth.entries()].sort((a, b) => a[0] - b[0]).forEach(([depth, levelNodes]) => {
    if (depth === 0) {
      levelNodes.forEach((node) => {
        const size = getNodeSizeByDepth(0)
        placedNodes.push(buildCanvasNode(node, 0, {
          x: STAR_LAYOUT_CENTER.x - size / 2,
          y: STAR_LAYOUT_CENTER.y - size / 2,
        }))
      })
      return
    }

    const angleStep = FULL_CIRCLE / levelNodes.length
    const radius = STAR_LAYOUT_BASE_RADIUS + (depth - 1) * STAR_LAYOUT_RADIUS_STEP
    levelNodes.forEach((node, index) => {
      const size = getNodeSizeByDepth(depth)
      const angle = STAR_LAYOUT_START_ANGLE + angleStep * index
      placedNodes.push(buildCanvasNode(node, depth, {
        x: STAR_LAYOUT_CENTER.x + Math.cos(angle) * radius - size / 2,
        y: STAR_LAYOUT_CENTER.y + Math.sin(angle) * radius - size / 2,
      }))
    })
  })

  const builtEdges = rawEdges.map((edge) => ({
    id: edge.id,
    source: edge.source,
    target: edge.target,
    label: edge.label,
    style: { stroke: '#94a3b8', strokeWidth: 2 },
    markerEnd: { type: MarkerType.ArrowClosed, width: 18, height: 18, color: '#94a3b8' },
  }))

  return {
    nodes: placedNodes,
    edges: buildGraphEdges(builtEdges, placedNodes),
  }
}

const parseXmlToGraph = (xmlContent, partName, fileName) => {
  if (!xmlContent?.trim()) {
    return { rawNodes: [], rawEdges: [] }
  }

  const parser = new DOMParser()
  const xml = parser.parseFromString(xmlContent, 'application/xml')
  if (xml.querySelector('parsererror')) {
    return { rawNodes: [], rawEdges: [] }
  }

  const rootElement = xml.documentElement
  if (!rootElement) {
    return { rawNodes: [], rawEdges: [] }
  }

  const rawNodes = []
  const rawEdges = []
  let counter = 0

  const createId = () => `kg-${counter++}`
  const rootId = createId()
  rawNodes.push({
    id: rootId,
    kind: 'document',
    label: fileName || '当前文档',
    meta: partName || rootElement.tagName,
  })

  const visitElement = (element, parentId, depth) => {
    if (rawNodes.length >= MAX_GRAPH_NODES || depth > MAX_DEPTH) {
      return
    }

    const tagName = element.tagName
    const textContent = [...element.childNodes]
      .filter((node) => node.nodeType === Node.TEXT_NODE)
      .map((node) => node.nodeValue || '')
      .join(' ')
      .replace(/\s+/g, ' ')
      .trim()

    const childElements = [...element.children]
    const label = tagName
    const meta = textContent
      ? textContent.slice(0, 42)
      : `${childElements.length} 个子节点`

    const nodeId = createId()
    const headingMatch = /^h([1-6])$/i.exec(tagName)
    const nodeKind = headingMatch ? tagName.toLowerCase() : tagName === 'p' ? 'paragraph' : 'part'
    rawNodes.push({
      id: nodeId,
      kind: nodeKind,
      label: headingMatch ? textContent.slice(0, 32) || tagName : label,
      meta: headingMatch ? `${nodeTypeMeta[nodeKind]?.meta || '标题'}` : meta,
    })
    rawEdges.push({ id: `${parentId}-${nodeId}`, source: parentId, target: nodeId, label: 'contains' })

    if (rawNodes.length >= MAX_GRAPH_NODES) {
      return
    }

    const attributes = [...element.attributes].slice(0, 3)
    attributes.forEach((attr) => {
      if (rawNodes.length >= MAX_GRAPH_NODES) return
      const attrId = createId()
      rawNodes.push({
        id: attrId,
        kind: 'attribute',
        label: `@${attr.name}`,
        meta: attr.value.slice(0, 42),
      })
      rawEdges.push({ id: `${nodeId}-${attrId}`, source: nodeId, target: attrId, label: 'attr' })
    })

    if (textContent && tagName !== 'p' && rawNodes.length < MAX_GRAPH_NODES) {
      const textId = createId()
      rawNodes.push({
        id: textId,
        kind: 'text',
        label: textContent.slice(0, 20),
        meta: textContent.slice(0, 56),
      })
      rawEdges.push({ id: `${nodeId}-${textId}`, source: nodeId, target: textId, label: 'text' })
    }

    childElements.slice(0, MAX_CHILDREN_PER_NODE).forEach((child) => visitElement(child, nodeId, depth + 1))
  }

  visitElement(rootElement, rootId, 1)
  return { rawNodes, rawEdges }
}

const syncSearchDecorations = () => {
  const matchedIdSet = new Set(searchMatchedNodeIds.value)
  const activeNodeId = activeSearchMatchIndex.value >= 0 ? searchMatchedNodeIds.value[activeSearchMatchIndex.value] : ''
  nodes.value = nodes.value.map((node) => ({
    ...node,
    data: {
      ...node.data,
      searchMatched: matchedIdSet.has(node.id),
      searchActive: node.id === activeNodeId,
    },
  }))
}

const setCanvasSelection = (targetIds) => {
  const idSet = new Set(targetIds)
  nodes.value = nodes.value.map((node) => ({
    ...node,
    selected: idSet.has(node.id),
  }))
  edges.value = buildGraphEdges(edges.value, nodes.value)
}

const focusNodeInViewport = async (nodeId) => {
  await nextTick()
  if (!nodeId) return
  void fitView({ nodes: [nodeId], duration: 240, padding: 0.42 })
}

const focusSearchMatch = (targetIndex) => {
  if (!searchMatchedNodeIds.value.length) return
  const total = searchMatchedNodeIds.value.length
  const nextIndex = ((targetIndex % total) + total) % total
  const targetNodeId = searchMatchedNodeIds.value[nextIndex]
  activeSearchMatchIndex.value = nextIndex
  selectedNodeId.value = targetNodeId
  setCanvasSelection([targetNodeId])
  syncSearchDecorations()
  void focusNodeInViewport(targetNodeId)
}

const refreshSearchMatches = () => {
  const keyword = searchKeyword.value.trim().toLowerCase()
  const previousActiveNodeId = activeSearchMatchIndex.value >= 0 ? searchMatchedNodeIds.value[activeSearchMatchIndex.value] : ''
  if (!keyword) {
    searchMatchedNodeIds.value = []
    activeSearchMatchIndex.value = -1
    syncSearchDecorations()
    return
  }

  const matchedNodeIds = nodes.value
    .filter((node) => `${node.data.label} ${node.data.meta}`.toLowerCase().includes(keyword))
    .map((node) => node.id)

  searchMatchedNodeIds.value = matchedNodeIds
  if (!matchedNodeIds.length) {
    activeSearchMatchIndex.value = -1
    syncSearchDecorations()
    return
  }

  const retainedIndex = previousActiveNodeId ? matchedNodeIds.indexOf(previousActiveNodeId) : -1
  focusSearchMatch(retainedIndex >= 0 ? retainedIndex : 0)
}

const focusPreviousSearchMatch = () => {
  if (!searchMatchedNodeIds.value.length) return
  focusSearchMatch(activeSearchMatchIndex.value - 1)
}

const focusNextSearchMatch = () => {
  if (!searchMatchedNodeIds.value.length) return
  focusSearchMatch(activeSearchMatchIndex.value + 1)
}

const clearSelection = () => {
  selectedNodeId.value = ''
  setCanvasSelection([])
}

const handleNodeClick = ({ node }) => {
  selectedNodeId.value = node.id
  setCanvasSelection([node.id])
}

const applyGraphModel = async () => {
  graphModel.value = parseXmlToGraph(props.xmlContent, props.partName, props.fileName)
  const layout = buildRingLayout(graphModel.value.rawNodes, graphModel.value.rawEdges)
  nodes.value = layout.nodes
  edges.value = layout.edges
  hasData.value = nodes.value.length > 0
  searchKeyword.value = ''
  searchMatchedNodeIds.value = []
  activeSearchMatchIndex.value = -1
  selectedNodeId.value = ''
  syncSearchDecorations()
  await nextTick()
  if (nodes.value.length) {
    void fitView({ duration: 280, padding: 0.28 })
  }
}

const restoreLayout = async () => {
  const layout = buildRingLayout(graphModel.value.rawNodes, graphModel.value.rawEdges)
  nodes.value = layout.nodes
  edges.value = layout.edges
  selectedNodeId.value = ''
  if (searchKeyword.value.trim()) {
    refreshSearchMatches()
  } else {
    syncSearchDecorations()
  }
  await nextTick()
  if (nodes.value.length) {
    void fitView({ duration: 220, padding: 0.28 })
  }
}

watch(() => [props.xmlContent, props.partName, props.fileName], () => {
  void applyGraphModel()
}, { immediate: true })

watch(searchKeyword, refreshSearchMatches)
watch(
  () => nodes.value.map((node) => `${node.id}:${node.position.x}:${node.position.y}`).join('|'),
  () => {
    edges.value = buildGraphEdges(edges.value, nodes.value)
  },
)
</script>

<style scoped>
.graph-wrap {
  width: 100%;
  height: 100%;
  min-height: 560px;
  overflow: hidden;
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #fff;
}

.graph-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  min-height: 560px;
  padding: 24px;
  gap: 10px;
}

.ge-icon { font-size: 36px; }
.ge-title { font-size: 16px; font-weight: 700; color: #334155; letter-spacing: 1px; }
.ge-desc { font-size: 12px; color: #94a3b8; text-align: center; max-width: 280px; line-height: 1.6; }
.ge-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 6px;
  flex-wrap: wrap;
  justify-content: center;
}
.ge-hint-step {
  font-size: 11px;
  color: #64748b;
  background: #f1f5f9;
  padding: 4px 10px;
  border-radius: 20px;
  border: 1px solid #e2e8f0;
}
.ge-hint-arrow { font-size: 10px; color: #cbd5e1; }

.graph-canvas {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 560px;
}

.graph-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 12px;
  background: #f8fafc;
  border-bottom: 1px solid #e2e8f0;
  flex-shrink: 0;
}

.badge {
  display: inline-flex;
  align-items: center;
  padding: 5px 10px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dbe2ea;
  font-size: 12px;
  color: #334155;
}

.badge-warning {
  background: #fff7ed;
  border-color: #fed7aa;
  color: #c2410c;
}

.toolbar-btn {
  margin-left: 4px;
  border: 1px solid #cbd5e1;
  border-radius: 10px;
  padding: 8px 12px;
  background: #fff;
  color: #334155;
  cursor: pointer;
}

.graph-search {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-left: 8px;
}

.graph-search-input {
  width: 180px;
  border: 1px solid #cbd5e1;
  border-radius: 10px;
  padding: 8px 10px;
  background: #fff;
}

.graph-search-status {
  min-width: 48px;
  font-size: 12px;
  color: #475569;
  text-align: center;
}

.graph-search-nav {
  width: 28px;
  height: 28px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #fff;
  color: #334155;
  cursor: pointer;
}

.graph-search-nav:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.graph-hint {
  font-size: 11px;
  color: #94a3b8;
  margin-left: auto;
}

.graph-stage {
  flex: 1;
  min-height: 240px;
}

.kg-flow {
  width: 100%;
  height: 100%;
  background: linear-gradient(180deg, #fafbfc 0%, #fff 100%);
}

:deep(.vue-flow__selection) {
  background: rgba(59, 130, 246, 0.08);
  border: 1px dashed rgba(59, 130, 246, 0.4);
}

:deep(.vue-flow__node.selected) {
  box-shadow: none;
}

:deep(.vue-flow__edge-path) {
  stroke-dasharray: 6 3;
}

:deep(.vue-flow__edge-textbg) {
  fill: #fff;
}

:deep(.vue-flow__edge-text) {
  font-size: 10px;
  fill: #64748b;
}
</style>
