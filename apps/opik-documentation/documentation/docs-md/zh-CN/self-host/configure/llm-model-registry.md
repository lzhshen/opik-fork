> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# LLM 模型注册表配置

Opik 下拉菜单中显示的 LLM 模型列表（Playground、LLM-as-Judge、自动化规则、Optimization Studio）由后端从 YAML 注册表提供。该注册表最多由三个来源组成，按以下顺序合并：

1. **Classpath 默认值** — 随后端 JAR 一起提供的 `llm-models-default.yaml`。始终加载。这是每个部署开箱即见的来源。
2. **远程 CDN YAML** — **需显式启用**。启用后，后端会从你配置的 URL 获取 YAML 并按计划刷新。自托管部署不强制使用；它主要面向希望在 Opik 版本发布之间无需重新部署就能获取新模型的运维人员。
3. **本地覆盖 YAML** — 可选。挂载到后端容器中的 YAML 文件；其条目会覆盖或扩展默认值及远程内容。

本页介绍如何为自托管部署配置这些来源。

## 环境变量

所有配置均通过 opik-backend 容器上的环境变量完成。

| 变量                                          | 默认值                    | 用途                                                                      |
| --------------------------------------------- | ------------------------- | ------------------------------------------------------------------------- |
| `LLM_MODEL_REGISTRY_DEFAULT_RESOURCE`         | `llm-models-default.yaml` | Classpath 资源名称。很少更改。                                            |
| `LLM_MODEL_REGISTRY_REMOTE_ENABLED`           | `false`                   | 设为 `true` 以启用可选的远程 CDN 获取。                                   |
| `LLM_MODEL_REGISTRY_REMOTE_URL`               | 空                        | 远程 YAML 的 URL（http/https）。当 `REMOTE_ENABLED=true` 时必填。          |
| `LLM_MODEL_REGISTRY_REFRESH_INTERVAL_SECONDS` | `300`                     | 重新获取远程 YAML 的频率。                                                |
| `LLM_MODEL_REGISTRY_LOCAL_OVERRIDE_PATH`      | 空                        | 容器内本地覆盖 YAML 的绝对路径。                                          |

## YAML 结构

```yaml wordWrap
openai:
  - id: "gpt-4o"
    label: "GPT 4o"
    structuredOutput: true
    reasoning: false
anthropic:
  - id: "claude-opus-4-7"
    label: "Claude Opus 4.7"
    reasoning: false
vertex-ai:
  - id: "gemini-2.5-pro"
    qualifiedName: "vertex_ai/gemini-2.5-pro"
    label: "Gemini 2.5 Pro"
    structuredOutput: true
```

字段：

* `id`（必填）— 推理时使用的模型标识符。
* `qualifiedName`（可选）— 用于区分在多个提供商下同名的模型（例如通过 Vertex AI 与直接通过 Gemini API 访问的 Gemini）。设置后用作路由键。Vertex AI 条目需要该字段，格式为 `vertex_ai/<id>`。
* `label`（可选）— 下拉菜单中显示的可读名称。省略时回退到 `id`。
* `structuredOutput`（可选，默认 `false`）— 模型是否支持 JSON schema / 工具调用结构化输出模式。
* `reasoning`（可选，默认 `false`）— 模型是否为推理模型（强制 temperature = 1.0，并在 UI 中解锁推理强度参数）。

覆盖层省略的可选字段会保留较低层的值（见下文）。只有当没有任何层设置该字段时才使用默认值。

## 合并行为

模型在所有提供商之间以 `id` 为键。`qualifiedName` 用于路由查找（以区分 Gemini 直接 API 与 Vertex AI 下的 `gemini-2.5-pro`），但覆盖去重始终使用 `id`。合并时：

* **新增**：较低层中不存在的 `id` 会被追加到该提供商的列表中。
* **覆盖**：与较低层匹配的 `id` 会更新该模型。覆盖条目设置的字段会替换较低层的值。它省略的字段（`qualifiedName`、`label`、`structuredOutput`、`reasoning`）则保留原值。因此覆盖可以只更改单个字段，较早的远程副本也无法关掉你版本中设置的标志。要关闭某个标志，请显式设置为 `false`。
* **移除**：目前不支持。如果你需要完全隐藏某个默认模型，请联系支持团队。
* **顺序**：提供商保持 classpath 文件中的顺序。仅由较高层添加的提供商排在最后。

