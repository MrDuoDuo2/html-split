# 文档泛化与文章结构关联设计方案

## 1. 背景

- Word 文档可转换为 Markdown、HTML、XML 等不同形态
- PDF 文档可提取全文，扫描版还可结合 OCR 处理
- Excel 文档通常按业务表格单独解析
- 解析结果分布在 `fullText`、派生 HTML、业务表、章节节点等多个位置

这会带来一个明显问题：

后续如果要做“文章结构关联”“知识图谱构建”“文本 NER 标签化”“按关键词做业务查询”，每一种文件类型都需要单独适配，难以形成统一的文档泛化能力。

因此，需要设计一条统一链路：

```text
Word / PDF / Excel
-> HTML 归一化
-> XPath / 标签拆分
-> 结构节点化
-> NER 关键词标签化
-> 业务查询关系构建
```

* 该方案的目标不是替换所有现有解析逻辑，而是在现有解析能力之上抽象出一个可复用的“文档泛化中间层”。

---

## 2. 目标

### 2.1 总体目标

构建一套统一的文档泛化方案，使异构文档都能被转换为统一 HTML 中间结构，并继续向下游提供：

- 文章结构拆分能力
- XPath / 标签定位能力
- 知识图谱结构关联能力
- NER 关键词标签能力
- 基于关键词的业务查询关系能力

### 2.2 具体目标

- 支持 `Word / PDF / Excel -> HTML` 的统一归一化
- 同时支持两类 HTML：
  - 不带深度标签的阅读型 HTML
  - 带深度标签/XPath/路径属性的结构型 HTML
- 通过 HTML 标签和 XPath 拆分出稳定的结构节点
- 将结构节点持久化，作为知识图谱和业务查询的统一锚点
- 对结构节点进行 NER 与关键词标注
- 通过关键词命中结构节点，再桥接到业务对象与业务关系

### 2.3 非目标

本次设计不包含以下内容：

- 不要求一次性重构所有数据集解析器
- 不要求一次性替换现有 `fullText`、Markdown 或业务表解析逻辑
- 不绑定某一个固定 NER 库
- 不直接设计最终前端展示页面
- 不直接展开所有数据库建表 SQL 的实现细节

---

## 3. 总体架构

建议将整个能力抽象为四层模型：

```text
SourceFile -> NormalizedHtml -> StructuralNode -> SemanticRelation
```

### 3.1 SourceFile

表示原始文件及其元信息：

- 文件 ID
- 文件名
- 文件类型
- 业务类型
- 来源数据集
- 原始存储路径

### 3.2 NormalizedHtml

表示文档经过统一归一化后的 HTML 结果，是后续所有结构化处理的基础。

### 3.3 StructuralNode

表示从 HTML 中拆出来的结构节点，例如：

- 文档节点
- 章节节点
- 段落节点
- 表格节点
- 行节点
- 单元格节点
- 片段节点

### 3.4 SemanticRelation

表示围绕结构节点形成的语义关系，包括：

- 关键词与节点关系
- 节点与节点关系
- 节点与业务对象关系
- 节点与知识图谱实体关系

---

## 4. 为什么统一选择 HTML 作为中间层

HTML 适合作为文档泛化的统一表达，原因如下：

- 能自然表达标题、段落、列表、表格、图片等结构
- DOM 结构天然支持层级关系
- 可通过 XPath / CSS Selector 做稳定定位
- 既能面向人工阅读，也能面向程序解析
- 与现有 `docx -> html` 能力天然兼容

相比直接把不同文件转换成纯文本，HTML 更适合作为后续结构拆分与关系构建的基础。

---

## 5. 双轨 HTML 设计

为了兼顾“人工可读”和“程序可解析”两个目标，建议输出两类 HTML。

### 5.1 semanticHtml

面向人工阅读或人工校验的 HTML。

特点：

- 保留语义标签
- 结构尽量清晰
- 不强行插入过多系统属性
- 适合作为调试、预览、人工检查的中间结果

示例标签：

- `h1 ~ h6`
- `p`
- `ul / ol / li`
- `table / tr / td / th`
- `figure / img`

### 5.2 structuralHtml

面向系统拆分和知识图谱构建的 HTML。

在 `semanticHtml` 基础上，为元素增加结构属性：

- `data-node-type`
- `data-depth`
- `data-xpath`
- `data-path`
- `data-source-file-id`
- `data-seq-id`

示例：

```html
<h2
  data-node-type="section"
  data-depth="2"
  data-xpath="/html/body/section[1]/h2[1]"
  data-path="1/1.2"
  data-source-file-id="file-001"
  data-seq-id="12"
>
  1.2 建设规模
</h2>
```

