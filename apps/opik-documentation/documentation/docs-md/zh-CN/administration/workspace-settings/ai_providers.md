> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# AI Providers

> 配置与大语言模型提供商的连接

AI Providers 让你连接 LLM，以便在 Playground 和 Online Evaluation 中使用。

## 使用 AI Providers

配置完成后，提供商会出现在两个位置：

1. **Playground** — 用不同模型交互式测试提示词。
2. **Online Evaluation** — 对你的 Trace 运行 LLM 作为评审的评分。

## 添加提供商

1. 点击右上角的 **Add configuration** 按钮

![新建 AI Provider 弹窗](../../../_assets/images/f2dd29a988e1-new_ai_provider.png)

2. 在出现的 Provider Configuration 对话框中：
   * 选择一个提供商
   * 输入该提供商的 API 密钥
   * 点击 **Save** 保存配置

### 支持的提供商

Opik 支持与多种 AI 提供商集成，包括：

* OpenAI
* Anthropic
* OpenRouter
* Gemini
* VertexAI
* Azure OpenAI
* Amazon Bedrock
* Ollama（本地或自托管，OpenAI 兼容）
* vLLM / 任何其他兼容 OpenAI API 的提供商

> **提示**
>
> 如果你希望我们支持更多 LLM 提供商，请在
> [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。

### 各提供商专属配置

以下是针对每个受支持提供商获取 API 密钥及其他所需信息的说明：

#### OpenAI

1. 创建或登录你的 [OpenAI 账户](https://platform.openai.com/)
2. 前往 [API keys 页面](https://platform.openai.com/api-keys)
3. 点击 "Create new secret key"
4. 复制你的 API 密钥（它只会显示一次）
5. 在 Opik 中选择 "OpenAI" 作为提供商并粘贴密钥
6. （可选）在 **Custom headers** 下，添加随每次请求发送给 OpenAI 的静态 HTTP 头（关于哪些头无法设置，参见 OpenRouter 下方的说明）

#### Anthropic

1. 注册或登录 [Anthropic 平台](https://console.anthropic.com/)
2. 前往 [API Keys 页面](https://console.anthropic.com/settings/keys)
3. 点击 "Create Key" 并选择合适的访问级别
4. 复制你的 API 密钥（它只会显示一次）
5. 在 Opik 中选择 "Anthropic" 作为提供商并粘贴密钥

#### OpenRouter

1. 创建或登录你的 [OpenRouter 账户](https://openrouter.ai/)
2. 前往 [API Keys 页面](https://openrouter.ai/settings/keys)
3. 创建一个新的 API 密钥
4. 复制你的 API 密钥
5. 在 Opik 中选择 "OpenRouter" 作为提供商并粘贴密钥
6. （可选）在 **Custom headers** 下，添加随每次请求发送的静态 HTTP 头。例如，OpenRouter 的应用归属头会让 Opik 的调用在 OpenRouter 活动视图中显示为你的应用名称：
   * `HTTP-Referer`：`https://your-app.example.com`
   * `X-OpenRouter-Title`：`Your App Name`

> **注意**
>
> 对于 OpenAI 和 OpenRouter，`Authorization` 与 `api-key` 头会被拒绝，因为它们会覆盖 API
> 密钥，并报错 "Use the API key field instead of this header"。请把密钥放在 API key 字段中。你不再
> 需要仅为了发送头而添加 Custom provider 条目（见下方 vLLM / Custom Provider），并且内置提供商
> 会保留 Opik 的成本追踪。

#### Gemini

1. 注册或登录 [Google AI Studio](https://aistudio.google.com/)
2. 前往 [API keys 页面](https://aistudio.google.com/apikey)\\
3. 为你已有的某个 Google Cloud 项目创建一个新的 API 密钥
4. 复制你的 API 密钥（它只会显示一次）
5. 在 Opik 中选择 "Gemini" 作为提供商并粘贴密钥

#### Azure OpenAI

Azure OpenAI 通过 Microsoft Azure 提供企业级的 OpenAI 模型访问。要在 Opik 中使用 Azure OpenAI：

1. 获取你的 Azure OpenAI 端点 URL

   * 前往 [portal.azure.com](https://portal.azure.com)
   * 导航到你的 Azure OpenAI 资源
   * 复制你的端点 URL（形如 `https://your-company.openai.azure.com`）

2. 构造完整的 API URL

   * 在端点 URL 末尾添加 `/openai/v1`
   * 你的完整 URL 应形如：`https://your-company.openai.azure.com/openai/v1`

3. 在 Opik 中配置
   * 在 Opik 中，前往 **Workspace Settings > AI Providers**
   * 点击 **"Add Configuration"**
   * 从下拉列表中选择 **"vLLM / Custom provider"**
   * 在 URL 字段中输入你的完整 URL：`https://your-company.openai.azure.com/openai/v1`
   * 在 API Key 字段中添加你的 Azure OpenAI API 密钥
   * 在 Models 部分列出你在 Azure 中部署的模型（例如 `gpt-4o`）
   * 点击 **Save** 保存配置

保存后，你就可以直接在 Online Scores 和 Playground 中使用 Azure OpenAI 模型。

#### Vertex AI

##### 选项 A：通过 `gcloud` CLI 设置

1. **创建自定义 IAM 角色**

```bash wordWrap
gcloud iam roles create opik \
  --project=<my-project> \
  --title="Opik" \
  --description="Custom IAM role for Opik" \
  --permissions=aiplatform.endpoints.predict,resourcemanager.projects.get \
  --stage=ALPHA
```

2. **创建服务账号**

```bash wordWrap
gcloud iam service-accounts create opik-sa \
  --description="Service account for Opik role" \
  --display-name="Opik Service Account"
```

3. **将角色分配给服务账号**

```bash wordWrap
gcloud projects add-iam-policy-binding <my-project> \
  --member="serviceAccount:opik-sa@<my-project>.iam.gserviceaccount.com" \
  --role="projects/<my-project>/roles/opik"
```

4. **生成服务账号密钥文件**

```bash wordWrap
gcloud iam service-accounts keys create opik-key.json \
  --iam-account=opik-sa@<my-project>.iam.gserviceaccount.com
```

> 文件 `opik-key.json` 包含你的凭据。**用文本编辑器打开它并复制全部内容。**

---

##### 选项 B：通过 Google Cloud Console（UI）设置

步骤 1：创建自定义角色

1. 前往 [IAM > Roles](https://console.cloud.google.com/iam-admin/roles)
2. 点击 **Create Role**
3. 填写表单：

* **Title**：`Opik`
* **ID**：`opik`
* **Description**：`Custom IAM role for Opik`
* **Stage**：`Alpha`

4. 点击 **Add Permissions**，然后搜索并添加：

* `aiplatform.endpoints.predict`
* `resourcemanager.projects.get`

5. 点击 **Create**

步骤 2：创建服务账号

1. 前往 [IAM > Service Accounts](https://console.cloud.google.com/iam-admin/serviceaccounts)
2. 点击 **Create Service Account**
3. 填写：

* **Service account name**：`Opik Service Account`
* **ID**：`opik-sa`
* **Description**：`Service account for Opik role`

4. 点击 **Done**

步骤 3：将角色分配给服务账号

1. 前往 [IAM](https://console.cloud.google.com/iam-admin/iam)
2. 找到服务账号 `opik-sa@<my-project>.iam.gserviceaccount.com`
3. 点击 **编辑图标**
4. 点击 **Add Another Role** > 选择你的自定义角色：**Opik**
5. 点击 **Save**

步骤 4：创建并下载密钥

1. 前往 [Service Accounts](https://console.cloud.google.com/iam-admin/serviceaccounts)
2. 点击 `opik-sa` 账号
3. 打开 **Keys** 标签页
4. 点击 **Add Key > Create new key**
5. 选择 **JSON**，点击 **Create**，并下载该文件

> **打开下载的 JSON 文件**，并**复制其全部内容**，用于下一步。

---

##### 最后一步：将 Opik 连接到 Vertex AI

1. 在 Opik 中，前往 **Workspace Settings > AI Providers**
2. 点击 **"Add Configuration"**
3. 设置：

* **Provider**：`Vertex AI`
* **Location**：你的模型区域（例如 `us-central1`）
* **Vertex AI API Key**：**在此粘贴 `opik-key.json` 文件的完整内容**

4. 点击 **Add configuration**

#### Amazon Bedrock

Amazon Bedrock 通过 AWS 提供对来自 AI21 Labs、Anthropic、Cohere、Meta、Mistral AI、Stability AI 和 Amazon 等领先 AI 公司的基础模型的访问。Opik 中每个 Bedrock 提供商都会通过三种 API 之一发送请求，由 **API** 字段选择：

* **Chat Completions（OpenAI 兼容）**：[OpenAI Chat Completions API](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-chat-completions.html)，适用于 gpt-oss、Mistral 和 Qwen 等模型。配置前请查看 [受支持模型文档](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-chat-completions.html#inference-chat-completions-supported-models)。
* **Anthropic Messages（Claude）**：[Anthropic Messages API](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-messages-api.html)，适用于 Claude 模型。Bedrock 不通过 Chat Completions 提供 Claude，因此 Claude 模型需要此选项。
* **Converse（Amazon Nova 及其他）**：[Converse API](https://docs.aws.amazon.com/bedrock/latest/userguide/conversation-inference.html)，Bedrock 自有的文本与对话模型 API。嵌入和图像生成模型不支持它；[Models at a glance](https://docs.aws.amazon.com/bedrock/latest/userguide/model-cards.html) 中每个模型的卡片会列出其支持的 API。Amazon Nova 模型需要此选项。

要使用多种模型，请为每种 API 各添加一个 Bedrock 提供商。

在 **API** 字段出现之前保存的提供商使用 Chat Completions。通过 REST API 创建提供商时，将 `configuration.bedrock_api` 设为 `chat_completions`、`anthropic_messages` 或 `converse`。缺失、空值或未知值都表示 Chat Completions。

##### 先决条件

在 Opik 中配置 Bedrock 之前，请确保你具备：

1. 一个具有 Bedrock 访问权限的有效 AWS 账户
2. 为你想要使用的模型启用了模型访问权限（参见 [AWS 文档](https://docs.aws.amazon.com/bedrock/latest/userguide/model-access-modify.html)）
3. 为 Bedrock 访问配置的 API 密钥或凭据

> **提示**
>
> 你可以在 [AWS Bedrock 控制台](https://us-east-1.console.aws.amazon.com/bedrock/home?region=us-east-1#/providers)申请模型访问权限。并非所有模型在所有区域都可用 —— 请查看[模型可用性文档](https://docs.aws.amazon.com/bedrock/latest/userguide/model-ids.html)以确认所选区域的可用性。

##### 在 Opik 中配置 Bedrock

1. 在 Opik 中，前往 **Workspace Settings > AI Providers**
2. 点击 **"Add Configuration"**
3. 从提供商下拉列表中选择 **"Bedrock"**
4. 填写配置：
   * **Provider name**：此提供商实例的唯一标识（例如 "Bedrock us-east-1"）
   * **API**：**Chat Completions**、**Anthropic Messages** 或 **Converse**（见上文）
   * **URL**：该 API 的 Bedrock 端点 URL（见下方格式）
   * **Authentication**：你的 AWS Bedrock API 密钥（设置说明见 [AWS 文档](https://docs.aws.amazon.com/bedrock/latest/userguide/getting-started-api-keys.html)），或如果你的网关签发短期令牌，则使用拉取的令牌（见下方 [拉取令牌认证](#拉取令牌认证)）
   * **Models list**：你想要使用的模型，以逗号分隔（例如 Chat Completions 用 `openai.gpt-oss-20b-1:0,qwen.qwen3-32b-v1:0`，Anthropic Messages 用 `eu.anthropic.claude-haiku-5-5,global.anthropic.claude-sonnet-5`，Converse 用 `eu.amazon.nova-pro-v1:0,eu.amazon.nova-2-lite-v1:0`）
   * **Custom headers**（可选）：添加你的配置所需的任何额外 HTTP 头
5. 点击 **Add configuration** 保存

##### 各区域的 Bedrock URL 格式

对于 **Chat Completions**，Bedrock 端点遵循此模式：`https://bedrock-runtime.<region>.amazonaws.com/openai/v1`

对于 **Anthropic Messages**，使用 `https://bedrock-runtime.<region>.amazonaws.com/anthropic`，或 bedrock-mantle 端点的 `https://bedrock-mantle.<region>.api.aws/anthropic`。Opik 也接受以 `/v1` 或 `/v1/messages` 结尾的 URL。

对于 **Converse**，使用不带路径的端点：`https://bedrock-runtime.<region>.amazonaws.com`。Opik 会自行追加 `/model/<model>/converse`。

模型 ID 可以带有跨区域推理配置前缀，例如 `eu.`、`us.` 或 `global.`。较旧的 Claude 模型保留其带日期的 ID，例如 `us.anthropic.claude-haiku-4-5-20251001-v1:0`。

**按区域列出的 Chat Completions 示例：**

* **US East 1**：`https://bedrock-runtime.us-east-1.amazonaws.com/openai/v1`
* **US West 2**：`https://bedrock-runtime.us-west-2.amazonaws.com/openai/v1`
* **Europe West 1（爱尔兰）**：`https://bedrock-runtime.eu-west-1.amazonaws.com/openai/v1`
* **Europe Central 1（法兰克福）**：`https://bedrock-runtime.eu-central-1.amazonaws.com/openai/v1`
* **Asia Pacific（东京）**：`https://bedrock-runtime.ap-northeast-1.amazonaws.com/openai/v1`
* **Asia Pacific（新加坡）**：`https://bedrock-runtime.ap-southeast-1.amazonaws.com/openai/v1`

##### 多个 Bedrock 实例

你可以为不同的 AWS 区域或账户配置多个 Bedrock 提供商。每个实例都会在提供商下拉列表中单独出现，便于在 Playground 和 Online Evaluation 中切换配置。

#### Ollama

Opik 使用 OpenAI 兼容 API 连接 [Ollama](https://ollama.com/)，因此你可以将 Ollama 模型用于所有 LLM 操作。

> **注意**
>
> **URL 必须以 `/v1` 结尾。** 你在 Opik 中输入的基准 URL 必须以 `/v1` 结尾（例如 `http://localhost:11434/v1`）。Opik 用它来调用 Ollama 实例上的 OpenAI 兼容 chat completions 端点。

> **提示**
>
> **自托管部署：** Ollama 提供商默认启用。要禁用，请在 Opik 后端服务上设置环境变量 `TOGGLE_OLLAMA_PROVIDER_ENABLED=false`。

##### 在 Opik 中配置 Ollama

1. 在 Opik 中，前往 **Workspace Settings > AI Providers**
2. 点击 **"Add configuration"**
3. 从提供商下拉列表中选择 **"Ollama"**
4. 填写：
   * **Provider name**：此实例的名称（例如 "Ollama local"）
   * **URL**：你的 Ollama 实例的基准 URL，以 `/v1` 结尾（例如 `http://localhost:11434/v1`）
   * **API Key**（可选）：除非你的 Ollama 实例需要认证，否则留空
   * 点击 **Connect**：Opik 会检查能否访问该实例并加载其模型列表
5. 点击 **Save** 保存配置

你可以使用不同的提供商名称和 URL 配置多个 Ollama 实例。

#### vLLM / 自定义提供商

使用此选项可添加任何其他兼容 OpenAI API 的提供商，例如 vLLM 等。**你可以配置多个自定义提供商**，每个都有自己的唯一名称、URL 和模型。

![新建自定义 AI Provider 弹窗](../../../_assets/images/0ad2620a0bfb-vllm_configuration.png)

##### 配置步骤

1. **Provider Name**：输入用于标识此自定义提供商的唯一名称（例如 "vLLM Production"、"Ollama Local"、"Azure OpenAI Dev"）
2. **URL**：输入你的服务器 URL，例如：`http://host.docker.internal:8000/v1`
3. **Authentication**（可选）：如果你的模型访问需要认证，可以输入静态 API 密钥或使用拉取的令牌（见下方 [拉取令牌认证](#拉取令牌认证)）。否则留空。
4. **Models**：列出服务器上所有可用的模型。稍后你可以从中选择一个使用。
5. **Custom Headers**（可选）：以键值对形式添加你的自定义端点所需的任何额外 HTTP 头。

> **提示**
>
> 如果你在本地运行 Opik，在 Mac 和 Windows 上需要使用 `http://host.docker.internal:<PORT>/v1`，在 Linux 上使用 `http://172.17.0.1:<PORT>/v1`，而不是 `http://localhost`。这些是私有地址，因此还需以 `LLM_PROVIDER_DESTINATION_GUARD=relaxed ./opik.sh` 启动 Opik（见下文）。

> **提示**
>
> **自托管部署：** 每种启动方式都默认为 `strict`，只允许公共 `http`/`https` 提供商 URL。如果你的提供商运行在私有网络上，例如本地 Ollama 或 vLLM 服务器，请设置 `LLM_PROVIDER_DESTINATION_GUARD=relaxed`。注意 `relaxed` 会禁用对提供商 URL 的 SSRF 防护，因此仅在提供商配置限于可信管理员时使用。在 Opik Cloud 上，提供商 URL 必须可公开访问。

| 启动方式                                      | 默认值  | 如何更改                                                                               |
| ------------------------------------------------ | -------- | ---------------------------------------------------------------------------------------------- |
| Docker Compose（`./opik.sh` 或 `docker compose`） | `strict` | 启动前导出它，例如 `LLM_PROVIDER_DESTINATION_GUARD=relaxed ./opik.sh`             |
| Helm chart                                       | `strict` | 在 values 文件中设置 `component.backend.env.LLM_PROVIDER_DESTINATION_GUARD`（见下方示例） |
| 以任何其他方式启动的后端                    | `strict` | 在后端上设置 `LLM_PROVIDER_DESTINATION_GUARD` 环境变量                   |

```yaml
# Helm values: allow a provider on a private network, e.g. an internal vLLM server
component:
  backend:
    env:
      LLM_PROVIDER_DESTINATION_GUARD: "relaxed"
```

接受的值为 `strict` 和 `relaxed`（不区分大小写）。变量未设置时，应用你所使用启动方式的默认值。任何其他值（包括空值）都会让后端在启动时因配置错误而停止，因此拼写错误绝不会静默关闭检查。Docker Compose 是空值的唯一例外：它将其视为未设置并使用其 `strict` 默认值。

该检查适用于除 Vertex AI 之外的每次 LLM 提供商调用，包括内置提供商的默认端点和免费模型。Vertex AI 调用通过 Google 客户端库发往 Google 为所配置区域提供的端点，该检查不覆盖这些调用。在 `strict` 下，如果提供商主机被你的 DNS 解析为私有地址（例如通过私有端点或出站代理），则会被拒绝；此类网络请使用 `relaxed`。

`LLM_PROVIDER_DESTINATION_SCHEME` 设置 `strict` 模式接受哪些 scheme：`plaintext_or_tls`（每种启动方式上的默认值）允许 `http` 和 `https`，因为自托管模型服务器通常不启用 TLS；`https_only` 仅允许 `https`。值不区分大小写，任何其他值都会让后端在启动时停止。`relaxed` 模式不检查 scheme。

没有文件扩展名的视频 URL 会收到一个 `HEAD` 请求以探测其类型。`LLM_PROVIDER_VIDEO_URL_DESTINATION_GUARD` 对该请求应用相同的目标地址检查（每种启动方式上默认为 `strict`）；被拒绝的 URL 仍会发送给模型，只是不带探测到的类型。将其设为 `relaxed` 可探测来自私有网络的视频类型。

Gemini 和 Vertex AI 以内联数据形式接收媒体，因此 Opik 会自行下载消息中的图像、音频、视频和 PDF URL；只有 `gs://` 和 `data:` URL 会按原样传递。同一个变量会对每次下载应用目标地址检查。scheme 为其他的媒体 URL，或被拒绝、发生重定向、超过 `LLM_PROVIDER_MEDIA_DOWNLOAD_TIMEOUT`（默认 `30s`，最多 `2m`）的媒体 URL，会以 `400` 使请求失败；下载总量超过 `LLM_PROVIDER_MEDIA_DOWNLOAD_MAX_SIZE`（默认 `20MB`，最多 `100MB`，即单个请求中所有媒体的上限）同样如此。使用 `relaxed` 时，这些下载可以访问后端能访问的任何地址，包括你的内部网络，因此只有在所有能发送消息或记录 Trace 的人都可信时才能使用。

`LLM_PROVIDER_MEDIA_URL_DESTINATION_SCHEME` 设置 `strict` 模式对这些下载接受哪些 scheme：`plaintext_or_tls`（每种启动方式上的默认值）允许 `http` 和 `https`，`https_only` 仅允许 `https`。值不区分大小写，任何其他值都会让后端在启动时停止。`relaxed` 模式不检查它，但只有 `http` 和 `https` 媒体 URL 会被下载。

Opik 最多读取自定义提供商错误响应中的 `LLM_PROVIDER_ERROR_BODY_MAX_SIZE`（默认 `64KB`，最多 `1MiB`），其余部分丢弃；仅返回从中解析出的简短消息。

提供商调用在后端受以下设置约束。流读取超时适用于除 Vertex AI 之外的每个提供商。线程和请求限制适用于共享 HTTP 客户端的流式调用，除 Vertex AI 和 OpenAI Responses API 外，每个提供商都使用该客户端；非流式调用在发起它的线程上运行，不受这些限制约束。

| 变量                                    | 默认值 | 范围                                                      | 它约束什么                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| ------------------------------------------- | ------- | ---------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `LLM_PROVIDER_STREAM_READ_TIMEOUT`          | `120s`  | `1s` 至 `10m`                                              | 提供商的流在响应头之前或读取响应体之间可以静默多久：流等待响应头的时间最长为此值与 `LLM_PROVIDER_CLIENT_READ_TIMEOUT` 中较长者，因为提供商可能在模型推理期间持有响应头。非流式调用等待响应头的时间仅受 `LLM_PROVIDER_CLIENT_READ_TIMEOUT` 限制。后端之前的代理会在自身的空闲超时处终止静默的流，因此流实际可静默的时间取两者中较小值：前端 nginx 的 `proxy_read_timeout` 在 Docker Compose 上为 `90s`，在 Helm 上为 nginx 默认的 `60s`，通过 `component.frontend.upstreamConfig` 设置。若要允许更长的静默时间（在回答前进行推理的模型可能需要），也要相应提高该超时以及任何 ingress 或负载均衡器的空闲超时。 |
| `LLM_PROVIDER_CLIENT_MAX_THREADS`           | `1024`  | `1` 至 `2048`，至少 `LLM_PROVIDER_CLIENT_MAX_REQUESTS` | 运行共享客户端流式调用的线程数。一次流式调用从开始到结束占用一个线程。                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| `LLM_PROVIDER_CLIENT_THREAD_KEEP_ALIVE`     | `60s`   | `1s` 至 `5m`                                               | 空闲线程的存活时间，以便在突发流量后线程池收缩回原大小。                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `LLM_PROVIDER_CLIENT_MAX_REQUESTS`          | `1024`  | `1` 至 `2048`                                              | 同时运行的流式调用数；更多调用会按顺序等待，其超时在开始运行时才计时。                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| `LLM_PROVIDER_CLIENT_MAX_REQUESTS_PER_HOST` | `1024`  | `1` 至 `2048`，至多 `LLM_PROVIDER_CLIENT_MAX_REQUESTS`  | 同时发往单个主机（例如某个提供商的 API）的流式调用数。                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |

超出范围的值，或相互矛盾的限制，都会让后端在启动时因配置错误而停止。

更改提供商的 **URL** 需要重新输入其 API 密钥（或令牌凭据），因为存储的密钥只会发送到保存它们时指定的端点。

##### 自定义头

某些自定义提供商可能需要除 API 密钥之外的额外 HTTP 头，用于认证或路由。你可以通过 "Custom headers" 部分配置这些头：

* 点击 **"+ Add header"** 添加新头
* 输入头名称（例如 `X-Custom-Auth`、`X-Request-ID`）
* 输入头值
* 按需添加多个头
* 使用垃圾桶图标删除头

每个头都需要名称，名称比较时忽略大小写，因此两个头不能仅大小写不同（`X-Team` 与 `x-team`）；保存此类头会以 `400` 失败。

**自定义头的常见用例：**

* **自定义认证**：你的基础设施所需的额外认证令牌或头
* **请求路由**：用于将请求路由到特定模型版本或部署的头
* **元数据追踪**：用于追踪或日志记录的自定义头
* **企业功能**：企业代理配置所需的头

> **注意**
>
> 每次请求你的自定义提供商端点时都会发送自定义头。请确保头值安全，且不会暴露在日志或错误消息中。

##### 管理多个自定义提供商

配置多个自定义提供商后，你可以：

* 在配置对话框的提供商下拉列表中选择任意自定义提供商进行**编辑**
* **删除**不再需要的自定义提供商
* 在 Playground 和 Automation Rules 中**在**不同自定义提供商之间**切换**

每个自定义提供商都会在提供商下拉列表中作为单独选项出现，便于使用多个自托管或自定义 LLM 部署。

### 拉取令牌认证

某些 LLM 网关要求使用来自认证服务的短期令牌，而不是静态 API 密钥。对于此类设置，自定义提供商（以及 Bedrock）可以使用 **Fetched token** 认证模式。

配置后，Opik 会从你的认证服务请求令牌，将其作为 `Bearer` 令牌附加到每次模型调用，并在过期前自动缓存和刷新。如果提供商因令牌无效或过期而拒绝（例如在吊销之后），Opik 会拉取新令牌并重试调用。

![使用 OAuth2 Client Credentials 类型的自定义提供商拉取令牌配置](../../../_assets/images/7a376078a911-custom_provider_oauth2.png)

要配置它，请在提供商配置对话框中将 **Authentication** 模式从 **Static API key** 切换为 **Fetched token**，然后选择与你的认证服务匹配的 **Type**：

| 类型                          | 适用于你的认证服务              | 发送                                                                                                               |
| ----------------------------- | ------------------------------------------ | ------------------------------------------------------------------------------------------------------------------- |
| **OAuth2 client credentials** | 是 OAuth2 授权服务器          | 以 HTTP Basic 发送 `client_id`/`client_secret`，外加 `grant_type=client_credentials` 及任何额外字段作为表单体 |
| **Service account**           | 为用户名和密码签发令牌 | 以 HTTP Basic 发送用户名和密码，无请求体                                                               |
| **Custom**                    | 需要任何其他请求形态              | 任意字段，可作表单体、JSON 体，或 HTTP Basic 加表单体                                             |

无论哪种类型，保存前都可点击 **Test connection** 验证设置：Opik 会在后端执行令牌拉取并报告令牌有效期。

#### OAuth2 Client Credentials 认证

1. 选择 **OAuth2 client credentials** 类型
2. 填写：
   * **Token URL**：你的授权服务器的令牌端点（例如 `https://auth.example.com/oauth/token`）
   * **Credentials**：在预填行中输入 `client_id` 和 `client_secret`。如果你的认证服务需要更多行，可继续添加（例如 `scope`、`audience`）。对话框会自动添加 `grant_type=client_credentials`，因此你无需添加（REST API 调用者必须自行包含）。
3. 点击 **Test connection**，然后 **Save**

Opik 使用[客户端凭据授权](https://datatracker.ietf.org/doc/html/rfc6749#section-4.4)，并从标准的 `access_token` 和 `expires_in` 响应字段读取令牌及其有效期。

#### Service Account 认证

企业 AI 网关通常向专用服务账号签发令牌：你将账号的用户名和密码发送到令牌端点，它返回一个在固定期限内有效的令牌（通常是 JWT）。

![使用 Service Account 类型的自定义提供商拉取令牌配置](../../../_assets/images/0fc2c784882b-custom_provider_service_account.png)

1. 选择 **Service account** 类型
2. 填写 **Token URL**、**Username** 和 **Password**
3. 在 **Advanced** 下检查 **Fallback lifetime**。它默认为 86400 秒（24 小时），当响应未声明有效期时 Opik 会使用该值。请将其设为你的认证服务的令牌有效期，或更短。
4. 点击 **Test connection**，然后 **Save**

认证服务可以返回 JSON（Opik 默认读取 `access_token` 字段；参见 [令牌响应选项](#令牌响应选项)），也可以将裸令牌作为整个响应体返回。

> **提示**
>
> 如果你的网关有多个环境（例如开发、测试和生产），每个环境有自己的令牌端点和服务账号，请为每个环境各添加一个提供商。

#### 自定义令牌请求

**Custom** 类型暴露完整的令牌请求：通过 **Send as** 选择凭据的发送方式（表单体、JSON 体，或 Basic 认证加表单体），并添加你的认证服务所需的任何字段。在 Basic 认证模式下，`client_id` 和 `client_secret`（或 `username` 和 `password`）放在 HTTP Basic 头中，其他所有字段放在表单体中。

通过 [REST API](https://www.comet.com/docs/opik/reference/rest-api/llm-provider-key/store-llm-provider-api-key) 配置的提供商，若其请求形态既不符合 OAuth2 也不符合 service account 类型，在对话框中会以 **Custom** 打开。

#### 令牌响应选项

所有类型共用的 **Advanced** 部分控制 Opik 如何读取认证服务的响应：

* **Token field in reply**：JSON 响应中令牌所在位置（默认 `access_token`）。嵌套字段使用点路径，例如 `result.jwt`。若响应本身即为裸令牌（纯文本或 JSON 字符串），则直接使用。
* **Lifetime field in reply**：JSON 响应中令牌有效期（秒）所在位置（默认 `expires_in`）
* **Fallback lifetime**：当响应未声明有效期（包括裸令牌响应）时 Opik 假定的有效期秒数。响应中声明的有效期始终优先。

Opik 在令牌剩余寿命为 25% 时刷新令牌。

> **注意**
>
> 锁定的凭据值在静态存储时加密，且为只写：保存后，无论在 UI 还是通过 API 都只能替换，不能读回。服务账号的密码始终锁定。在 OAuth2 和 Custom 类型中，使用每行的锁按钮控制哪些值按此方式处理；对话框会自动锁定名称类似密钥的值（`client_secret`，以及任何包含 "secret"、"password" 或 "token" 的键）。通过 REST API 时，显式设置凭据的 `secret` 标志。以锁定方式保存的值无法解锁，只能替换。在不更改锁定值的情况下重新保存配置会保留已存储的密钥。
>
> 工作区成员可以在 Playground 和在线评估规则中使用提供商，而无需看到其密钥值。

提供商要么使用静态 API 密钥，要么使用拉取的令牌，绝不同时使用两者。保存拉取令牌配置会清除任何已存储的静态密钥，切回静态密钥会清除已存储的令牌配置。更改 **Token URL** 需要重新输入凭据，因为存储的密钥只会发送到保存它们时指定的端点。

> **提示**
>
> **自托管部署：** 每种启动方式都默认为 `strict`，只允许公共 `https` 令牌 URL。如果你需要私有或纯 `http` 令牌 URL，请设置 `LLM_PROVIDER_TOKEN_AUTH_DESTINATION_GUARD=relaxed`（在 Helm chart 中位于 `component.backend.env` 下，或在 Docker Compose 中于 `./opik.sh` 前导出）。注意 `relaxed` 会禁用对令牌 URL 的 SSRF 防护，因此仅在提供商配置限于可信管理员时使用。在 Opik Cloud 上，令牌 URL 必须可公开访问。

同一令牌配置也可以通过 [REST API](https://www.comet.com/docs/opik/reference/rest-api/llm-provider-key/store-llm-provider-api-key) 的 `auth_config` 字段管理。

## 凭据安全

所有提供商凭据在静态存储时都会加密，无论是静态 API 密钥还是令牌凭据。静态 API 密钥保存后以掩码形式显示，锁定的令牌凭据值为只写。

## 故障排查

* **认证错误**：确保你的 API 密钥有效且未过期
* **访问被拒绝**：检查你的 API 密钥是否具备你所尝试使用的模型所需的权限
* **速率限制**：调整请求频率或联系提供商提高限制
* **令牌拉取失败**：使用提供商对话框中的 **Test connection**；错误消息会包含认证服务器的响应
* **缺少令牌有效期**：当令牌响应未声明有效期（默认为 `expires_in`）时，在 **Advanced** 下设置 **Fallback lifetime**（REST API 中为 `fallback_ttl_seconds`）
* **非 JSON 令牌响应**：纯文本响应仅当它就是裸令牌本身时才被接受；其他情况（例如 HTML 登录页）通常意味着 **Token URL** 有误