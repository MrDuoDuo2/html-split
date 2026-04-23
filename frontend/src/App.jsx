import { useState } from 'react';

export default function App() {
  const [file, setFile] = useState(null);
  const [message, setMessage] = useState('');
  const [uploading, setUploading] = useState(false);
  const [xmlContent, setXmlContent] = useState('');
  const [xmlPartName, setXmlPartName] = useState('');

  const handleFileChange = (event) => {
    const nextFile = event.target.files?.[0] ?? null;
    setFile(nextFile);
    setMessage('');
    setXmlContent('');
    setXmlPartName('');
  };

  const handleUpload = async () => {
    if (!file) {
      setMessage('请先选择文件');
      return;
    }

    const formData = new FormData();
    formData.append('file', file);

    setUploading(true);
    setMessage('上传中...');

    try {
      const response = await fetch('/api/files/upload', {
        method: 'POST',
        body: formData
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(data.message || '上传失败');
      }

      setMessage(`上传并转换成功：${data.originalFileName}`);
      setXmlPartName(data.xmlPartName || '');
      setXmlContent(data.xmlContent || '');
      setFile(null);
    } catch (error) {
      setMessage(error.message || '上传失败');
      setXmlPartName('');
      setXmlContent('');
    } finally {
      setUploading(false);
    }
  };

  return (
    <main style={{ padding: '40px', fontFamily: 'sans-serif' }}>
      <h1>Hello World</h1>
      <div style={{ display: 'flex', gap: '12px', alignItems: 'center' }}>
        <input
          type="file"
          accept=".docx"
          onChange={handleFileChange}
        />
        <button type="button" onClick={handleUpload} disabled={!file || uploading}>
          {uploading ? '上传中...' : '上传文件'}
        </button>
      </div>
      <p>{file ? `已选择：${file.name}` : '请选择 docx 文件'}</p>
      <p>{message}</p>
      <section style={{ marginTop: '24px' }}>
        <h2>XML 展示</h2>
        <p>{xmlPartName ? `当前展示节点：${xmlPartName}` : '上传后将在这里展示提取出的 OOXML XML'}</p>
        <textarea
          readOnly
          value={xmlContent}
          placeholder="XML 内容将在这里显示"
          style={{ width: '100%', minHeight: '520px', fontFamily: 'monospace' }}
        />
      </section>
    </main>
  );
}