---

## 6. 多格式文件归一化策略

### 6.1 Word -> HTML

Word 是最适合作为第一批试点的格式。

#### 归一原则

- 标题样式映射为 `h1 ~ h6`
- 正文映射为 `p`
- 列表映射为 `ul/ol/li`
- 表格映射为 `table/tr/td/th`
- 图片映射为 `figure/img`
- 保留段落顺序、表格顺序和标题层次

#### 现有基础

当前项目中的 `Dataset003Parser` 已经具备：

- `docx -> markdown`
- `docx -> html`
- `docx -> xml`

因此可以直接把现有 `docx` HTML 输出扩展为标准化 `semanticHtml / structuralHtml`。

#### 推荐技术实现

- 第一版优先支持 `docx`，因为其本质是 OOXML 压缩包，天然包含结构信息
- 对于老格式 `doc`，建议先通过 `LibreOffice Headless` 转成 `docx`，再走统一链路
- Java 技术栈下，推荐以 `docx4j` 作为主解析库
  - 读取 `document.xml`
  - 读取 `styles.xml`
  - 读取 `numbering.xml`
  - 读取图片和超链接关系
- 可结合 `Jsoup` 对生成后的 HTML 做清洗、补齐和结构属性增强
- `Apache POI` 可作为辅助能力，用于读取元信息、做兼容性校验或部分兜底抽取

#### 层级结构保留策略

- 标题层级优先基于 Word 原生样式识别，如 `Heading 1 ~ Heading 6`
- 如果存在 `outline level`，优先按其映射为 `h1 ~ h6`
- 列表层级优先读取 `numbering.xml` 中的 `numId` 和 `ilvl`，映射为 `ol/ul/li`
- 表格结构直接基于 Word 原生表格节点映射为 `table/tr/td/th`
- 图片通过关系文件定位，映射为 `figure/img`
- 对未规范使用标题样式的文档，可使用字号、加粗、居中、段前段后距做启发式补偿，但应标记为低置信度结构判断

#### 推荐处理链路

```text
doc/docx 上传
-> 判断文件类型
-> doc 先转 docx
-> docx4j 解析段落/样式/编号/表格/图片
-> 生成 semanticHtml
-> Jsoup 补充 data-node-type/data-depth/data-path 等属性
-> 输出 structuralHtml
```

### 6.2 PDF -> HTML

PDF 分两类：

#### 文本型 PDF

可基于以下信息推断 HTML 结构：

- 字体大小
- 字体粗细
- 坐标位置
- 行距与段距
- 页码位置

归一策略：

- 大标题映射为 `h1/h2`
- 普通正文映射为 `p`
- 表格区域映射为 `table`
- 图片或图块映射为 `figure`

#### 扫描型 PDF

先 OCR，再基于 OCR 段块生成 HTML。

建议保留以下定位信息到属性中：

- `page_no`
- `bbox`
- `ocr_block_id`

#### 推荐技术实现

- 文本型 PDF 推荐使用 `Apache PDFBox` 作为主解析库
  - 抽取文本内容
  - 抽取字体大小
  - 抽取字体粗细
  - 抽取页面坐标
- 表格区域识别推荐结合 `Tabula-java`
- 对抽取出的块、行、表格区域，可使用 `Jsoup` 统一组装为 HTML DOM
- 扫描型 PDF 不建议在应用内直接硬编码 OCR 逻辑，建议通过独立 OCR 能力接入
  - 本地方案可选 `Tesseract / Tess4J`
  - 服务化方案可选 `PaddleOCR` 或现有 OCR 网关服务

#### 层级结构保留策略

- 文本型 PDF 通过字号、加粗、横向对齐、块间距综合推断标题等级
- 保留每个文本块的 `page_no`、`bbox`、阅读顺序编号，避免后续定位丢失
- 表格优先作为整体块识别，再细分为 `table/tr/td`
- 扫描型 PDF 先产出 OCR block，再按块顺序重建段落和章节
- PDF 的层级稳定性天然弱于 Word，因此第一版应允许“标题树 + 内容块”的保守建模

### 6.3 Excel -> HTML

Excel 的本质不是线性文章，而是工作簿/工作表/区域/单元格结构。

归一策略：

- 每个工作表映射为一个 `section[data-node-type="sheet"]`
- 工作表名作为一级标题或子章节
- 表头输出为 `th`
- 数据区输出为 `td`
- 合并单元格保留 `rowspan/colspan`
- 单元格地址写入 `data-cell-ref`，如 `Sheet1!B12`

示例：

