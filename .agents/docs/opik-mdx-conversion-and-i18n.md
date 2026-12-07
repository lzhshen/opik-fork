# Opik docs-v2：MDX 转 MD 与简体中文现状调查

调查日期：2026-12-02  
调查范围：当前仓库的 `apps/opik-documentation`、相关全仓脚本/CI/pre-commit 配置，以及 Fern 官方文档和当前已发布的 Opik 文档站。  
操作边界：只做静态检查、只读统计和线上读取；未修改 `docs-v2`，未执行批量转换，未运行构建、lint 或测试。

## 一、三个问题的直接答案

| 问题 | 结论 |
| --- | --- |
| `docs-v2` 的 MDX 能否批量转成 MD？ | **能，但应优先使用 Fern 的“已发布站点 Markdown 导出”，不能把 370 个源文件直接改后缀就当成纯 Markdown。** Fern 官方提供 `fern docs export --format md`，会导出各页渲染后的 Markdown 和 `llms.txt`；当前仓库固定的 CLI 5.147.4 低于该功能要求的 5.197.0，需先升级并满足 Fern 托管、登录等前提。若目标是改造源文件，282/370 个文件含 JSX/HTML 标签，42/370 个文件含 MDX 表达式，必须做语义降级，而非仅改名。 |
| 是否已有现成一键转换/生成工具？ | **仓库内没有 MDX→MD 或批量 Markdown 导出的一键命令/脚本。** 现有 `npm run dev` 只启动预览，`npx fern generate --docs` 只发布，SEO 脚本只写 frontmatter，Optimizer 脚本反而生成 MDX。**Fern 上游有现成导出命令**，但它不是本仓库封装好的命令，且当前固定版本不满足最低版本。 |
| 是否已有简体中文文档？ | **仓库根目录有简体中文 `readme_CN.md`，但 Fern `docs-v2` 正文、文档网站导航/UI 配置和翻译目录均没有简体中文。** `readme_CN.md` 是独立的 GitHub README AI 机器翻译，不参与 Fern 文档路由，也不等于网站正文或 UI 已汉化。未发现文档翻译脚本或 i18n/locale 自动化。 |

## 二、仓库内转换、生成和自动化工具检查

### 2.1 现有命令都不是 MDX→MD

| 路径与位置 | 实际内容 | 与 MDX→MD 的关系 |
| --- | --- | --- |
| `apps/opik-documentation/documentation/package.json:2-7` | 唯一 script 为 `dev: cd fern && fern docs dev`；依赖 `fern-api: 5.147.4` | 本地预览，不导出 Markdown |
| `apps/opik-documentation/documentation/package-lock.json:1-9` | lockfile 同样固定 `fern-api: 5.147.4` | 没有转换工具依赖 |
| `apps/opik-documentation/documentation/fern/fern.config.json:1-4` | `organization: opik`，`version: 5.147.4` | 当前 CLI 固定版本低于官方 Markdown 导出的 5.197.0 最低版本 |
| `.github/workflows/documentation_deploy.yml:21-34` | `npm install` 后执行 `npx fern generate --docs` | 发布网站，不写出本地 MD |
| `.github/workflows/documentation_preview_link.yml:25-38` | 执行 `npx fern generate --docs --preview` | 生成预览 URL，不导出 MD；后续 linkinator 也只是链接检查 |
| `.github/workflows/documentation_cookbook_tests.yml:54-68` | 安装/执行 Notebook | 测试 cookbook，不做 MDX/MD 转换 |
| `.github/workflows/documentation_image_optimizer.yml` | 压缩文档图片 | 与正文格式无关 |
| `.github/workflows/deploy_python_sdk_docs.yml` | Sphinx 构建并上传 Python SDK HTML | 是另一套 SDK 参考文档，不是 docs-v2 转换 |

全仓 `package.json` 枚举检查了 15 个清单：documentation、frontend、cursor extension、genui 及其 js/dev-host、TypeScript SDK 及其 configure 和 5 个 integration 包、E2E 与 visual-tests。只有 `apps/opik-documentation/documentation/package.json` 含 Fern 文档命令，且只有上述 `dev`。

