> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 护栏服务器

> **提示**
>
> 护栏是企业版功能。请联系 Opik 团队
> [sales@comet.com](mailto:sales@comet.com) 为你的账户启用。

护栏服务器是一个独立的后端，运行 Opik 内置护栏背后的机器学习模型。[Python SDK](guardrails.md) 通过 HTTP 将文本发送到该服务，服务返回每项检查是否通过以及详细分数。

它支撑以下校验类型：

* **Topic** —— 一个零样本分类器（`facebook/bart-large-mnli`），检查文本是否切题。
* **PII** —— 命名实体识别（Microsoft Presidio 搭配 spaCy 的 `en_core_web_lg` 模型），检测姓名、邮箱、信用卡号等敏感信息。
* **Prompt injection** —— 一个微调过的分类器（Qwen LoRA 适配器），检测 prompt injection 与越狱尝试。其模型存放在私有的 Hugging Face 仓库中，因此服务器需要 Hugging Face token（见[配置](#配置)）。
* **Custom models** —— [在你自己的标注样本上微调](custom-guardrails.md)的模型。训练在该服务器上运行，并按名称从其适配器目录加载结果。

服务器是可选的，默认禁用。Python SDK 使用它来运行自定义模型。SDK 的 PII、Topic 和 Prompt injection [规则](guardrails.md)由 Opik 自身检查，而不是由该服务器检查；[LLM judge 规则](guardrails.md#llm-作为评审)则调用你工作区中配置的 LLM 提供方。

## 安装与启动

### 与 Opik 一起运行（推荐）

如果你用 Docker Compose 自托管 Opik，传入 `--guardrails` 标志即可启动护栏后端：

```bash wordWrap
./opik.sh --guardrails
```

这会启用 `guardrails` profile，启动 `guardrails-backend` 容器，并配置 Opik 前端将请求代理到它。以这种方式启动 Opik 时，Python SDK 会自动连上该服务器，无需额外配置。

### 作为独立容器运行

你也可以单独运行护栏后端，当你想在专用 GPU 节点上运行时这很有用。

镜像未发布到任何仓库，因此需从 `apps/opik-guardrails-backend` 本地构建（只需一次）：

```bash wordWrap
cd apps/opik-guardrails-backend
docker build -t opik-guardrails-backend:latest .
```

使用 GPU 加速运行：

```bash wordWrap
docker run -p 5000:5000 --gpus all opik-guardrails-backend:latest
```

或仅用 CPU 运行：

```bash wordWrap
docker run -p 5000:5000 opik-guardrails-backend:latest
```

服务器监听端口 `5000`。用健康检查确认它已启动：

```bash wordWrap
curl http://localhost:5000/healthcheck
# OK
```

> **注意**
>
> 使用 GPU 加速需要在宿主机上安装
> [NVIDIA Container Toolkit](https://docs.nvidia.com/datacenter/cloud-native/container-toolkit/latest/install-guide.html)。
> 模型在构建时即被烘焙进镜像，因此启动时不会下载模型。

## 配置

服务器读取以下环境变量：

| Variable                                      | Default     | Description                                                                                                                                           |
| --------------------------------------------- | ----------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- |
| `OPIK_GUARDRAILS_DEVICE`                      | `cuda:0`    | 模型推理使用的设备。无 GPU 可用时回退到 `cpu`。                                                                        |
| `CUDA_VISIBLE_DEVICES`                        | all         | 控制容器可见的 GPU。                                                                                                     |
| `HF_TOKEN`                                    | —           | 用于下载私有 prompt injection 模型的 Hugging Face token。prompt injection 护栏所需；其他护栏不需要。 |
| `OPIK_GUARDRAILS_PROMPT_INJECTION_MODEL`      | —           | prompt injection LoRA 适配器的 Hugging Face 仓库。prompt injection 护栏所需。                                            |
| `OPIK_GUARDRAILS_PROMPT_INJECTION_BASE_MODEL` | —           | 适配器所应用的基座模型。prompt injection 护栏所需。                                                                    |
| `OPIK_GUARDRAILS_ADAPTERS_DIR`                | `/adapters` | 服务器加载[自定义模型](custom-guardrails.md)的目录。必须与训练写入的目录相同。                        |

> **注意**
>
> prompt injection 模型由 Comet 私下分发。要使用 prompt injection 护栏，请联系
> Comet 获取访问权限：他们会提供模型仓库、其基座模型，以及一个用于设置 `HF_TOKEN` 的 Hugging Face token。

模型会在首次使用 prompt injection 护栏时按需下载，因此不设置这些变量时服务器仍可启动；只是 prompt injection 护栏会失败（closed），直到提供它们为止。通过 `-e HF_TOKEN=<token> -e OPIK_GUARDRAILS_PROMPT_INJECTION_MODEL=<repo> -e OPIK_GUARDRAILS_PROMPT_INJECTION_BASE_MODEL=<base-model>` 将它们传给容器。

例如，将推理固定到第二块 GPU：

```bash wordWrap
docker run -p 5000:5000 --gpus all -e OPIK_GUARDRAILS_DEVICE=cuda:1 opik-guardrails-backend:latest
```

服务会在启动时检测 CUDA 是否可用。如果没有 GPU，或未配置 NVIDIA Container Toolkit，它会自动回退到 CPU 模式，无需任何配置改动。

如果你在自定义地址上运行服务器（例如在独立节点上），可通过 `OPIK_GUARDRAILS_URL_OVERRIDE` 环境变量让 Python SDK 指向它：

```bash wordWrap
export OPIK_GUARDRAILS_URL_OVERRIDE=http://my-guardrails-host:5000
```

> **警告**
>
> Topic 护栏最多接受 1024 个 token 的输入，且 Topic 与 PII 护栏仅支持英文。
> 在 CPU 上运行可行但明显更慢；生产环境强烈建议使用 GPU 节点。

## 调用服务器

大多数用户从不直接调用服务器 —— [Python SDK](guardrails.md) 会替你处理请求、响应解析和 trace 记录。只有在没有 SDK 的语言或环境中集成时，才直接调用 API。

向 `/api/v1/guardrails/validations` 发送 `POST` 请求，携带要检查的文本和要运行的校验列表：

```bash wordWrap
curl -X POST http://localhost:5000/api/v1/guardrails/validations \
  -H "Content-Type: application/json" \
  -d '{
    "text": "My name is John Doe and my email is john.doe@example.com.",
    "validations": [
      {
        "type": "TOPIC",
        "config": {
          "topics": ["politics", "religion", "artificial intelligence"],
          "threshold": 0.5,
          "mode": "restrict"
        }
      },
      {
        "type": "PII",
        "config": {
          "entities": ["PERSON", "EMAIL_ADDRESS"],
          "language": "en",
          "threshold": 0.5
        }
      }
    ]
  }'
```

响应报告一个总的 `validation_passed` 标志，以及每项校验的结果和驱动各项决策的分数。

### 请求与响应参考

**请求字段：**

* `text`（必填）—— 要校验的文本。
* `validations`（必填）—— 要运行的校验列表。每项包含 `type`（`TOPIC` 或 `PII`）和 `config`：
  * **`TOPIC` 配置：**
    * `topics`（必填）—— 用于比对的主题列表。
    * `threshold`（默认 `0.5`）—— 主题检测的置信度阈值。
    * `mode`（必填）—— `restrict` 在任何主题都不匹配时通过（内容过滤）；`allow` 在至少一个主题匹配时通过（内容分类）。
  * **`PII` 配置：**
    * `entities`（可选）—— 要检测的实体类型。默认为 `IP_ADDRESS`、`PHONE_NUMBER`、`PERSON`、`MEDICAL_LICENSE`、`URL`、`EMAIL_ADDRESS`、`IBAN_CODE`。完整列表见 [Presidio 支持的实体](https://microsoft.github.io/presidio/supported_entities/)。
    * `language`（默认 `en`）—— 文本语言。
    * `threshold`（默认 `0.5`）—— PII 检测的置信度阈值。

**响应示例：**

```json wordWrap
{
  "validation_passed": false,
  "validations": [
    {
      "validation_passed": false,
      "type": "PII",
      "validation_config": {
        "entities": ["PERSON", "EMAIL_ADDRESS"],
        "language": "en",
        "threshold": 0.5
      },
      "validation_details": {
        "detected_entities": {
          "PERSON": [{ "start": 11, "end": 19, "score": 0.85, "text": "John Doe" }],
          "EMAIL_ADDRESS": [{ "start": 36, "end": 56, "score": 1.0, "text": "john.doe@example.com" }]
        }
      }
    }
  ]
}
```

## 下一步

[Rules](guardrails.md)

五种规则类型以及如何配置每一种。

[Guardrails 概览](overview.md)

了解何时使用护栏，何时使用在线评估。