```html
<section data-node-type="sheet" data-sheet-name="主要材料预算价格表">
  <h2>主要材料预算价格表</h2>
  <table>
    <tr>
      <th>序号</th>
      <th>材料名称</th>
      <th>单位</th>
      <th>价格</th>
    </tr>
  </table>
</section>
```

#### 推荐技术实现

- Java 技术栈下推荐使用 `Apache POI`
  - `XSSF` 处理 `xlsx`
  - `HSSF` 处理 `xls`
- 使用 `FormulaEvaluator` 获取公式计算后的显示值
- 使用合并区域信息生成 `rowspan/colspan`
- 使用 `Jsoup` 或字符串模板生成标准化 HTML

#### 层级结构保留策略

- 工作簿作为文档容器，工作表作为一级 `section`
- 保留工作表顺序、行号、列号、单元格地址
- 显式记录 `data-sheet-name`、`data-row-index`、`data-col-index`、`data-cell-ref`
- 对业务表格可优先识别表头区域，映射为 `th`
- 对复杂样式不追求完全视觉还原，而优先保留表格语义和坐标定位能力

---

## 7. 结构拆分方案

结构拆分要解决两个问题：

- 如何得到稳定的“文章结构单元”
- 如何让每个结构单元可定位、可持久化、可关联

因此建议分三级拆分。

### 7.1 一级拆分：文档骨架

用于识别文档主结构。

拆分规则：

- `h1 ~ h6` 形成章节树
- Excel `sheet` 作为一级结构节点
- PDF 中识别出的标题块形成章节节点

输出节点类型建议：

- `DOCUMENT`
- `DOC_SECTION`

### 7.2 二级拆分：内容单元

用于识别主要内容块。

拆分对象：

- `p`
- `li`
- `table`
- `figure`
- `tr`
- `td`
- `th`

输出节点类型建议：

- `DOC_PARAGRAPH`
- `DOC_TABLE`
- `DOC_TABLE_ROW`
- `DOC_TABLE_CELL`
- `DOC_LIST_ITEM`
- `DOC_FIGURE`

### 7.3 三级拆分：长文本片段

对于超长段落、超长单元格内容，可以做二次切片。

拆片原则：

- 优先在句号、分号、换行、列表边界处分割
- 每个片段控制在合理长度内
- 保留与原始段落节点的父子关系
- 保留原 XPath，同时增加文本偏移量

输出节点类型建议：

- `DOC_FRAGMENT`

---

## 8. XPath 与路径设计

仅靠标签名不足以支撑结构化查询，因此需要双重定位。

### 8.1 XPath

用于精确回定位 HTML 元素。

示例：

```text
/html/body/section[2]/table[1]/tr[3]/td[2]
```

### 8.2 逻辑路径

用于业务展示和语义表达。

示例：

```text
工程概况 > 建设规模 > 主变配置
```

或：

```text
1 > 1.2 > 1.2.1
```

### 8.3 节点最小定位属性

每个结构节点建议至少保留：

- `xpath`
- `heading_path`
- `depth`
- `source_tag`
- `seq_no`
- `source_file_id`

---

## 9. 结构节点持久化模型

为了让后续知识图谱、NER 和业务查询都建立在统一锚点上，结构节点必须持久化，而不是临时解析结果。

### 9.1 节点层级建议

```text
DOCUMENT
├── DOC_SECTION
│   ├── DOC_PARAGRAPH
│   ├── DOC_TABLE
│   │   ├── DOC_TABLE_ROW
│   │   │   ├── DOC_TABLE_CELL
│   ├── DOC_LIST_ITEM
│   └── DOC_FIGURE
└── DOC_FRAGMENT
```

### 9.2 持久化建议

第一版建议优先复用现有体系：

- `t_ay_node`
  - 存结构节点
- `NodeAttribute`
  - 存节点补充属性，如 XPath、文本、路径、页码、坐标
- `t_ay_node_relation`
  - 存节点间关系、节点到业务对象关系
- `t_ay_node_keyword`
  - 存关键词与 NER 标签

### 9.3 建议保留的节点属性

- `raw_html`
- `plain_text`
- `xpath`
- `heading_path`
- `depth`
- `seq_no`
- `source_file_id`
- `source_file_name`
- `page_no`
- `bbox`
- `cell_ref`
- `split_strategy`

---

## 10. NER 与关键词标签方案

### 10.1 为什么采用节点级抽取

如果对全文一次性做 NER，会有两个问题：

- 命中的实体无法明确追溯到结构位置
- 无法稳定构造业务查询解释链

因此建议以“节点”为最小抽取单元：