## 配置场景

### 默认行为

保持默认配置不变。后端提供随你的 Opik 版本一起发布的 classpath 中的 `llm-models-default.yaml` — 无出站流量，无需额外配置。升级 Opik 即可获取新模型。

### 启用远程 CDN 获取（可选）

如果你希望新模型在 Opik 版本发布之间就能到达运行中的部署 — 例如你运行的是长期存活的栈且升级节奏拉长，希望提供商侧的新增能自动落地 — 请将后端指向远程 YAML：

```
LLM_MODEL_REGISTRY_REMOTE_ENABLED=true
LLM_MODEL_REGISTRY_REMOTE_URL=https://your-cdn.example.com/opik/llm-models-default.yaml
LLM_MODEL_REGISTRY_REFRESH_INTERVAL_SECONDS=3600
```

Comet SaaS 使用 `https://cdn.comet.ml/opik/llm-models-default.yaml` — 你可以在自己的 CDN 上镜像该内容，或在策略允许的情况下直接指向它。每日任务会检查提供商的新模型，并在 Opik 仓库中提交 pull request。CDN 副本仅在该经过审核的更新合并后才会变化。

远程获取失败会被记录但不会致命：后端会继续使用最近一次成功获取的远程副本（如果自启动以来从未成功获取，则使用 classpath 默认值），因此启用远程层绝不会导致模型路由丢失。你的本地覆盖仍会叠加应用。

### 添加私有微调模型（Docker Compose）

在主机上创建 `/etc/opik/my-models-override.yaml`：

```yaml wordWrap
openai:
  - id: "ft:gpt-4o-2024-08-06:my-org::abc123"
    label: "Our Fine-Tuned GPT-4o"
    structuredOutput: true
```

将其挂载到后端容器中并设置路径：

```yaml wordWrap
# docker-compose.override.yaml
services:
  backend:
    volumes:
      - /etc/opik/my-models-override.yaml:/opt/opik/models-override.yaml:ro
    environment:
      LLM_MODEL_REGISTRY_LOCAL_OVERRIDE_PATH: /opt/opik/models-override.yaml
```

### 添加私有微调模型（Kubernetes / Helm）

使用你的覆盖 YAML 创建 ConfigMap：

```bash wordWrap
kubectl create configmap opik-llm-models-override \
  --from-file=models-override.yaml=/path/to/models-override.yaml
```

通过扩展 Helm values 将其挂载到后端 Deployment：

```yaml wordWrap
# values.yaml overrides
component:
  backend:
    env:
      LLM_MODEL_REGISTRY_LOCAL_OVERRIDE_PATH: "/etc/opik/models-override.yaml"
    volumes:
      - name: llm-models-override
        configMap:
          name: opik-llm-models-override
    volumeMounts:
      - name: llm-models-override
        mountPath: /etc/opik/models-override.yaml
        subPath: models-override.yaml
        readOnly: true
```

## 验证

重启后，检查你的模型是否出现：

```bash wordWrap
curl -s https://your-opik/api/v1/private/llm/models | jq '.openai[] | select(.id | contains("ft:"))'
```

浏览器刷新后几秒内，UI 下拉菜单中会出现相同的列表。

## 失败模式

| 失败项                                  | 结果                                                 |
| --------------------------------------- | ---------------------------------------------------- |
| 启动时的远程 CDN 获取                   | 记录日志；注册表使用 classpath 默认值 + 覆盖。        |
| 计划刷新时的远程 CDN 获取               | 记录日志；继续使用最近一次成功的远程副本。            |
| 覆盖 YAML 格式错误                      | 记录日志；注册表仅使用 classpath + 远程。             |
| 设置了覆盖 YAML 路径但文件缺失          | 静默忽略（使用默认值 + 远程）。                       |