<template>
  <main class="page-shell">
    <section class="hero-card">
      <div>
        <p class="eyebrow">Docx XML Workspace</p>
        <h1>OOXML XML 展示与知识图谱</h1>
        <p class="hero-desc">
          上传 docx 文件后，左侧展示由 XML 派生的知识图谱，右侧展示清洗后的 OOXML XML 内容。
        </p>
      </div>
    </section>

    <section class="upload-card">
      <div class="upload-row">
        <input
          :key="fileInputKey"
          class="file-input"
          type="file"
          accept=".docx"
          @change="handleFileChange"
        />
        <button class="primary-btn" type="button" :disabled="!file || uploading" @click="handleUpload">
          {{ uploading ? '上传中...' : '上传文件' }}
        </button>
      </div>
      <p class="hint-text">{{ file ? `已选择：${file.name}` : '请选择 docx 文件' }}</p>
      <p class="status-text">{{ message }}</p>
    </section>

    <section class="content-grid">
      <article class="panel-card graph-panel">
        <div class="panel-head">
          <div>
            <h2>知识图谱</h2>
            <p>基于当前 XML 结构生成可视化节点图谱</p>
          </div>
        </div>
        <KnowledgeGraph
          :xml-content="xmlContent"
          :part-name="xmlPartName"
          :file-name="uploadedFileName || file?.name || ''"
        />
      </article>

      <article class="panel-card outline-panel">
        <div class="panel-head">
          <div>
            <h2>标题大纲</h2>
            <p>使用 XPath 从 XML 中提取的文档标题层级结构</p>
          </div>
        </div>
        <HeadingOutline :xml-content="xmlContent" />
      </article>

      <article class="panel-card xml-panel">
        <div class="panel-head">
          <div>
            <h2>XML 展示</h2>
            <p>{{ xmlPartName ? `当前展示节点：${xmlPartName}` : '上传后将在这里展示提取出的 OOXML XML' }}</p>
          </div>
        </div>
        <textarea
          class="xml-textarea"
          readonly
          :value="xmlContent"
          placeholder="XML 内容将在这里显示"
        />
      </article>
    </section>
  </main>
</template>

<script setup>
import { ref } from 'vue'
import KnowledgeGraph from './components/KnowledgeGraph.vue'
import HeadingOutline from './components/HeadingOutline.vue'

const file = ref(null)
const message = ref('')
const uploading = ref(false)
const xmlContent = ref('')
const xmlPartName = ref('')
const uploadedFileName = ref('')
const fileInputKey = ref(0)

const resetResult = () => {
  xmlContent.value = ''
  xmlPartName.value = ''
  uploadedFileName.value = ''
}

const handleFileChange = (event) => {
  const nextFile = event.target.files?.[0] ?? null
  file.value = nextFile
  message.value = ''
  resetResult()
}

const handleUpload = async () => {
  if (!file.value) {
    message.value = '请先选择文件'
    return
  }

  const formData = new FormData()
  formData.append('file', file.value)

  uploading.value = true
  message.value = '上传中...'

  try {
    const response = await fetch('/api/files/upload', {
      method: 'POST',
      body: formData,
    })

    const data = await response.json()
    if (!response.ok) {
      throw new Error(data.message || '上传失败')
    }

    message.value = `上传并转换成功：${data.originalFileName}`
    xmlPartName.value = data.xmlPartName || ''
    xmlContent.value = data.xmlContent || ''
    uploadedFileName.value = data.originalFileName || ''
    file.value = null
    fileInputKey.value += 1
  } catch (error) {
    message.value = error instanceof Error ? error.message : '上传失败'
    resetResult()
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
:global(body) {
  margin: 0;
  background: linear-gradient(180deg, #f8fbff 0%, #eef4ff 100%);
  color: #0f172a;
  font-family: Inter, system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
}

:global(*) {
  box-sizing: border-box;
}

.page-shell {
  min-height: 100vh;
  padding: 32px;
}

.hero-card,
.upload-card,
.panel-card {
  border-radius: 24px;
  border: 1px solid rgba(148, 163, 184, 0.18);
  background: rgba(255, 255, 255, 0.9);
  box-shadow: 0 18px 60px rgba(15, 23, 42, 0.08);
}

.hero-card {
  padding: 28px 32px;
  margin-bottom: 20px;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: #2563eb;
}

.hero-card h1 {
  margin: 0;
  font-size: 32px;
  line-height: 1.15;
}

.hero-desc {
  margin: 12px 0 0;
  max-width: 760px;
  color: #475569;
  line-height: 1.6;
}

.upload-card {
  padding: 20px 24px;
  margin-bottom: 20px;
}

.upload-row {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}

.file-input {
  min-width: 280px;
}

.primary-btn {
  border: none;
  border-radius: 12px;
  padding: 12px 20px;
  background: linear-gradient(135deg, #2563eb 0%, #1d4ed8 100%);
  color: #fff;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, opacity 0.18s ease;
  box-shadow: 0 10px 24px rgba(37, 99, 235, 0.28);
}

.primary-btn:hover:not(:disabled) {
  transform: translateY(-1px);
}

.primary-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
  box-shadow: none;
}

.hint-text,
.status-text {
  margin: 12px 0 0;
  color: #475569;
}

.content-grid {
  display: grid;
  grid-template-columns: minmax(380px, 1fr) minmax(280px, 0.6fr) minmax(380px, 1fr);
  gap: 20px;
  align-items: stretch;
}

.panel-card {
  padding: 20px;
  min-height: 640px;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 14px;
}

.panel-head h2 {
  margin: 0;
  font-size: 22px;
}

.panel-head p {
  margin: 8px 0 0;
  color: #64748b;
}

.graph-panel {
  overflow: hidden;
}

.xml-panel {
  display: flex;
  flex-direction: column;
}

.xml-textarea {
  flex: 1;
  width: 100%;
  min-height: 560px;
  resize: none;
  border: 1px solid #dbe2ea;
  border-radius: 18px;
  padding: 18px;
  background: #f8fafc;
  color: #0f172a;
  font-family: 'JetBrains Mono', 'Fira Code', 'SFMono-Regular', Consolas, monospace;
  font-size: 13px;
  line-height: 1.6;
}

.outline-panel {
  display: flex;
  flex-direction: column;
}

.outline-panel :deep(.outline-container) {
  flex: 1;
  min-height: 0;
}

@media (max-width: 1400px) {
  .content-grid {
    grid-template-columns: 1fr 1fr;
  }

  .outline-panel {
    order: 3;
    grid-column: span 2;
    min-height: 300px;
  }
}

@media (max-width: 900px) {
  .content-grid {
    grid-template-columns: 1fr;
  }

  .outline-panel {
    grid-column: span 1;
  }

  .panel-card {
    min-height: 400px;
  }
}

@media (max-width: 680px) {
  .page-shell {
    padding: 16px;
  }

  .hero-card,
  .upload-card,
  .panel-card {
    border-radius: 18px;
  }

  .hero-card h1 {
    font-size: 26px;
  }
}
</style>