- 标题节点
- 段落节点
- 表格节点
- 单元格节点

### 10.2 抽取对象分类

#### 标题节点

更适合提取：

- 项目主题
- 章节主题
- 业务主题
- 对象名称

#### 段落节点

更适合提取：

- 地点
- 组织机构
- 人员
- 设备
- 工程属性
- 数值信息

#### 表格/单元格节点

更适合提取：

- 指标项
- 字段名
- 单位
- 数值
- 枚举值
- 键值对语义

### 10.3 推荐的标签字段

每条关键词/实体建议至少包含：

- `keyword_type`
- `keyword_key`
- `keyword_value`
- `source_node_id`
- `source_type`
- `confidence`

### 10.4 标签类型建议

建议覆盖以下类别：

- `PROJECT_NAME`
- `LOCATION`
- `ORGANIZATION`
- `PERSON`
- `EQUIPMENT`
- `VOLTAGE_LEVEL`
- `CAPACITY`
- `AREA`
- `LENGTH`
- `DATE`
- `COORDINATE`
- `REGULATION`
- `BUSINESS_TOPIC`
- `CUSTOM`

---

## 11. NER 技术路线

### 11.1 规则抽取

适合标准格式、强约束数据：

- 电压等级
- 容量
- 长度
- 面积
- 日期
- 坐标
- 编号

示例规则：

- `220kV`
- `240MVA`
- `15.6km`
- `12000m²`

### 11.2 AI 抽取

适合复杂语义实体：

- 项目名称
- 组织机构
- 地点
- 业务主题
- 法规主题
- 工程对象

### 11.3 混合抽取

推荐采用“规则 + AI”混合方式：

- 规则负责高确定性字段
- AI 负责语义理解与补充
- 最终统一输出到节点标签表

---

## 12. 知识图谱结构关联

文档泛化后的结构节点，是知识图谱构建的天然基础。

### 12.1 可构建的基础关系

- 文档包含章节
- 章节包含段落
- 章节包含表格
- 表格包含行
- 行包含单元格
- 节点命中关键词
- 节点引用其他节点
- 节点关联业务对象

### 12.2 节点关系类型建议

- `CONTAINS`
- `NEXT_SIBLING`
- `REFERENCES`
- `HAS_KEYWORD`
- `RELATES_TO_BUSINESS_OBJECT`
- `SUPPORTS_QUERY`

### 12.3 结构节点到业务节点的桥接

例如：

- 某段落命中“主变容量”
- 该段落节点关联到 `PROJECT_METRIC`
- 最终形成“结构节点 -> 指标对象”的业务关系

---

## 13. 业务查询关系设计

### 13.1 查询目标

用户最终不是只想查到“某个关键词出现过”，而是希望：

- 查到关键词出现在哪个文档/章节/段落
- 查到它关联的业务对象是什么
- 查到它对业务决策或业务展示有什么意义

### 13.2 查询链建议

```text
关键词
-> 关键词标签表
-> 结构节点
-> 节点关系
-> 业务对象
-> 业务解释结果
```

### 13.3 查询入口维度

建议支持以下维度：

- `keyword`
- `keyword_type`
- `heading_path`
- `file_type`
- `dataset_id`
- `business_relation_type`

### 13.4 返回结果建议

查询结果至少返回：

- 命中的关键词
- 关键词类型
- 命中的节点文本
- 节点路径
- 来源文件
- XPath 或结构定位信息
- 关联业务对象
- 关系解释链

示例：

```text
关键词：主变容量
命中节点：1.2.1 主变配置 / 段落3
来源文件：变电站站址选择及工程设想报告.docx
节点文本：主变容量按 240MVA 配置
关联业务对象：PROJECT_METRIC.PROJECT_MAIN_TRANSFORMER_CAPACITY
关系解释：关键词命中段落节点 -> 段落节点关联项目指标 -> 返回指标值
```

---

## 14. 与现有项目的结合点

### 14.1 已有可复用能力

#### `Dataset003Parser`

可复用点：

- `docx -> markdown`
- `docx -> html`
- `docx -> xml`
- 段落、标题、表格的解析能力

适合作为第一阶段试点入口。

#### `Dataset006Parser`

可复用点：

- 多格式文件解析入口
- PDF / DOC / DOCX 的通用处理骨架

适合作为后续统一入口的扩展基础。

#### `FileContentUtil`

可复用点：

- 不同类型文件读取全文能力

不足：

- 仅提供全文提取，不提供统一 HTML 语义层

### 14.2 建议新增的组件边界