### 2.2 生成脚本存在，但方向或用途不同

- `apps/opik-documentation/documentation/scripts/generate_seo_metadata.py:1-19`
  - 提供 `--dry-run`、`--apply`、`--section`。
  - 读取 `docs.yml` 和 MDX，调用 OpenAI 生成 SEO 字段，再写回 MDX frontmatter；`get_page_content_preview()` 中移除标签/表达式只是为了给 LLM 的摘要，不是输出转换器。
- `sdks/opik_optimizer/scripts/generate_fern_docs.py:471-506`
  - `--write` 从 Optimizer 类/docstring 生成内容，目标明确是 `docs-v2/development/optimization-runs/advanced/api_reference.mdx`。
  - 因而是**生成/覆盖 MDX**，不是 MDX→MD。
  - `.github/workflows/sdks_generate_openapi_spec_and_fern_code.yml:67-69,89-93` 自动调用该脚本并暂存上述 MDX。
- `apps/opik-documentation/documentation/templates/README.md:50-55`
  - `integration_template_{code,openai,litellm,otel}.md` 是人工编写模板；流程要求复制到 `fern/docs-v2/integrations/[integration_name].mdx` 并替换占位符，没有转换器。
- `apps/opik-documentation/documentation/fern/docs-v2/contributing/guides/documentation.mdx:51-55`
  - 明确写着 Notebook “are not converted automatically”，修改 Notebook 后要在同一 PR 手工同步对应 MDX。

### 2.3 pre-commit 与搜索结果

- `.pre-commit-config.yaml:396-410` 唯一相关 hook 是 `markdownlint`，匹配 `\.md$`，注释明确 `.mdx docs are out of scope`；没有 Fern、docs-v2、翻译或 MDX 转换 hook。
- 根 `Makefile`、`scripts/**` 已检查。其中的 frontmatter/`.mdc` 转换用于 AI 编辑器规则同步，与 docs-v2 无关。
- 在 `apps/opik-documentation`、`.github/workflows` 和 `scripts` 搜索 `mdx-to-md`、`mdx2md`、`mdx_to_md`、`remark-mdx`、`pandoc`、`fern docs export`、`export_md/export_markdown`、`generate_md/generate_markdown`、`markdown_generator`：**零匹配**。
- 因而不能把 SEO 生成、Optimizer MDX 生成、Fern 发布或 Markdown lint 误称为现成转换命令。

### 2.4 网站已有的 Markdown 入口不是仓库内一键导出

- `apps/opik-documentation/documentation/fern/docs.yml:67-70` 有 **Copy to LLM**，指向 `https://www.comet.com/docs/opik/llms-full.txt`。
- 当前实际读取该 URL 会解析到 `llms.txt` 索引，而不是全站拼接正文；Fern 当前官方 `llms.txt` 文档也明确说明其不再生成 `llms-full.txt`，推荐索引加单页 Markdown。
- 当前 `https://www.comet.com/docs/opik/llms.txt` 可读取，并列出各页的 `.md` URL；`https://www.comet.com/docs/opik/quickstart.md` 也确实返回降级后的 Markdown。
- 这些是 Fern 托管站的线上输出，不是仓库中的批量下载脚本。若需要完整批量产物，优先用官方 `docs export`，不要把现有 **Copy to LLM** 链接等同于全站 MD 导出。

## 三、docs-v2 内容统计与直接改后缀的风险

### 3.1 统计方法

对 `apps/opik-documentation/documentation/fern/docs-v2/**/*.mdx` 做只读词法统计：

- 文件总数和 frontmatter 按完整文件计算。
- JSX、表达式、import/export 统计先移除文件头 frontmatter，再排除 fenced code block 和 inline code，避免把 Python/TypeScript 示例误计为 MDX 模块语法。
- JSX 统计匹配开始标签；表达式统计未转义的 `{`，包括 JSX 属性表达式。
- 这是用于评估转换工作量的词法扫描，不是 MDX AST 校验；“无 MDX 构造”只表示候选，不保证已满足某个特定 CommonMark/GFM 渲染器的全部要求。

