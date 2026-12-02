> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Twilio Agent Connect

> 从这里开始，将 Opik 集成到你的 Twilio Agent Connect 语音智能体，实现端到端的 LLM 可观测性、单元测试与优化。

[Twilio Agent Connect](https://www.twilio.com/docs/conversations/agent-connect)（TAC）是一个用于构建可接听真实电话的 AI 智能体的框架。它负责电话通信、语音转文字和文字转语音，并会把来电者的转写消息传递给你的处理函数。

本指南说明如何将你的语音智能体记录到 Opik。你将追踪每一次来电者轮次，把一次通话的所有轮次归入同一个会话，并附加通话录音，以便你能听到来电者听到的内容。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=docs\&utm_content=twilio\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=docs\&utm_content=twilio\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

安装 `opik` 和 `twilio-agent-connect` 包：

```bash wordWrap
pip install opik twilio-agent-connect
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关详细说明，请参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

## 记录 Trace

Twilio Agent Connect 会为每一次来电者轮次调用一次你的处理函数。为该处理函数添加 `@opik.track` 装饰器，每个轮次就会成为一个 Trace。

将 `thread_id` 设置为会话 id，这样同一次电话通话的每个轮次都会被归入同一个 Opik 线程：

**`agent.py`**

```python title="agent.py" wordWrap
import opik
from opik import opik_context
from tac import TAC, TACConfig
from tac.models.session import ConversationSession
from tac.models.tac import TACMemoryResponse

tac = TAC(TACConfig(
    account_sid=TWILIO_ACCOUNT_SID,
    auth_token=TWILIO_AUTH_TOKEN,
    api_key=TWILIO_API_KEY,
    api_secret=TWILIO_API_SECRET,
    phone_number=TWILIO_PHONE_NUMBER,
))


@opik.track(name="voice-agent-turn", project_name="my-voice-agent")
async def handle_message_ready(
    message: str,
    context: ConversationSession,
    memory: TACMemoryResponse | None,
) -> str:
    # Group every turn of this call into one Opik thread
    opik_context.update_current_trace(thread_id=context.conversation_id)

    response = await run_my_agent(message, context, memory)
    return response


tac.on_message_ready(handle_message_ready)
```

这就是全部追踪设置。一个来电者轮次对应一个 Trace，一次电话通话对应一个线程。

你也可以将有用的通话详情记录为元数据：

```python wordWrap
opik_context.update_current_trace(
    thread_id=context.conversation_id,
    metadata={
        "channel": context.channel,
        "profile_id": context.profile_id,
    },
)
```

## 为轮次添加 Span

语音智能体在作答之前通常会做几件事：查询来电者信息、搜索知识库、调用若干工具，然后调用 LLM。为这些函数分别添加 `@opik.track`，它们就会作为嵌套 Span 出现在该轮次的 Trace 下，这样你就能看到时间花在哪里，以及每个步骤返回了什么。

使用 `type` 参数告诉 Opik 这是哪类步骤。Opik 会以不同方式展示 `llm` 和 `tool` Span，而 token 用量与成本出现在 `llm` Span 中。

**`agent.py`**

```python title="agent.py" wordWrap
@opik.track(name="knowledge-search", type="general")
def search_knowledge_base(query: str) -> list[str]:
    return my_vector_store.search(query)


@opik.track(name="account-lookup", type="tool")
def account_lookup(phone: str) -> dict:
    return billing_api.get_account(phone)


@opik.track(name="generate-reply", type="llm")
def generate_reply(messages: list[dict]) -> str:
    ...


@opik.track(name="voice-agent-turn")
async def handle_message_ready(message, context, memory) -> str:
    opik_context.update_current_trace(thread_id=context.conversation_id)

    # Each call below becomes a span on this turn's trace
    docs = search_knowledge_base(message)
    account = account_lookup(context.author_info.address)
    return generate_reply(build_messages(message, docs, account))
```

### 为 Span 添加详细信息

在被追踪的函数内部，使用 `update_current_span` 记录参数与返回值未覆盖的任何内容：

```python wordWrap
from opik import opik_context


@opik.track(name="knowledge-search", type="general")
def search_knowledge_base(query: str) -> list[str]:
    results = my_vector_store.search(query)

    opik_context.update_current_span(
        metadata={"index": "support-articles", "top_k": 5},
        output={"documents": results, "hit_count": len(results)},
    )
    return results
```

> **提示**
>
> 有关完整的选项集合，包括如何在不使用装饰器的情况下记录 Span，请参见
> [记录 Trace](../tracing/advanced/log_traces.md) 指南。

### 自动追踪 LLM 调用

如果你直接调用 LLM 提供商，请使用对应的 Opik 集成，而不是自己编写 `llm` Span。这样 token 用量、成本和模型参数都会为你记录，且这些 Span 仍会嵌套在当前轮次下：

**`agent.py`**

```python title="agent.py" wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

client = track_openai(OpenAI())


@opik.track(name="voice-agent-turn")
async def handle_message_ready(message, context, memory) -> str:
    opik_context.update_current_trace(thread_id=context.conversation_id)

    response = client.chat.completions.create(
        model="gpt-4o-mini",
        messages=build_messages(message, context),
    )
    return response.choices[0].message.content
```

参见 [OpenAI](openai.md)、[Anthropic](anthropic.md) 和 [Gemini](gemini.md) 集成，或浏览[所有集成](overview.md)找到你使用的框架。

## 添加护栏

电话通话是一条实时且无人值守的渠道，因此很适合检查来电者说了什么以及智能体即将说什么。Opik 护栏在同一请求中运行，每次检查都会以其自身的通过或失败结果出现在该轮次的 Trace 上。

**`agent.py`**

```python title="agent.py" wordWrap
from opik import exceptions
from opik.guardrails import Guardrail, PII, PromptInjection

inbound = Guardrail(
    rules=[
        PromptInjection(),
        PII(entities=["CREDIT_CARD", "PHONE_NUMBER", "EMAIL_ADDRESS"]),
    ]
)


@opik.track(name="voice-agent-turn")
async def handle_message_ready(message, context, memory) -> str:
    opik_context.update_current_trace(thread_id=context.conversation_id)

    try:
        inbound.validate(message)
    except exceptions.GuardrailValidationFailed:
        return "Sorry, I can't help with that. Let me put you through to a colleague."

    return await run_my_agent(message, context, memory)
```

有关可用的检查，请参见[护栏概览](../guardrails/overview.md)；如果你需要基于自己的策略训练的护栏，请参见[自定义护栏](../guardrails/custom-guardrails.md)。

## 记录通话录音

你的处理函数接收的是文本，因为 Twilio 负责语音转文字和文字转语音。要在 Opik 中收听对话，请使用 Twilio 录制通话，并将音频附加到你的线程。Opik 支持内联播放音频附件。

### 第 1 步：开始录制

Twilio Agent Connect 允许你在收到来电时运行代码。使用该钩子开始录制，并告诉 Twilio 在音频就绪时通知你的位置：

**`recording.py`**

```python title="recording.py" wordWrap
from twilio.rest import Client
from tac.models.voice import TwiMLOptions, TwiMLRequest

twilio = Client(TWILIO_API_KEY, TWILIO_API_SECRET, TWILIO_ACCOUNT_SID)


async def start_recording(request: TwiMLRequest) -> TwiMLOptions:
    twilio.calls(request.call_sid).recordings.create(
        recording_channels="dual",
        recording_status_callback=f"{PUBLIC_URL}/recording",
    )
    return TwiMLOptions()


voice_channel.on_inbound_call_twiml(start_recording)
```

`recording_channels="dual"` 会将来电者和智能体保留在独立的音频声道上。

### 第 2 步：附加录音

通话结束时，Twilio 会带着音频链接调用你的 webhook。下载该音频，并将其附加到同一线程中的一个 Trace：

**`recording.py`**

```python title="recording.py" wordWrap
import httpx
import opik
from opik import Attachment

opik_client = opik.Opik(project_name="my-voice-agent")


@app.post("/recording")
async def recording_ready(request: Request):
    form = await request.form()
    call_sid = form["CallSid"]

    audio = httpx.get(
        f"{form['RecordingUrl']}.mp3",
        auth=(TWILIO_API_KEY, TWILIO_API_SECRET),
    )

    opik_client.trace(
        name="call-recording",
        thread_id=call_sid,
        output={"duration_s": int(form["RecordingDuration"])},
        attachments=[
            Attachment(
                data=audio.content,
                file_name=f"call-{call_sid}.mp3",
                content_type="audio/mpeg",
            )
        ],
    )
    opik_client.flush()
```

Twilio 使用 call SID 作为会话 id，因此录音会与该次通话的各轮次落入同一个 Opik 线程。在 Opik 中打开该线程，你就可以并排阅读转写文本和播放音频。

> **注意**
>
> 通话录音受当地关于同意的法律约束。在启用之前，请检查来电者所在地区适用的规则。

## 记录的内容

通过此设置，Opik 会记录：

* **线程**：每次电话通话一个，按顺序包含所有轮次
* **Trace**：每个来电者轮次一个，包含来电者的消息和智能体的回复
* **Span**：你的检索、工具和 LLM 调用，包括 token 用量和成本
* **护栏结果**：你在该轮次上运行的每次检查的通过或失败结果
* **附件**：通话录音，可在 Opik UI 中播放

## 后续步骤

* [记录 Trace](../tracing/advanced/log_traces.md) —— 完整的 Span 与 Trace API
* [记录媒体与附件](../tracing/advanced/log_multimodal_traces.md) —— 附件限制与支持的类型
* [护栏](../guardrails/overview.md) —— 在请求路径中检查输入与输出
* [在线评估](../production/online-evaluation/rules.md) —— 通话记录后自动为每次通话评分
* [所有集成](overview.md) —— 你使用的 LLM 提供商与框架

## 进一步改进

如果你对改进 Twilio Agent Connect 集成有任何问题或建议，请在我们的 GitHub 仓库上[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。