- `NormalizedHtmlService`
- `WordHtmlAdapter`
- `PdfHtmlAdapter`
- `ExcelHtmlAdapter`
- `HtmlStructuralSplitter`
- `NodeKeywordTaggingService`
- `BusinessRelationAssembler`

### 14.3 当前项目中的推荐技术落地方式

结合当前 `Java + Spring Boot + Maven` 工程，建议文件转 HTML 能力按如下方式实现：

- `NormalizedHtmlService`
  - 作为统一入口
  - 根据扩展名路由到 `WordHtmlAdapter`、`PdfHtmlAdapter`、`ExcelHtmlAdapter`
- `WordHtmlAdapter`
  - 基于 `docx4j` 读取 Word 原生结构
  - 先输出 `semanticHtml`
  - 再通过 `Jsoup` 增强为 `structuralHtml`
- `PdfHtmlAdapter`
  - 基于 `PDFBox` 抽取文本块与坐标
  - 结合 `Tabula-java` 识别表格区域
  - 对扫描件通过 OCR 服务获得 block 结果后再组装 HTML
- `ExcelHtmlAdapter`
  - 基于 `Apache POI` 读取工作簿、工作表、单元格和合并区域
  - 按 `sheet -> table -> row -> cell` 输出 HTML
- `HtmlStructuralSplitter`
  - 基于 `Jsoup` 或 DOM 解析结构化 HTML
  - 统一拆分为章节、段落、表格、单元格等节点

推荐依赖组合：

- `docx4j`
- `Apache PDFBox`
- `Tabula-java`
- `Apache POI`
- `Jsoup`

其中：

- `docx` 是第一阶段最适合的试点格式
- `doc` 适合作为预处理格式，先转 `docx`
- PDF 与 Excel 在第一版应以“结构可定位、语义可拆分”为主，而不是追求完整视觉还原

---

## 15. 分阶段实施建议

### Phase 1：DOCX 试点

目标：

- 基于现有 `Dataset003Parser` 输出标准化 HTML
- 增加 `structuralHtml` 属性
- 实现基础的章节/段落/表格拆分

产出：

- DOCX 可生成 `semanticHtml`
- DOCX 可生成 `structuralHtml`
- 结构节点可持久化

### Phase 2：节点级关键词标注

目标：

- 实现规则抽取
- 接入 AI 抽取
- 将标签落到节点关键词表

产出：

- 标题、段落、表格节点具备标签能力

### Phase 3：业务关系桥接

目标：

- 建立节点到业务对象的关系规则
- 形成按关键词查询业务对象的链路

产出：

- 支持可解释的关键词业务查询

### Phase 4：扩展到 PDF / Excel

目标：

- 为 PDF 建立 HTML 归一适配器
- 为 Excel 建立工作表/表格归一适配器

产出：

- 多格式统一进入文档泛化链路

---

## 16. 风险与权衡

### 16.1 PDF 结构识别不稳定

问题：

- PDF 天然不如 Word 具备显式语义层次

缓解：

- 第一版保守推断
- 标题识别优先依赖字号/加粗/行距
- OCR PDF 先保留块结构，再逐步增强

### 16.2 XPath 漂移

问题：

- HTML 清洗、模板变化可能导致 XPath 不稳定

缓解：

- 同时保存 `seq_no` 和 `heading_path`
- XPath 作为精确定位，路径作为语义兜底

### 16.3 节点数量膨胀

问题：

- 表格和长文档容易生成大量节点

缓解：

- 第一版控制在章节/段落/表格/单元格层级
- 文本碎片拆分作为可选增强

### 16.4 NER 结果波动

问题：

- AI 抽取可能存在不稳定性

缓解：

- 规则结果优先
- AI 结果作为增强标签
- 查询解释链始终基于结构节点而非纯 AI 文本

---

## 17. 最终建议

从落地顺序看，最合理的路径是：

1. 先从 `docx -> structuralHtml` 做试点
2. 再把 HTML 拆成结构节点
3. 再做节点级标签化
4. 最后做业务关系桥接与查询
5. 再逐步把 PDF / Excel 纳入统一链路

这样能最大程度复用现有项目能力，避免一开始做过大改造。

---

## 18. 结论

这套方案的核心不是“再做一个解析器”，而是建立一个统一的文档泛化中间层。

这个中间层的价值在于：

- 上游统一承接 Word / PDF / Excel
- 中游统一输出 HTML / XPath / 结构节点
- 下游统一承接 NER、知识图谱、业务查询

最终使系统从“按文件类型单独解析”升级为“按统一结构语义驱动业务”。

这也是文章结构关联、文档泛化、知识图谱构建、关键词查询关系化能够长期复用的基础。