### 3.2 统计结果

| 构造 | 文件数 | 占 370 个 MDX 的比例 | 说明 |
| --- | ---: | ---: | --- |
| docs-v2 中的 `.mdx` | 370 | 100% | 同目录 `.md` 为 **0** |
| YAML frontmatter | 293 | 79.2% | Fern 官方允许 `.md` 和 `.mdx` 使用 frontmatter，因此在 Fern 内迁移时不要求删除 |
| JSX/HTML 开始标签 | 282 | 76.2% | 含 Fern 组件和少量原生 HTML；纯 Markdown 化必须处理 |
| MDX 表达式 `{...}` | 42 | 11.4% | 常见为 `optional={true}`、`cols={3}`、嵌套 `icon={<img ... />}` |
| MDX 顶层 `import` | 0 | 0% | 代码围栏内的 SDK import 已排除 |
| MDX 顶层 `export` | 0 | 0% | 代码示例中的 export 已排除 |
| 未检出 JSX/表达式/import/export | 87 | 23.5% | 仅可作为优先改名候选，仍需检查导航引用和目标渲染器 |
| 上述 87 个中也无 frontmatter | 44 | 11.9% | 最接近普通 Markdown 的子集 |

高频开始标签包括：`ParamField` 1309 处、`Tab` 326、`img` 317、`Frame` 295、`Card` 232、`Step` 228、`Tip` 227、`Note` 193、`Accordion` 133、`Tabs` 127、`CodeBlocks` 97、`Warning` 92、`Steps` 76。这里既有 Fern 组件，也有原生 `<img>`、`<video>` 等 HTML。

另外，`apps/opik-documentation/documentation/fern/docs.yml` 中有 **301 处 `.mdx` 路径引用**，例如 `docs.yml:103-109` 的 `./docs-v2/home.mdx`、`./docs-v2/quickstart.mdx`。源文件改名必须同步这些引用；370 个文件与 301 处引用数量不同并不意味着可忽略未逐个列出的 changelog 等目录型内容。

### 3.3 抽样证据

- `docs-v2/quickstart.mdx:13-15`：`Frame` 包裹 `<img>`。
- `docs-v2/quickstart.mdx:30-100` 起：`Tabs` → `Tab` → `Steps` → `Step` 多层嵌套，承载不同 SDK 的条件式阅读结构。
- `docs-v2/quickstart.mdx:275-281`：`CardGroup cols={3}`，以及 `Card icon={<img ... />}` 嵌套表达式。
- `docs-v2/contributing/guides/documentation.mdx:12-14,24-61`：`Tip`、`AccordionGroup`、`Accordion`、`Steps` 等组件。
- `docs-v2/development/optimization-runs/advanced/api_reference.mdx:107-121`：大量 `ParamField optional={true}`；该文件还由上述生成脚本自动维护。

已发布的 `quickstart.md` 展示了 Fern 降级的实际价值：源文件的 `Frame/img` 变为标准图片语法，各 `Tab` 内容变为 `#### Python SDK`、`#### TypeScript SDK` 等标题，`Card` 变为链接标题，而代码示例保持不变。这与“把 `.mdx` 改成 `.md`”有本质区别。

### 3.4 风险判断

1. **仅改后缀不等于纯 Markdown。** 282 个文件会留下自定义 JSX，42 个文件会留下 JS/MDX 表达式；普通 Markdown 阅读器不会按 Fern 语义执行它们。
2. **交互结构可能丢失或变成噪声。** Tabs、Steps、Accordion、Cards、ParamField 不只是换皮标签，还表达分组、顺序、参数元数据和链接。需要逐类确定降级为标题、列表、表格、引用块还是图片。
3. **导航会失效。** 改名而不同步 `docs.yml` 的 301 处引用，会让源路径与配置不一致。
4. **frontmatter 不是 Fern 内迁移的障碍，但跨平台需另行确认。** Fern 明确支持 `.md` frontmatter；其他渲染器可能只把它当 YAML 元数据或不支持 Fern 专有字段。
5. **代码围栏也含 Fern 扩展信息。** 例如 ```` ```bash wordWrap ````、```` ```python title="Python" ````；它们仍是代码围栏，但 `wordWrap/title/language/maxLines` 等并非所有 Markdown 工具都理解。
6. **自动生成页不能只转换产物。** 若将 Optimizer API Reference 源迁移为纯 MD，必须同步修改 `generate_fern_docs.py` 的输出路径及生成格式，否则下次自动生成会重新写 MDX 或覆盖人工降级结果。
7. **导出产物与源文件用途不同。** Fern 导出的是某一已发布版本的快照，适合离线阅读/归档；它不保留可继续编辑的 Fern 组件源语义，也不应反向覆盖 docs-v2。

