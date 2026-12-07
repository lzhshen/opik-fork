> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 对 Spring AI（Java）进行可观测性

> 从这里开始，将 Opik 集成到基于 Spring AI 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

Spring AI 是一个旨在简化将 AI 与机器学习能力集成到 Spring 应用中的框架。它为使用 AI 模型、向量存储和 AI 驱动的功能提供了一套熟悉的、基于 Spring 的编程模型，使得在 Spring 生态内构建智能应用更加容易。

Spring AI 的主要优势在于与 Spring 框架的无缝集成，使开发者能够在构建 AI 驱动应用的同时，利用 Spring 的依赖注入、配置管理与测试能力。

## 快速开始

要在 Opik 中使用 Spring AI 集成，你需要安装 Spring AI 以及所需的 OpenTelemetry 包。
最简单的方式是使用 [OPIK SpringAI starter](https://github.com/comet-ml/opik-springai-demo) 项目。

### 前置条件

在运行演示应用之前，请确保已安装以下内容：

* **Java 21** 或更高版本
* **Maven 3.6+**，用于依赖管理与构建
* **OpenAI API Key**（仅 Opik Cloud 需要）- 在 [OpenAI Platform](https://platform.openai.com/) 注册
* **OPIK API Key** - 在 [Comet OPIK](https://www.comet.com/opik) 注册

### 安装

#### 1. 克隆仓库

```bash wordWrap
git clone git@github.com:comet-ml/opik-springai-demo.git
cd opik-springai-demo
```

#### 2. 验证 Java 安装

```bash wordWrap
java --version
```

确保已安装 Java 21 或更高版本。

#### 3. 验证 Maven 安装

```bash wordWrap
mvn --version
```

#### 4. 安装依赖

```bash wordWrap
mvn clean install
```

## 环境配置

应用需要设置以下环境变量：

### 必需变量

* **OPENAI_API_KEY**：你的 OpenAI API Key
* **OTEL_EXPORTER_OTLP_ENDPOINT**：OPIK OpenTelemetry 端点
* **OTEL_EXPORTER_OTLP_HEADERS**：OPIK 的授权 Header

根据你的 Opik 部署方式配置环境变量：

### Opik Cloud

如果你使用 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 你也可以将 `Comet-Workspace` 参数改为其他值，以便将数据记录到不同的工作区。

### 企业版部署

如果你使用 Opik 企业版部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 你也可以将 `Comet-Workspace` 参数改为其他值，以便将数据记录到不同的工作区。

### 自托管实例

如果你自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 在 Spring AI 中使用 Opik

在 `application.yaml` 中为 Spring AI 设置 OpenTelemetry 插桩：

```yaml wordWrap
spring:
  application:
    name: spring-ai-opik-demo
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat:
        options:
          model: gpt-4o
          temperature: 0.7
server:
  port: 8085

# Enable OpenTelemetry tracing
management:
  tracing:
    sampling:
      probability: 1.0 # Sample all traces
  opentelemetry:
    tracing:
      export:
        otlp:
          endpoint: ${OTEL_EXPORTER_OTLP_ENDPOINT}
          headers: ${OTEL_EXPORTER_OTLP_HEADERS}

# Disable metrics and logs exporters via OpenTelemetry to avoid putting an extra load on the OpenTelemetry collector
otel:
  metrics:
    exporter: none
  logs:
    exporter: none
```

你的 Spring AI 代码现在将自动把 Trace 发送到 Opik：

```java wordWrap
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Service class responsible for handling chat-related operations.
 * Provides functionality to interact with an underlying LLM chat client.
 */
@Service
public class ChatService {

    private static final String TAGS_KEY = "opik.tags";
    private static final String METADATA_PREFIX = "opik.metadata.";

    private final Tracer tracer;
    private final ChatClient chatClient;

    public ChatService(ChatClient.Builder chatClientBuilder, Tracer tracer) {
        this.chatClient = chatClientBuilder.build();
        this.tracer = tracer;
    }

    public String askQuestion(@NonNull String question) {
        return chatClient
                .prompt(new Prompt(question))
                .call()
                .content();
    }

    public String askQuestion(@NonNull String question, List<String> tags, Map<String, String> metadata) {

        Span span = tracer.currentSpan();
        if (Objects.nonNull(span)) {
            setTags(span, tags);
            setMetadata(span, metadata);
        }

        return chatClient
                .prompt(new Prompt(question))
                .call()
                .content();
    }

    private void setTags(@NonNull Span span, List<String> tags) {
        if (!CollectionUtils.isEmpty(tags)) {
            span.tagOfStrings(TAGS_KEY, tags);
        }
    }

    private void setMetadata(@NonNull Span span, Map<String, String> metadata) {
        if ( !CollectionUtils.isEmpty(metadata) ) {
            // populate metadata
            metadata.forEach((String k, String v) ->
                    span.tag(METADATA_PREFIX + k, v));
        }
    }
}
```

## 运行演示应用

克隆 [OPIK SpringAI starter](https://github.com/comet-ml/opik-springai-demo) 仓库后，
可以通过以下任一方式运行演示应用：

### 方式 1：使用 Maven Spring Boot 插件

```bash wordWrap
export OTEL_EXPORTER_OTLP_HEADERS='Comet-Workspace=default,projectName=otel-springai-test' \
export OPENAI_API_KEY=sk-proj-your-api-key \
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
mvn spring-boot:run
```

### 方式 2：使用 JAR 文件

```bash wordWrap
mvn clean package

export OTEL_EXPORTER_OTLP_HEADERS='Comet-Workspace=default,projectName=otel-springai-test' \
export OPENAI_API_KEY=sk-proj-your-api-key \
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
java -jar target/spring-ai-demo-opik-0.0.1-SNAPSHOT.jar
```

### 方式 3：开发模式与自动重载

```bash wordWrap
export OTEL_EXPORTER_OTLP_HEADERS='Comet-Workspace=default,projectName=otel-springai-test' \
export OPENAI_API_KEY=sk-proj-your-api-key \
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Dspring.devtools.restart.enabled=true"
```

应用将在 `http://localhost:8085` 启动

## 使用 REST API 测试演示应用

之后，你可以向应用端点发送请求，与聊天机器人交互：

```bash wordWrap
curl --get --data-urlencode "question=How to integrate Spring AI with OpenAI for building chatbots?" http://localhost:8085/api/chat/ask-me
```

或向 `/api/chat/ask-enhanced` 端点发送 POST 请求，并在请求体中携带 TAGS 与 METADATA：

```bash wordWrap
curl -X POST \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What are the benefits of using Spring AI?",
    "tags": ["spring", "ai", "tutorial"],
    "metadata": {
      "userId": "user123",
      "sessionId": "session456",
      "category": "educational"
    }
  }' \
  http://localhost:8085/api/chat/ask-enhanced
```

运行演示应用后，你可以通过 **Projects** 页面中的 **Traces** 标签页查看 Opik 中的 Trace。

![Opik Traces 页面](../../_assets/images/483cbc5434ce-d3907ab71fb562abab81468eea69e58829046a56db2a0b6aab64844cfdf5a2af.webp)

## 进一步改进

如果你对改进 Spring AI 集成有任何问题或建议，请在我们的 GitHub 仓库上[提交 Issue](https://github.com/comet-ml/opik/issues/new/choose)。