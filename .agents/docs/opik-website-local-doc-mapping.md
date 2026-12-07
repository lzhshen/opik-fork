# Opik 官网左侧目录与本地文档源映射

> 核查日期：2026-12-02。事实来源仅为当前仓库与 [Opik 官网](https://www.comet.com/docs/opik/)。本报告中的仓库路径均相对于仓库根目录。

## 1. 结论

1. **官网目录的本地真源是 `apps/opik-documentation/documentation/fern/docs.yml`。** 文件第 1–3 行把 Fern 实例绑定到 `www.comet.com/docs/opik`，第 76–96 行定义 5 个 Tab，第 97–1257 行定义各 Tab 的左侧导航；官网运行时导航与这些分组一致。仓库自己的文档贡献指南也明确要求参考 `docs.yml` 维护整体结构（`apps/opik-documentation/documentation/fern/docs-v2/contributing/guides/documentation.mdx:51-55`）。
2. 官网不是一个单一左侧树，而是 **5 个顶部 Tab、每个 Tab 一棵左侧树**：Documentation、Integrations、Cost Intelligence、Self-hosting Opik、SDK & API reference。`llms.txt` 将页面压平，不能单独还原 Tab、分组、折叠状态、重复入口和特殊节点。
3. **所有普通 Fern 页面的 `path` 都指向 `apps/opik-documentation/documentation/fern/docs-v2/`。** 当前配置共有 301 个普通页面入口、294 个唯一 MDX 源文件；301 个入口全部存在，没有指向 `documentation/docs/` 的普通页面。
4. `docs-v2/` 当前共有 370 个 MDX 文件，恰好由 **294 个导航普通页源文件 + 76 个主 Changelog 条目**组成；没有额外未归类 MDX 文件。
5. 三类“Reference”必须分开处理：REST API Reference 是 OpenAPI 自动生成树；Python SDK Reference 是独立 Sphinx 站点链接；Optimizer 的 API Reference 则只是普通 MDX 页面。
6. 当前没有独立顶级 Cookbook。Cookbook 内容散在 Development、Evaluation 和 Integrations 中；旧的 `/cookbook/...` URL 由重定向规则转到新位置。

## 2. 数量与覆盖情况

| 项目 | 当前核查结果 |
|---|---:|
| 顶部 Tab | 5 |
| 各 Tab 的顶层导航项合计 | 34 |
| `docs.yml` 普通 `page` 入口 | 301 |
| 唯一普通页 MDX 源文件 | 294 |
| 主 Changelog 本地条目 / 官网条目 | 76 / 76，日期集合完全一致 |
| REST API 本地有效 operation / 官网 endpoint 页面 | 348 / 348 |
| 旧 Cookbook Notebook | 32 个 `.ipynb` |
| Python SDK Reference 的 RST 文件 | 126 个 |

普通页入口按 Tab 分布为：Documentation 155、Integrations 96、Cost Intelligence 11、Self-hosting 22、SDK & API reference 17。上述数量包含 7 个“同一 MDX 在另一个导航位置再次出现”的入口，因此总数 301 大于唯一源文件数 294。

## 3. 通用 URL → 本地文件规则

### 3.1 必须以 `docs.yml` 为路由表，不能直接把 URL 改成 `.mdx`

解析顺序如下：

1. 从 `docs.yml:76-96` 取得 Tab 的基础 slug：
   - Documentation：`/`
   - Integrations：`/integrations`
   - Cost Intelligence：`/cost-intelligence`
   - Self-hosting Opik：`/self-host`
   - SDK & API reference：`/reference`
2. 在对应 `navigation[].layout` 中逐层寻找节点。普通 section 把自己的 `slug` 加入 URL；`skip-slug: true` 的 section **只形成视觉分组，不增加 URL 层级**。
3. 普通页面的公开路径是“Tab slug + 有效祖先 section slug + 页面 slug”。页面 `path` 相对于 `apps/opik-documentation/documentation/fern/` 解析。
4. 官网 `llms.txt` 所述“页面 URL 后追加 `.md`”是 Fern 的远程 Markdown 表示形式，**不是本地文件定位规则**。

以下实例说明为什么必须查配置：

| 官网 URL（省略 `https://www.comet.com/docs/opik`） | 本地源文件 | 配置证据 |
|---|---|---|
| `/` | `apps/opik-documentation/documentation/fern/docs-v2/home.mdx` | `docs.yml:103-105` |
| `/quickstart` | `apps/opik-documentation/documentation/fern/docs-v2/quickstart.mdx` | `docs.yml:107-109` |
| `/tracing/overview` | `apps/opik-documentation/documentation/fern/docs-v2/observability/overview.mdx` | `docs.yml:147-152` |
| `/development/agent-playground` | `apps/opik-documentation/documentation/fern/docs-v2/observability/agent_sandbox.mdx` | `docs.yml:210-218` |
| `/development/prompt-library/overview` | `apps/opik-documentation/documentation/fern/docs-v2/prompt_engineering/overview.mdx` | `docs.yml:222-227` |
| `/evaluation/advanced/building-test-suites` | `apps/opik-documentation/documentation/fern/docs-v2/evaluation/building_evaluation_suites.mdx` | `docs.yml:414-419` |
| `/self-host/migrate-to-cloud` | `apps/opik-documentation/documentation/fern/docs-v2/self-host/migrate_to_cloud.mdx` | `docs.yml:1159-1164` |
| `/reference/typescript-sdk/overview` | `apps/opik-documentation/documentation/fern/docs-v2/integrations/typescript-sdk.mdx` | `docs.yml:1203-1209` |

### 3.2 本节后续表格的路径约定

为避免重复长前缀，表格中的 `docs-v2/...` 均表示：

`apps/opik-documentation/documentation/fern/docs-v2/...`

`docs.yml` 均表示：

`apps/opik-documentation/documentation/fern/docs.yml`

所有列出的文件和目录均已在当前工作区核实存在。

## 4. 完整顶层与重要二级分组映射

### 4.1 Documentation Tab

Tab 定义：`docs.yml:77-80`；导航整体：`docs.yml:98-705`；[官网 Documentation 运行时导航](https://www.comet.com/docs/opik/_fern-files/_nav/b7bd60b09c6dc1f5.json)。

| 顶层分组 / 重要子分组 | 官网 URL 或规则 | 本地源 | 类型与证据 |
|---|---|---|---|
| Getting Started：Home、Quickstart、Ollie、FAQ、Upgrading to Opik 2.0 | `/`、`/quickstart`、`/ollie`、`/faq`、`/opik-v2-upgrade` | `docs-v2/home.mdx`、`docs-v2/quickstart.mdx`、`docs-v2/ollie.mdx`、`docs-v2/faq.mdx`、`docs-v2/opik_v2_upgrade.mdx` | 普通单页；`docs.yml:100-110,131-145` |
| Getting Started / MCP Server | `/mcp-server`、`/mcp-server/{use-cases,tools,advanced-setup,faq}` | `docs-v2/prompt_engineering/mcp-server.mdx` 与 `docs-v2/prompt_engineering/mcp-server/` | 普通页；section 本身 `skip-slug`；`docs.yml:111-130` |
| Getting Started / Changelog | `/changelog`；条目 `/changelog/YYYY/M/D` | `docs-v2/changelog/` | **特殊 changelog 目录节点**，不是单页；`docs.yml:139-142` |
| Observability：5 个直接页面 | `/tracing/{overview,getting-started,concepts,debug-agents,diagnostics}` | `docs-v2/observability/` 与 `docs-v2/tracing/concepts.mdx` | 普通页；`docs.yml:147-164` |
| Observability / Advanced | `/tracing/advanced/...` | 主要为 `docs-v2/tracing/advanced/`；Export/Migrate 数据页在 `docs-v2/observability/` | 普通页；`docs.yml:165-200` |
| Observability / Dashboards | `/tracing/dashboards/...` | `docs-v2/tracing/dashboards/` | 普通页；`docs.yml:201-209` |
| Development：Overview、Agent/Prompt playground | `/development/{overview,agent-playground,prompt-playground}` | `docs-v2/development/`、`docs-v2/observability/`、`docs-v2/prompt_engineering/` | 三个 URL 分别跨三个源目录；`docs.yml:210-221` |
| Development / Prompt library | `/development/prompt-library/...` | `docs-v2/prompt_engineering/` | 普通页；`docs.yml:222-239` |
| Development / Optimization runs：直接页面 | `/development/optimization-runs/...` | `docs-v2/development/optimization-runs/` | 普通页，含自己的 Changelog、Known Issues；`docs.yml:240-270` |
| Development / Optimization runs / Optimization | `/development/optimization-runs/optimization/...` | `docs-v2/development/optimization-runs/optimization/` | 普通页；`docs.yml:271-309` |
| Development / Optimization runs / Optimization Algorithms | `/development/optimization-runs/algorithms/...` | `docs-v2/development/optimization-runs/algorithms/` | 普通页；`docs.yml:310-348` |
| Development / Optimization runs / Cookbooks & Tutorials | `/development/optimization-runs/cookbooks/...` | `docs-v2/development/optimization-runs/cookbooks/`；另复用 `docs-v2/development/optimization-runs/quickstart_notebook.mdx` | 普通 MDX，不是统一自动生成 Cookbook；`docs.yml:349-367` |
| Development / Optimization runs / Advanced Topics | `/development/optimization-runs/advanced/...` | `docs-v2/development/optimization-runs/advanced/` | 普通页，包括普通 MDX 的 API Reference；`docs.yml:368-398` |
| Evaluation：4 个直接页面 | `/evaluation/{overview,getting-started,concepts,annotation_queues}` | `docs-v2/evaluation/` | 普通页；`docs.yml:399-413` |
| Evaluation / Advanced | `/evaluation/advanced/...` | `docs-v2/evaluation/advanced/`；Building Test Suites 位于 `docs-v2/evaluation/building_evaluation_suites.mdx` | 普通页；`docs.yml:414-443` |
| Evaluation / Metrics | `/evaluation/metrics/...` | `docs-v2/evaluation/metrics/` | 普通页；`docs.yml:444-527` |
| Evaluation / Tutorials | 仍为 `/evaluation/...`，没有 `/tutorials` 段 | `docs-v2/evaluation/` | `skip-slug: true` 且默认折叠的普通页组；`docs.yml:528-549` |
| Guardrails | `/guardrails/...` | `docs-v2/guardrails/` | 6 个普通页，无下级分组；`docs.yml:550-570` |
| Production / Online evaluation | `/production/online-evaluation/...` | `docs-v2/production/online-evaluation/` | 普通页；`docs.yml:571-579` |
| Production / Gateway | `/production/gateway-guardrails/...` | `docs-v2/production/gateway-guardrails/` | 普通页；`docs.yml:580-588` |
| Production / Alerts | `/production/alerts/...` | `docs-v2/production/alerts/` | 普通页；`docs.yml:589-594` |
| Administration：3 个直接页面 | `/administration/{overview,roles_and_permissions,data_anonymization}` | `docs-v2/administration/` | 普通页；`docs.yml:595-606` |
| Administration / Workspace Settings | `/administration/workspace-settings/...` | `docs-v2/administration/workspace-settings/` | 普通页；`docs.yml:607-624` |
| Administration / Admin Dashboard | `/administration/admin-dashboard/...` | `docs-v2/administration/admin-dashboard/` | 普通页；`docs.yml:625-645` |
| Administration / Authentication | `/administration/authentication/...` | `docs-v2/administration/authentication/` | 普通页；`docs.yml:646-660` |
| Contributing：Contribution Overview | `/contributing/overview` | `docs-v2/contributing/overview.mdx` | 普通单页；`docs.yml:661-667` |
| Contributing / Specific Contribution Guides | `/contributing/guides/...` | `docs-v2/contributing/guides/` | 普通页；`docs.yml:668-698` |
| Contributing / Developer Programs | `/contributing/developer-programs/...` | `docs-v2/contributing/developer-programs/` | 普通页；`docs.yml:699-705` |

### 4.2 Integrations Tab

Tab 定义：`docs.yml:81-84`；导航：`docs.yml:706-1058`；[官网 Integrations 运行时导航](https://www.comet.com/docs/opik/_fern-files/_nav/52e68304008d6d2a.json)；[分节索引](https://www.comet.com/docs/opik/integrations/llms.txt)。

除 MCP 的 5 个复用入口外，本 Tab 的普通页都在 `docs-v2/integrations/`。大多数分组为 `skip-slug: true`，所以 TypeScript、Python、No-Code 等名称只是左侧分组，不会成为 `/integrations/typescript/...` 之类的 URL。

| 顶层分组 / 重要子分组 | 官网 URL 规则 | 本地源 | 类型与证据 |
|---|---|---|---|
| Overview | `/integrations/overview` | `docs-v2/integrations/overview.mdx` | 普通单页；`docs.yml:708-710` |
| AI Coding Assistants：直接页面 | `/integrations/{coding-agents,claude-code,cursor,github-copilot,openai-codex}` | `docs-v2/integrations/` | 普通页；`docs.yml:711-717,737-748` |
| AI Coding Assistants / MCP Server | `/integrations/mcp-server/...` | 复用 `docs-v2/prompt_engineering/mcp-server.mdx` 和 `docs-v2/prompt_engineering/mcp-server/` | 同一 MDX 的第二套导航入口；`docs.yml:718-736` |
| TypeScript / Frameworks、Model Providers；Opik TypeScript SDK | `/integrations/<页面 slug>` | `docs-v2/integrations/` | 普通页；`docs.yml:749-782` |
| Python / Frameworks、Model Providers、Dataset Management、Evaluation、Gateways、Other；两个 SDK 直接页面 | `/integrations/<页面 slug>` | `docs-v2/integrations/` | 普通页；`docs.yml:783-996` |
| Java | `/integrations/{spring-ai,quarkus-langchain4j}` | `docs-v2/integrations/` | 普通页；`docs.yml:997-1006` |
| .NET / Frameworks | `/integrations/microsoft-agent-framework-dotnet` | `docs-v2/integrations/` | 普通页；`docs.yml:1007-1016` |
| Ruby | `/integrations/opentelemetry-ruby-sdk` | `docs-v2/integrations/` | 普通页；`docs.yml:1017-1023` |
| No-Code | `/integrations/{dify,flowise,hermes,langflow,n8n,openclaw,openwebui,prompt-flow}` | `docs-v2/integrations/` | 8 个普通页；`docs.yml:1024-1051` |
| Multi-Language | `/integrations/opentelemetry` | `docs-v2/integrations/` | 普通单页；`docs.yml:1052-1058` |

集成 slug 同时存在 `openai_agents`、`llama_index` 这类下划线形式和大量连字符形式，不能根据产品名或 URL 猜文件名；应逐页读取 `docs.yml` 的 `path`。

### 4.3 Cost Intelligence Tab

Tab 定义：`docs.yml:89-92`；导航：`docs.yml:1059-1099`；[官网运行时导航](https://www.comet.com/docs/opik/_fern-files/_nav/31b97f5305cee7c7.json)；[分节索引](https://www.comet.com/docs/opik/cost-intelligence/llms.txt)。

| 顶层项 / 子分组 | 官网 URL | 本地源 | 类型与证据 |
|---|---|---|---|
| 5 个直接页面：Overview、Reduce coding agent spend、Roll out cost policies、Query spend with MCP、Data/privacy/security | `/cost-intelligence/{overview,reduce-agent-spend,roll-out-cost-policies,mcp-server,data-privacy-security}` | `docs-v2/cost_intelligence/` 下同名 MDX | 普通单页；`docs.yml:1061-1069,1076-1078,1097-1099` |
| Savings strategies | `/cost-intelligence/savings/...` | `docs-v2/cost_intelligence/savings/` | 普通页组；`docs.yml:1070-1075` |
| Installation | `/cost-intelligence/install/...` | `docs-v2/cost_intelligence/install/` | 5 个普通页；`docs.yml:1079-1096` |

### 4.4 Self-hosting Opik Tab

Tab 定义：`docs.yml:85-88`；导航：`docs.yml:1100-1183`；[官网运行时导航](https://www.comet.com/docs/opik/_fern-files/_nav/f5aca9e3e14d9b82.json)；[分节索引](https://www.comet.com/docs/opik/self-host/llms.txt)。

| 顶层项 / 子分组 | 官网 URL 规则 | 本地源 | 类型与证据 |
|---|---|---|---|
| Overview、Changelog | `/self-host/{overview,changelog}` | `docs-v2/self-host/overview.mdx`、`docs-v2/self-host/changelog.mdx` | 两个普通单页；`docs.yml:1102-1104,1181-1183` |
| Deploy | `/self-host/{local_deployment,kubernetes,architecture}` | `docs-v2/self-host/` | `skip-slug` 普通页组；`docs.yml:1105-1116` |
| Configure | `/self-host/configure/...` | `docs-v2/self-host/configure/` | 普通页组；`docs.yml:1117-1140` |
| Operate | 主要为 `/self-host/...` | `docs-v2/self-host/`；Querying traces and spans 位于 `docs-v2/self-host/configure/querying-traces-and-spans.mdx` | `skip-slug` 普通页组；`docs.yml:1141-1158` |
| Upgrade and migrate | `/self-host/...` | `docs-v2/self-host/` | `skip-slug` 普通页组；`docs.yml:1159-1170` |
| Upgrade and migrate / Earlier migrations | `/self-host/{v1-to-v2-migration,dataset_versioning_migration}` | `docs-v2/self-host/v1_to_v2_migration.mdx`、`docs-v2/self-host/configure/dataset_versioning_migration.mdx` | 默认折叠且 `skip-slug`；`docs.yml:1171-1180` |

### 4.5 SDK & API reference Tab

Tab 定义：`docs.yml:93-96`；导航：`docs.yml:1184-1257`；[官网运行时导航](https://www.comet.com/docs/opik/_fern-files/_nav/e59c03f489077f08.json)；[分节索引](https://www.comet.com/docs/opik/reference/llms.txt)。

| 顶层项 / 子分组 | 官网 URL | 本地源 | 类型与证据 |
|---|---|---|---|
| Overview | `/reference/overview` | `docs-v2/reference/overview.mdx` | 普通单页；`docs.yml:1186-1188` |
| Python SDK / Reference | `/python-sdk-reference/index.html` | `apps/opik-documentation/python-sdk-docs/source/`；正文还来自 `sdks/python/src/opik/` 的 docstring | **独立 Sphinx 站点链接**，不是 Fern MDX；`docs.yml:1189-1193` |
| Python SDK / REST API Client、Troubleshooting | `/reference/python-sdk/...` | `docs-v2/reference/python-sdk/` 与 `docs-v2/reference/python-sdk/troubleshooting/` | 普通 Fern 页；`docs.yml:1194-1202` |
| Typescript SDK：直接页面 | `/reference/typescript-sdk/...` | `docs-v2/reference/typescript-sdk/`；Overview 复用 `docs-v2/integrations/typescript-sdk.mdx` | 普通 Fern 页；`docs.yml:1203-1217` |
| Typescript SDK / Evaluation | `/reference/typescript-sdk/evaluation/...` | `docs-v2/reference/typescript-sdk/evaluation/` | 普通 Fern 页；`docs.yml:1218-1248` |
| Rest API / Overview | `/reference/rest-api/overview` | `docs-v2/reference/rest-api/overview.mdx` | 普通 Fern 单页；`docs.yml:1249-1254` |
| Rest API / API Reference | `/reference/rest-api/<api-package>/<endpoint>` | `apps/opik-documentation/documentation/fern/openapi/opik.yaml` 和 `apps/opik-documentation/documentation/fern/openapi/overrides.yml` | **OpenAPI 自动生成**，没有逐个 endpoint 的 MDX；`docs.yml:1255-1257` |

## 5. 特殊、生成型与非一一对应项

### 5.1 主 Changelog：目录映射 + 自动路由

- 配置是 `changelog: ./docs-v2/changelog`，不是 `page`（`docs.yml:139-142`）。本地目录为 `apps/opik-documentation/documentation/fern/docs-v2/changelog/`。
- 每个 `YYYY-MM-DD.mdx` 对应官网 `/changelog/YYYY/M/D`；月、日不补零。例如 `2026-11-02.mdx` → [`/changelog/2026/11/2`](https://www.comet.com/docs/opik/changelog/2026/11/2)。
- Fern 自动生成 Changelog 首页及年/月/条目层级；本地没有与之对应的单个 `changelog.mdx`。
- [官网 Changelog 分节索引](https://www.comet.com/docs/opik/changelog/llms.txt)与本地均为 76 条，范围为 2024-09-30 至 2026-11-23，日期集合一致。
- `docs-v2/development/optimization-runs/changelog.mdx` 和 `docs-v2/self-host/changelog.mdx` 都是普通单页，不能套用这个目录规则。

### 5.2 REST API Reference：OpenAPI 生成内容

- `apps/opik-documentation/documentation/fern/generators.yml:1-5` 注册 `openapi/opik.yaml` 及 `openapi/overrides.yml`；`docs.yml:1255-1257` 把生成树挂到 Rest API 下。
- 当前规范有 354 个 operation；`overrides.yml:1-17` 用 `x-fern-ignore: true` 排除 6 个，剩余 **348** 个，与[官网 REST API 分节索引](https://www.comet.com/docs/opik/reference/rest-api/llms.txt)的 348 个 endpoint 链接一致。
- 官网的 [`openapi.json`](https://www.comet.com/docs/opik/openapi.json) 与 [`openapi.yaml`](https://www.comet.com/docs/opik/openapi.yaml) 也是规范输出，不是 `docs-v2/` 中的普通文档页。
- 修改 endpoint 文档应修改 OpenAPI 规范/覆盖配置，不应寻找 `/reference/rest-api/<package>/<endpoint>.mdx`。

### 5.3 Python SDK Reference：独立生成站点

- `docs.yml:1192-1193` 是显式 `link`，目标为 [Python SDK Reference](https://www.comet.com/docs/opik/python-sdk-reference/index.html)。它虽在同一域名下，但在 Fern 页面树之外。
- RST 导航/说明位于 `apps/opik-documentation/python-sdk-docs/source/`；`source/conf.py:17-28` 启用 Sphinx `autodoc`，例如 `source/Opik.rst:4` 使用 `autoclass`。
- 实际 API 文档还由 `sdks/python/src/opik/` 中的 Python docstring 生成。贡献指南明确说明 Sphinx 源位置及 SDK docstring 来源（`docs-v2/contributing/guides/documentation.mdx:62-82`）。
- 该站点未作为普通 Docs 页面纳入根 `llms.txt`，不能用 Fern 的 `.md` 或 MDX 规则处理。

### 5.4 Cookbook：旧 Notebook、新 MDX 与重定向并存

- 当前五个 Tab 中没有独立 Cookbook 顶级项。`/development/optimization-runs/cookbooks/...` 只是 Optimization runs 下的普通页面组；Evaluation / Tutorials 中两个名称带 Cookbook 的页面也只是普通 MDX。
- 旧 Notebook 位于 `apps/opik-documentation/documentation/docs/cookbook/`，当前有 32 个 `.ipynb`。它们**不是 `docs.yml` 普通页面的直接 `path`**。
- 贡献指南明确说明这些 Notebook 不会自动转换；修改 Notebook 时需要在同一 PR 手工同步对应的 `fern/docs-v2/**/*.mdx`（`docs-v2/contributing/guides/documentation.mdx:51-55`）。因此 Notebook 与 MDX 是相关但独立的源，不能保证内容始终同步。
- 旧 `/cookbook/...` 链接由 `docs.yml:1558-1651` 永久重定向到 Integrations、Evaluation、Tracing 或 Quickstart；旧 URL 不应再映射成当前左侧目录分组。

### 5.5 重复入口与容易混淆的“API Reference”

同一 MDX 可以拥有多个官网 URL：

- `docs-v2/prompt_engineering/` 的 5 个 MCP 页面同时出现在 Documentation 的 `/mcp-server/...` 和 Integrations 的 `/integrations/mcp-server/...`。
- `docs-v2/development/optimization-runs/quickstart_notebook.mdx` 同时对应 `/development/optimization-runs/quickstart_notebook` 与 `/development/optimization-runs/cookbooks/optimizer_introduction_cookbook`。
- `docs-v2/integrations/typescript-sdk.mdx` 同时对应 `/integrations/typescript-sdk` 与 `/reference/typescript-sdk/overview`。

另外，`/development/optimization-runs/advanced/api_reference` 的源是普通文件 `docs-v2/development/optimization-runs/advanced/api_reference.mdx`（`docs.yml:391-398`），与自动生成的 REST API Reference、独立 Sphinx Python Reference 均不同。

## 6. 官网与当前仓库的版本/呈现差异

### 6.1 本次快照未发现页面集合或生成条目数量漂移

- 根 [`llms.txt`](https://www.comet.com/docs/opik/llms.txt)有 294 个唯一普通 Docs URL；它们全部能由当前 `docs.yml` 的 294 个唯一普通页源文件解释，未发现官网独有的普通页 URL。
- 主 Changelog 的 76 个日期与本地 76 个文件完全一致。
- REST API 官网 348 个 endpoint 与本地 OpenAPI 排除覆盖项后的 348 个 operation 一致。

这些结论只覆盖**导航 URL、条目日期和数量**；本次没有逐页抓取并比较 294 篇正文，也没有官网部署 commit 信息，因此不能据此断言所有正文逐字一致。后续仓库提交或两套独立发布流程仍可能产生时间差。

### 6.2 根 `llms.txt` 少列 7 个入口是重复源去重，不应误判为版本落后

`docs.yml` 有 301 个普通页入口，而根 `llms.txt` 只列 294 个唯一普通页 URL。未在根索引重复列出的 7 个 URL 是：

- `/integrations/mcp-server` 及其 `use-cases`、`tools`、`advanced-setup`、`faq` 四个子页；
- `/development/optimization-runs/cookbooks/optimizer_introduction_cookbook`；
- `/reference/typescript-sdk/overview`。

它们对应的 MDX 已通过另一个 URL 出现在根索引中。运行时左侧导航仍包含这些入口；这属于索引压平/去重和呈现差异，而不是本地文件缺失。

### 6.3 其他边界

- 官网当前没有按 Opik 1.x/2.x 分开的文档版本树；`Upgrading to Opik 2.0`、Self-host 的迁移页只是当前文档中的普通内容。
- Python SDK Reference 与 Fern 主站是不同生成体系，发布节奏可以不同。
- Cookbook Notebook 与手写 MDX 需要人工同步，是仓库内部最明确的内容漂移风险点。

## 7. 主要来源

### 官网

- [根 llms.txt](https://www.comet.com/docs/opik/llms.txt)：普通 Docs、API Docs、OpenAPI 输出索引及 `.md` 规则。
- [Changelog llms.txt](https://www.comet.com/docs/opik/changelog/llms.txt)：76 个条目及日期 URL 规则。
- [REST API llms.txt](https://www.comet.com/docs/opik/reference/rest-api/llms.txt)：自动 endpoint 树对应的页面索引。
- [Python SDK Reference](https://www.comet.com/docs/opik/python-sdk-reference/index.html)：独立 Sphinx/Furo 风格站点。
- 运行时导航 JSON：[Documentation](https://www.comet.com/docs/opik/_fern-files/_nav/b7bd60b09c6dc1f5.json)、[Integrations](https://www.comet.com/docs/opik/_fern-files/_nav/52e68304008d6d2a.json)、[Cost Intelligence](https://www.comet.com/docs/opik/_fern-files/_nav/31b97f5305cee7c7.json)、[Self-host](https://www.comet.com/docs/opik/_fern-files/_nav/f5aca9e3e14d9b82.json)、[Reference](https://www.comet.com/docs/opik/_fern-files/_nav/e59c03f489077f08.json)。

### 当前仓库

- `apps/opik-documentation/documentation/fern/docs.yml:1-3,66-96,97-1257,1558-1651`：域名、Tab、导航、特殊节点与旧 Cookbook 重定向。
- `apps/opik-documentation/documentation/fern/generators.yml:1-5`：OpenAPI 输入与覆盖配置。
- `apps/opik-documentation/documentation/fern/openapi/opik.yaml`：REST API 规范，路径定义从第 134 行开始。
- `apps/opik-documentation/documentation/fern/openapi/overrides.yml:1-17`：6 个被排除的 operation。
- `apps/opik-documentation/documentation/fern/docs-v2/contributing/guides/documentation.mdx:26-82`：Fern、Notebook 和 Sphinx 的官方仓库内维护说明。
- `apps/opik-documentation/python-sdk-docs/source/conf.py:17-28` 与 `apps/opik-documentation/python-sdk-docs/source/Opik.rst:1-7`：Sphinx Autodoc 证据。