## 四、Fern 官方能力：版本与前提不能省略

### 4.1 `.md` 与 `.mdx`

Fern 官方 [Markdown basics](https://buildwithfern.com/learn/docs/writing-content/markdown-basics) 明确允许手工创建 `.md` 或 `.mdx` 页面，并从 `docs.yml` 导航引用。官方 [Page settings](https://buildwithfern.com/learn/docs/configuration/page-level-settings) 也明确 frontmatter 可位于 `.md` 或 `.mdx` 顶部。

因此：

- 对已经是普通 Markdown 语法的页面，Fern 层面可以使用 `.md`。
- 对仍依赖 JSX/表达式的页面，保留 `.mdx` 才是符合源内容的选择；改扩展名本身不会完成语法降级。

### 4.2 官方批量 Markdown 导出

Fern 官方 [Export your docs](https://buildwithfern.com/learn/docs/preview-publish/export) 和 [CLI docs commands](https://buildwithfern.com/learn/cli-api-reference/cli-reference/docs-commands#fern-docs-export) 给出：

```bash
fern docs export --format md --output ./docs-markdown
```

其行为与前提：

- 输出每个页面的 Markdown 和 `llms.txt`。
- 来源是**最新已发布的 Fern 托管站点快照**，不是直接读取本地 MDX 后逐文件改名。
- 需要 **Fern CLI 5.197.0+**、Fern 托管的已发布站点，以及属于 `fern.config.json` 中组织的登录账号或 CI `FERN_TOKEN`。
- 输出目录在写入前会清空（`.git` 除外），实际使用时应选独立的新目录。
- 每组织每天 HTML/Markdown/PDF 合计 150 次导出；只支持 Fern-hosted 站点。

**当前仓库的 `package.json`、lockfile 和 `fern.config.json` 都是 5.147.4，所以不能声称当前固定版本已经具备该命令。** 本调查未升级、未登录、未执行导出。

### 4.3 单页 Markdown 与 `llms.txt`

Fern 官方 [Markdown access](https://buildwithfern.com/learn/docs/ai-features/markdown) 说明：任意可路由页面可追加 `.md`/`.mdx`，或发送 `Accept: text/markdown`；交互组件会渲染为代码块或结构化内容。官方 [`llms.txt`](https://buildwithfern.com/learn/docs/ai-features/llms-txt) 说明索引自动维护，并建议用索引发现页面后逐页获取 Markdown。

当前 Opik 线上 `llms.txt` 和 `quickstart.md` 与这一官方行为一致，证明“获得 MD 内容”不只有改源码这一条路。

### 4.4 Fern 本地化

Fern 官方 [Localization](https://buildwithfern.com/learn/docs/localization/overview) 当前说明：

- 支持从一套源文档发布多语言、语言切换器、按 locale 的 URL 和搜索；译文由使用方提供，Fern 不负责自动翻译正文。
- 这是 **Enterprise plan** 功能，且仍标注为 active development/early access；Ask Fern、部分 `fern check` 错误和 API Reference 本地化仍在完善。
- 要求升级到**最新 CLI**，不能据此推断固定的 5.147.4 已支持。
- `docs.yml` 使用 `translations` 声明语言；支持 `zh`，官方示例也明确列出 BCP 47 的 `zh-Hans-CN`。
- 除翻译正文外，还必须在 `fern/translations/{locale}/` 下提供对应导航覆盖；只放翻译 MDX 而不注册本地化导航，页面仍会回退默认语言。

## 五、简体中文、翻译脚本和 UI 的搜索证据

### 5.1 docs-v2 正文与文档网站

- 对 `apps/opik-documentation/documentation/fern/docs-v2` 搜索 Unicode 汉字 `[一-鿿]`：**零匹配**。
- 对整个 `apps/opik-documentation`（排除 Notebook）搜索同一汉字范围：**零匹配**。
- 搜索 `fern/translations/**`、docs-v2 下 `*zh*`/`*CN*`、以及 app 下 `i18n/locales/locale/translations` 路径：**无匹配文件/目录**。
- 在 Fern 配置和文档脚本中搜索 `zh-CN`、`zh_CN`、`zh-Hans`、`readme_CN`、`简体中文`、`i18n`、`locale`：没有中文 locale 或翻译配置；唯一站点级相关项是 `docs.yml:11` 的 `og:locale: "en_US"`，它是 SEO/OpenGraph 元数据，不是语言切换器。
- `docs.yml:21,67-85` 的站点标题、Copy to LLM、Documentation、Integrations、Self-hosting Opik 等 UI/导航文本均为英文。
- `docs.yml:1052` 的 **Multi-Language** 是 SDK/集成导航分组，不是文档 locale 配置。
- 在 `.github/workflows`、根 `scripts`、documentation 和 Optimizer scripts 中搜索 `readme_CN`、中文 locale、翻译文档工作流等：**未发现翻译自动化**。

补充区分 Opik 应用前端：对 `apps/opik-frontend/src` 和 `apps/opik-frontend/package.json` 搜索 `i18n`、`react-intl`、`useTranslation`、中文 locale 等，未找到中文资源或本地化框架；出现的 `localeCompare`/`toLocaleString` 是排序和数字格式化 API，不是 UI 翻译。这一结果与 Fern 文档网站是两套独立界面。

### 5.2 根目录 `readme_CN.md`

- `README.md:1` 和 `readme_CN.md:1` 都有语言链接，其中包含“简体中文”。
- `readme_CN.md:3` 明确声明“此文件使用AI进行机器翻译”，正文是中文项目介绍。
- `.agents/skills/documentation/SKILL.md:102-106` 说明非英文 README 是从根 `README.md` 通过 AI 重译，并要求保留机器翻译声明；这是维护规范，不是可执行翻译脚本。
- `fern/docs.yml` 没有引用根 `readme_CN.md`，所以它不是 docs-v2 页面，也不是网站 UI 汉化资源。
- `.agents/docs/` 下的中文调查材料属于内部分析文档，同样不是发布文档正文。

因此准确表述应是：**“有简体中文 GitHub README；没有简体中文 Fern 文档正文/导航，也没有现成的文档翻译流水线。”**

## 六、推荐方案

### 方案 A：目标是获得批量、可读的 MD——优先官方导出，不改 docs-v2

1. 保持 MDX 作为 Fern 源格式，避免无收益地破坏组件。
2. 在单独的工具升级变更中，将 `package.json`、lockfile 和 `fern.config.json` 的 Fern CLI 升级到受支持且经验证的 5.197.0 或更高版本；先检查升级对现有发布的影响。
3. 发布需要导出的版本，准备有权限的 Fern 登录或 `FERN_TOKEN`。
4. 在独立输出目录执行：

   ```bash
   cd apps/opik-documentation/documentation
   npx fern docs export --format md --output <独立输出目录>
   ```

5. 抽查 Tabs、ParamField、Cards、图片、站内链接和自动生成 API Reference，确认导出符合下游阅读器要求；不要覆盖输出目录中的已有文件，也不要把导出物回写 docs-v2。

如果只是临时读取少量页面，可直接从线上 `llms.txt` 找到对应 `.md` 页面。若自行爬取全站，则需要另写下载器并处理分页、媒体、链接和限流；仓库当前没有这样的一键工具，而且既然官方导出可用，不建议重复造轮子。

### 方案 B：目标是把仓库源文件真正迁移为纯 Markdown

1. 先定义“纯 Markdown”的目标方言（CommonMark、GFM 或某个特定渲染器）及 frontmatter/代码围栏属性兼容范围。
2. 先处理 87 个未检出 MDX 构造的候选，并同步 `docs.yml`；不要一次性把 370 个文件机械改名。
3. 对其余文件使用能解析 MDX AST 的工具，制定逐组件降级规则，而不是正则删除标签：
   - `Tabs/Tab` → 有序标题分节或按目标受众拆页；
   - `Steps/Step` → 有序列表/标题；
   - `Tip/Note/Warning/Info` → GFM alert 或标准引用块；
   - `Frame/img` → Markdown 图片，保留 alt 与资源路径；
   - `Card/CardGroup` → 链接列表；
   - `Accordion` → 标题加正文，或目标方言明确支持的 `<details>`；
   - `ParamField` → 参数表格/定义列表，保留类型、required/optional、default 和说明；
   - `cols={3}`、`optional={true}`、`icon={<img ... />}` → 在转换时求值并物化，不保留 JS。
4. 同步修改 Optimizer 生成器的输出和路径，避免自动生成流程回退到 MDX。
5. 转换后验证源导航、MDX/Markdown 解析、预览、内部链接、图片与内容等价性，并对转换前后各页做结构/文本差异检查。上述验证是后续实施建议，本调查未执行。

如果最终仍由 Fern 发布且没有“必须纯 Markdown”的外部约束，保留 MDX、另用方案 A 产出 MD，通常比全量源码降级更简单且损失更小。

### 方案 C：目标是增加简体中文文档站

1. 先确认 Fern Enterprise 计划和最新 CLI 的升级可行性；不要把当前 5.147.4 当作已具备本地化能力。
2. 按 Fern 当前 Localization 指南增加默认英文和 `zh-Hans-CN`（或明确选择 `zh`）配置，并同时维护翻译正文与本地化导航。
3. 建立英文源 → 中文译文的同步/审校流程；Fern 只提供发布与回退机制，不自动提供译文。
4. 将 `readme_CN.md` 继续作为独立 GitHub README 维护，不把它复用为 docs-v2 全站翻译的替代品。

## 七、主要一手来源

仓库：

- `apps/opik-documentation/documentation/package.json`
- `apps/opik-documentation/documentation/package-lock.json`
- `apps/opik-documentation/documentation/fern/fern.config.json`
- `apps/opik-documentation/documentation/fern/docs.yml`
- `apps/opik-documentation/documentation/scripts/generate_seo_metadata.py`
- `apps/opik-documentation/documentation/templates/README.md`
- `apps/opik-documentation/documentation/fern/docs-v2/contributing/guides/documentation.mdx`
- `sdks/opik_optimizer/scripts/generate_fern_docs.py`
- `.github/workflows/documentation_{deploy,preview_link,cookbook_tests,image_optimizer}.yml`
- `.github/workflows/deploy_python_sdk_docs.yml`
- `.github/workflows/sdks_generate_openapi_spec_and_fern_code.yml`
- `.pre-commit-config.yaml`
- `README.md`、`readme_CN.md`
- `.agents/skills/documentation/SKILL.md`

Fern 官方：

- [Markdown basics](https://buildwithfern.com/learn/docs/writing-content/markdown-basics)
- [Page settings / frontmatter](https://buildwithfern.com/learn/docs/configuration/page-level-settings)
- [Export your docs](https://buildwithfern.com/learn/docs/preview-publish/export)
- [CLI docs commands](https://buildwithfern.com/learn/cli-api-reference/cli-reference/docs-commands)
- [Markdown access](https://buildwithfern.com/learn/docs/ai-features/markdown)
- [`llms.txt`](https://buildwithfern.com/learn/docs/ai-features/llms-txt)
- [Localization](https://buildwithfern.com/learn/docs/localization/overview)

Opik 当前发布站只读验证：

- [文档 Markdown 索引](https://www.comet.com/docs/opik/llms.txt)
- [Quickstart 的 Markdown 版本](https://www.comet.com/docs/opik/quickstart.md)
