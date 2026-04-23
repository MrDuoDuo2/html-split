<template>
  <div class="outline-container">
    <div v-if="headings.length === 0" class="empty-state">
      <span class="empty-icon">📑</span>
      <p>上传文档后，标题大纲将在这里显示</p>
    </div>
    <ul v-else class="outline-list">
      <li
        v-for="(heading, index) in headings"
        :key="index"
        :class="['outline-item', `level-${heading.level}`]"
        :style="{ paddingLeft: `${(heading.level - 1) * 16 + 8}px` }"
      >
        <span class="level-badge">H{{ heading.level }}</span>
        <span class="heading-text">{{ heading.text }}</span>
      </li>
    </ul>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  xmlContent: {
    type: String,
    default: '',
  },
})

const headings = computed(() => {
  if (!props.xmlContent) return []

  try {
    const parser = new DOMParser()
    const xmlDoc = parser.parseFromString(props.xmlContent, 'text/xml')

    if (xmlDoc.querySelector('parsererror')) {
      return []
    }

    const result = []

    for (let level = 1; level <= 6; level++) {
      const xpath = `//h${level}`
      const xpathResult = xmlDoc.evaluate(
        xpath,
        xmlDoc,
        null,
        XPathResult.ORDERED_NODE_SNAPSHOT_TYPE,
        null
      )

      for (let i = 0; i < xpathResult.snapshotLength; i++) {
        const node = xpathResult.snapshotItem(i)
        result.push({
          level,
          text: node.textContent?.trim() || `(空标题)`,
          node,
        })
      }
    }

    result.sort((a, b) => {
      const posA = getNodePosition(xmlDoc, a.node)
      const posB = getNodePosition(xmlDoc, b.node)
      return posA - posB
    })

    return result
  } catch (e) {
    console.error('解析 XML 失败:', e)
    return []
  }
})

const getNodePosition = (doc, targetNode) => {
  const allNodes = doc.evaluate(
    '//*',
    doc,
    null,
    XPathResult.ORDERED_NODE_SNAPSHOT_TYPE,
    null
  )
  for (let i = 0; i < allNodes.snapshotLength; i++) {
    if (allNodes.snapshotItem(i) === targetNode) {
      return i
    }
  }
  return Infinity
}
</script>

<style scoped>
.outline-container {
  height: 100%;
  overflow-y: auto;
  padding: 4px 0;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 200px;
  color: #94a3b8;
}

.empty-icon {
  font-size: 48px;
  margin-bottom: 12px;
}

.empty-state p {
  margin: 0;
  font-size: 14px;
}

.outline-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.outline-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  transition: background 0.15s ease;
  cursor: default;
}

.outline-item:hover {
  background: rgba(37, 99, 235, 0.06);
}

.level-badge {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 22px;
  padding: 0 6px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
}

.level-1 .level-badge {
  background: linear-gradient(135deg, #dc2626, #b91c1c);
}

.level-2 .level-badge {
  background: linear-gradient(135deg, #ea580c, #c2410c);
}

.level-3 .level-badge {
  background: linear-gradient(135deg, #ca8a04, #a16207);
}

.level-4 .level-badge {
  background: linear-gradient(135deg, #65a30d, #4d7c0f);
}

.level-5 .level-badge {
  background: linear-gradient(135deg, #059669, #047857);
}

.level-6 .level-badge {
  background: linear-gradient(135deg, #0891b2, #0e7490);
}

.heading-text {
  flex: 1;
  font-size: 14px;
  line-height: 1.5;
  color: #1e293b;
  word-break: break-word;
}

.level-1 .heading-text {
  font-weight: 700;
  font-size: 15px;
}

.level-2 .heading-text {
  font-weight: 600;
}

.level-3 .heading-text,
.level-4 .heading-text {
  font-weight: 500;
}

.level-5 .heading-text,
.level-6 .heading-text {
  font-weight: 400;
  color: #475569;
}
</style>
