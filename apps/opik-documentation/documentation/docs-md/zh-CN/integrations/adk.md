> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Google Agent Development Kit (Python)

> 从这里开始，将 Opik 集成到基于 Google Agent Development Kit 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

> **注意**
>
> 在 Opik 2.0 中，数据集与实验都以项目为范围。创建数据集和运行实验时请务必指定 `project_name`，以便它们与正确的项目关联。

[Agent Development Kit (ADK)](https://google.github.io/adk-docs/) 是一个灵活且模块化的框架，用于开发和部署 AI 智能体。ADK 可与主流 LLM 和开源生成式 AI 工具配合使用，其设计重点是紧密集成 Google 生态与 Gemini 模型。ADK 让你可以轻松上手由 Gemini 模型和 Google AI 工具驱动的简单智能体，同时为更复杂的智能体架构与编排提供所需的控制力与结构化能力。

本指南将展示如何将 Opik 与 Google ADK 集成，使所有 ADK 调用都以 Trace 的形式记录到 Opik 中。我们将介绍三种关键集成模式：

1. **自动追踪智能体** —— 推荐方案，使用 `track_adk_agent_recursive` 实现无侵入埋点
2. **手动配置回调** —— 备选方案，显式设置回调以获得细粒度控制
3. **混合追踪** —— 将 Opik 装饰器与 ADK 回调结合，实现全面的可观测性

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=google-adk\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=google-adk\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

Opik 提供与 ADK 的全面集成，自动为所有智能体执行、工具调用和 LLM 交互记录 Trace，并附带详尽的成本追踪与错误监控。

## 核心特性

* **一行代码埋点**：使用 `track_adk_agent_recursive` 自动追踪整个智能体层级
* **自动成本追踪**：覆盖所有受支持的 LLM 提供商，包括 LiteLLM 模型（OpenAI、Anthropic、Google AI、AWS Bedrock 等）
* **完全兼容** `@opik.track` 装饰器，支持混合追踪方案
* **线程支持**：适用于使用 ADK 会话的对话式应用
* **自动生成智能体图可视化**：为复杂的多智能体工作流生成 Mermaid 图
* **全面的错误追踪**：提供详细错误信息与堆栈跟踪

## 快速开始

### 安装

首先，确保已安装 `opik` 与 `google-adk`：

```bash wordWrap
pip install opik google-adk
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)，其中涵盖：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管、Cloud 与 Enterprise** 部署
* **配置文件**与环境变量

### 配置 Google ADK

配置 Google ADK 需要 LLM 提供商的 API Key。本示例使用 OpenAI。你可以[在该页面查找或创建 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

你可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 示例 1：自动追踪智能体（推荐）

追踪 ADK 智能体的推荐方式是使用 [`track_adk_agent_recursive`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/adk/track_adk_agent_recursive.html) 与 [`OpikTracer`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/adk/OpikTracer.html)，只需一次函数调用即可自动为整个智能体层级埋点。该方案既适用于单个智能体，也适用于复杂的多智能体设置：

```python wordWrap
import datetime
from zoneinfo import ZoneInfo

from google.adk.agents import LlmAgent
from google.adk.models.lite_llm import LiteLlm
from opik.integrations.adk import OpikTracer, track_adk_agent_recursive

def get_weather(city: str) -> dict:
    """Get weather information for a city."""
    if city.lower() == "new york":
        return {
            "status": "success",
            "report": "The weather in New York is sunny with a temperature of 25 °C (77 °F).",
        }
    elif city.lower() == "london":
        return {
            "status": "success",
            "report": "The weather in London is cloudy with a temperature of 18 °C (64 °F).",
        }
    return {"status": "error", "error_message": f"Weather info for '{city}' is unavailable."}

def get_current_time(city: str) -> dict:
    """Get current time for a city."""
    if city.lower() == "new york":
        tz = ZoneInfo("America/New_York")
        now = datetime.datetime.now(tz)
        return {
            "status": "success",
            "report": now.strftime(f"The current time in {city} is %Y-%m-%d %H:%M:%S %Z%z."),
        }
    elif city.lower() == "london":
        tz = ZoneInfo("Europe/London")
        now = datetime.datetime.now(tz)
        return {
            "status": "success",
            "report": now.strftime(f"The current time in {city} is %Y-%m-%d %H:%M:%S %Z%z."),
        }
    return {"status": "error", "error_message": f"No timezone info for '{city}'."}

# Initialize LiteLLM with OpenAI gpt-4o
llm = LiteLlm(model="openai/gpt-4o")

# Create the basic agent
basic_agent = LlmAgent(
    name="weather_time_agent",
    model=llm,
    description="Agent for answering time & weather questions",
    instruction="Answer questions about the time or weather in a city. Be helpful and provide clear information.",
    tools=[get_weather, get_current_time],
)

# Configure Opik tracer
opik_tracer = OpikTracer(
    name="basic-weather-agent",
    tags=["basic", "weather", "time", "single-agent"],
    metadata={
        "environment": "development",
        "model": "gpt-4o",
        "framework": "google-adk",
        "example": "basic"
    },
    project_name="adk-basic-demo"
)

# Instrument the agent with a single function call - this is the recommended approach
track_adk_agent_recursive(basic_agent, opik_tracer)
```

现在，每次智能体执行都会自动记录到 Opik 平台，并附带详细的 Trace 信息：

![](../../_assets/images/28d5128200a5-3bc30da5cde14436211e08811c0ad2f91ab6558059fc21ad828786b5ba50222d.webp)

该方案会自动处理：

* **所有智能体回调**（智能体、模型与工具执行的前置/后置回调）
* **子智能体**与嵌套的智能体层级
* **包含其他智能体的智能体工具**
* **复杂工作流**，且所需代码最少

## 示例 2：手动配置回调（备选方案）

若想细粒度控制要埋点的回调，你可以手动配置 [`OpikTracer`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/adk/OpikTracer.html) 回调。该方案让你获得显式控制，但需要更多设置代码：

```python wordWrap
# Configure Opik tracer (same as before)
opik_tracer = OpikTracer(
    name="basic-weather-agent",
    tags=["basic", "weather", "time", "single-agent"],
    metadata={
        "environment": "development",
        "model": "gpt-4o",
        "framework": "google-adk",
        "example": "basic"
    },
    project_name="adk-basic-demo"
)

# Create the agent with explicit callback configuration
basic_agent = LlmAgent(
    name="weather_time_agent",
    model=llm,
    description="Agent for answering time & weather questions",
    instruction="Answer questions about the time or weather in a city. Be helpful and provide clear information.",
    tools=[get_weather, get_current_time],
    before_agent_callback=opik_tracer.before_agent_callback,
    after_agent_callback=opik_tracer.after_agent_callback,
    before_model_callback=opik_tracer.before_model_callback,
    after_model_callback=opik_tracer.after_model_callback,
    before_tool_callback=opik_tracer.before_tool_callback,
    after_tool_callback=opik_tracer.after_tool_callback,
)
```

> **注意**
>
> 大多数场景下，推荐使用 `track_adk_agent_recursive`（如示例 1 所示），它所需代码更少，并能自动处理复杂的智能体层级。

## 示例 3：多智能体设置与分层追踪

本示例演示一个复杂的多智能体设置，其中为不同任务准备了专用智能体。使用 `track_adk_agent_recursive`，只需一次函数调用即可为整个层级埋点：

```python wordWrap
def get_detailed_weather(city: str) -> dict:
    """Get detailed weather information including forecast."""
    weather_data = {
        "new york": {
            "current": "Sunny, 25°C (77°F)",
            "humidity": "65%",
            "wind": "10 km/h NW",
            "forecast": "Partly cloudy tomorrow, high of 27°C"
        },
        "london": {
            "current": "Cloudy, 18°C (64°F)",
            "humidity": "78%",
            "wind": "15 km/h SW",
            "forecast": "Light rain expected tomorrow, high of 16°C"
        },
        "tokyo": {
            "current": "Partly cloudy, 22°C (72°F)",
            "humidity": "70%",
            "wind": "8 km/h E",
            "forecast": "Sunny tomorrow, high of 25°C"
        }
    }

    city_lower = city.lower()
    if city_lower in weather_data:
        data = weather_data[city_lower]
        return {
            "status": "success",
            "report": f"Weather in {city}: {data['current']}. Humidity: {data['humidity']}, Wind: {data['wind']}. {data['forecast']}"
        }
    return {"status": "error", "error_message": f"Detailed weather for '{city}' is unavailable."}

def get_world_time(city: str) -> dict:
    """Get time information for major world cities."""
    timezones = {
        "new york": "America/New_York",
        "london": "Europe/London",
        "tokyo": "Asia/Tokyo",
        "sydney": "Australia/Sydney",
        "paris": "Europe/Paris"
    }

    city_lower = city.lower()
    if city_lower in timezones:
        tz = ZoneInfo(timezones[city_lower])
        now = datetime.datetime.now(tz)
        return {
            "status": "success",
            "report": now.strftime(f"Current time in {city}: %A, %B %d, %Y at %I:%M %p %Z")
        }
    return {"status": "error", "error_message": f"Time zone info for '{city}' is unavailable."}

def get_travel_info(from_city: str, to_city: str) -> dict:
    """Get basic travel information between cities."""
    travel_data = {
        ("new york", "london"): {"flight_time": "7 hours", "time_diff": "+5 hours"},
        ("london", "new york"): {"flight_time": "8 hours", "time_diff": "-5 hours"},
        ("new york", "tokyo"): {"flight_time": "14 hours", "time_diff": "+14 hours"},
        ("tokyo", "new york"): {"flight_time": "13 hours", "time_diff": "-14 hours"},
        ("london", "tokyo"): {"flight_time": "12 hours", "time_diff": "+9 hours"},
        ("tokyo", "london"): {"flight_time": "11 hours", "time_diff": "-9 hours"},
    }

    route = (from_city.lower(), to_city.lower())
    if route in travel_data:
        data = travel_data[route]
        return {
            "status": "success",
            "report": f"Travel from {from_city} to {to_city}: Approximately {data['flight_time']} flight time. Time difference: {data['time_diff']}"
        }
    return {"status": "error", "error_message": f"Travel info for '{from_city}' to '{to_city}' is unavailable."}

# Weather specialist agent (no Opik callbacks needed)
weather_agent = LlmAgent(
    name="weather_specialist",
    model=llm,
    description="Specialized agent for detailed weather information",
    instruction="Provide comprehensive weather information including current conditions and forecasts. Be detailed and informative.",
    tools=[get_detailed_weather]
)

# Time specialist agent (no Opik callbacks needed)
time_agent = LlmAgent(
    name="time_specialist",
    model=llm,
    description="Specialized agent for world time information",
    instruction="Provide accurate time information for cities around the world. Include day of week and full date.",
    tools=[get_world_time]
)

# Travel specialist agent (no Opik callbacks needed)
travel_agent = LlmAgent(
    name="travel_specialist",
    model=llm,
    description="Specialized agent for travel information",
    instruction="Provide helpful travel information including flight times and time zone differences.",
    tools=[get_travel_info]
)

# Configure Opik tracer for multi-agent example
multi_agent_tracer = OpikTracer(
    name="multi-agent-coordinator",
    tags=["multi-agent", "coordinator", "weather", "time", "travel"],
    metadata={
        "environment": "development",
        "model": "gpt-4o",
        "framework": "google-adk",
        "example": "multi-agent",
        "agent_count": 4
    },
    project_name="adk-multi-agent-demo"
)

# Coordinator agent with sub-agents
coordinator_agent = LlmAgent(
    name="travel_coordinator",
    model=llm,
    description="Coordinator agent that delegates to specialized agents for weather, time, and travel information",
    instruction="""You are a travel coordinator that helps users with weather, time, and travel information.

    You have access to three specialized agents:
    - weather_specialist: For detailed weather information
    - time_specialist: For world time information
    - travel_specialist: For travel planning information

    Delegate appropriate queries to the right specialist agents and compile comprehensive responses for the user.""",
    tools=[],  # No direct tools, delegates to sub-agents
    sub_agents=[weather_agent, time_agent, travel_agent],
)

# Use track_adk_agent_recursive to instrument all agents at once
# This automatically adds callbacks to the coordinator and ALL sub-agents
from opik.integrations.adk import track_adk_agent_recursive
track_adk_agent_recursive(coordinator_agent, multi_agent_tracer)
```

现在可以在 UI 中查看该 Trace，它展示了完整的层级结构：

![](../../_assets/images/a07515732009-83f119b3c840a279ba58a26f0343f9064f5cbbfc8f99b15b6e3b87fe347f1485.webp)

`track_adk_agent_recursive` 方案在以下场景中尤其强大：

* **多智能体系统**，包含协调器与专用智能体
* **顺序智能体**，包含多个处理步骤
* **并行智能体**，并发执行任务
* **循环智能体**，支持迭代式工作流
* **智能体工具**中包含嵌套智能体
* **复杂层级**，智能体结构深度嵌套

只需在顶层智能体上调用一次 `track_adk_agent_recursive`，所有子智能体及其操作都会被自动埋点，无需额外代码

## 成本追踪

Opik 会自动追踪智能体执行期间所有 LLM 调用的 token 用量与成本，不仅包括 Gemini LLM，还包括通过 `LiteLLM` 访问的模型。

> **提示**
>
> 在 [受支持的模型](../tracing/advanced/cost_tracking.md) 页面查看受支持模型与提供商的完整列表。

## 智能体图可视化

Opik 使用 Mermaid 图自动为你的智能体工作流生成可视化表示。图中展示：

* **智能体层级**与相互关系
* **顺序执行**流程
* **并行处理**分支
* **循环结构**与迭代
* **工具连接**与依赖关系

该图会自动计算并与每个 Trace 一起存储，清晰直观地呈现智能体的执行流程：

对于天气时间智能体，图如下所示：

![](../../_assets/images/82894a0cf877-b60f4a7e77a1d76194a3f93513c0b1f75a62e2bb110665a19a22c7e0582ee770.webp)

对于更复杂的智能体架构，展示图可能更有帮助：

![](../../_assets/images/b8d8cc3ef5ae-ab5a5c78f10aa8eaa876f7a6e714dd125c5405cfea07297659045cee87f1f0d1.webp)

## 示例 4：混合追踪 —— 将 Opik 装饰器与 ADK 回调结合

这个进阶示例展示如何将 Opik 的 `@opik.track` 装饰器与 ADK 的回调系统结合。当你有多步骤的复杂工具，需要单独追踪其内部操作，同时又要保持整体智能体 Trace 上下文时，这种方式非常有用。

可以在工具函数上同时使用 `track_adk_agent_recursive` 与 `@opik.track` 装饰器，以获得最大可见性：

```python wordWrap
from opik import track

@track(name="weather_data_processing", tags=["data-processing", "weather"])
def process_weather_data(raw_data: dict) -> dict:
    """Process raw weather data with additional computations."""
    # Simulate some data processing steps that we want to trace separately
    processed = {
        "temperature_celsius": raw_data.get("temp_c", 0),
        "temperature_fahrenheit": raw_data.get("temp_c", 0) * 9/5 + 32,
        "conditions": raw_data.get("condition", "unknown"),
        "comfort_index": "comfortable" if 18 <= raw_data.get("temp_c", 0) <= 25 else "less comfortable"
    }
    return processed

@track(name="location_validation", tags=["validation", "location"])
def validate_location(city: str) -> dict:
    """Validate and normalize city names."""
    # Simulate location validation logic that we want to trace
    normalized_cities = {
        "nyc": "New York",
        "ny": "New York",
        "new york city": "New York",
        "london uk": "London",
        "london england": "London",
        "tokyo japan": "Tokyo"
    }

    city_lower = city.lower().strip()
    validated_city = normalized_cities.get(city_lower, city.title())

    return {
        "original": city,
        "validated": validated_city,
        "is_valid": city_lower in ["new york", "london", "tokyo"] or city_lower in normalized_cities
    }

@track(name="advanced_weather_lookup", tags=["weather", "api-simulation"])
def get_advanced_weather(city: str) -> dict:
    """Get weather with internal processing steps tracked by Opik decorators."""

    # Step 1: Validate location (traced by @opik.track)
    location_result = validate_location(city)

    if not location_result["is_valid"]:
        return {
            "status": "error",
            "error_message": f"Invalid location: {city}"
        }

    validated_city = location_result["validated"]

    # Step 2: Get raw weather data (simulated)
    raw_weather_data = {
        "New York": {"temp_c": 25, "condition": "sunny", "humidity": 65},
        "London": {"temp_c": 18, "condition": "cloudy", "humidity": 78},
        "Tokyo": {"temp_c": 22, "condition": "partly cloudy", "humidity": 70}
    }

    if validated_city not in raw_weather_data:
        return {
            "status": "error",
            "error_message": f"Weather data unavailable for {validated_city}"
        }

    raw_data = raw_weather_data[validated_city]

    # Step 3: Process the data (traced by @opik.track)
    processed_data = process_weather_data(raw_data)

    return {
        "status": "success",
        "city": validated_city,
        "report": f"Weather in {validated_city}: {processed_data['conditions']}, {processed_data['temperature_celsius']}°C ({processed_data['temperature_fahrenheit']:.1f}°F). Comfort level: {processed_data['comfort_index']}.",
        "raw_humidity": raw_data["humidity"]
    }

# Configure Opik tracer for hybrid example
hybrid_tracer = OpikTracer(
    name="hybrid-tracing-agent",
    tags=["hybrid", "decorators", "callbacks", "advanced"],
    metadata={
        "environment": "development",
        "model": "gpt-4o",
        "framework": "google-adk",
        "example": "hybrid-tracing",
        "tracing_methods": ["decorators", "callbacks"]
    },
    project_name="adk-hybrid-demo"
)

# Create hybrid agent that combines both tracing approaches
hybrid_agent = LlmAgent(
    name="advanced_weather_time_agent",
    model=llm,
    description="Advanced agent with hybrid Opik tracing using both decorators and callbacks",
    instruction="""You are an advanced weather and time agent that provides detailed information with comprehensive internal processing.

    Your tools perform multi-step operations that are individually traced, giving detailed visibility into the processing pipeline.
    Use the advanced weather and time tools to provide thorough, well-processed information to users.""",
    tools=[get_advanced_weather],
)

# Instrument the agent with track_adk_agent_recursive
# The @opik.track decorators in your tools will automatically create child spans
from opik.integrations.adk import track_adk_agent_recursive
track_adk_agent_recursive(hybrid_agent, hybrid_tracer)
```

现在可以在 UI 中查看该 Trace：

![](../../_assets/images/05efe6220f77-32c7023dcd3f4c1ac8da9d93ae5b2016b6d00e3a46e3e76943bdb31644ee2683.webp)

## 与 @track 装饰器的兼容性

`OpikTracer` 与 `@track` 装饰器完全兼容，因此你可以创建混合追踪方案，将 ADK 智能体追踪与自定义函数追踪结合使用。
你既可以在另一个被追踪的函数中调用智能体，也可以在工具函数中调用被追踪的函数，所有 Span 与 Trace 的父子关系都会被保留！

## 线程支持

Opik 集成会自动处理 ADK 会话，并将其映射为 Opik 线程，以支持对话式应用：

```python wordWrap
from opik.integrations.adk import OpikTracer
from google.adk import sessions as adk_sessions, runners as adk_runners

# ADK session management
session_service = adk_sessions.InMemorySessionService()
session = session_service.create_session_sync(
    app_name="my_app",
    user_id="user_123",
    session_id="conversation_456"
)

opik_tracer = OpikTracer()
runner = adk_runners.Runner(
    agent=your_agent,
    app_name="my_app",
    session_service=session_service
)

# All traces will be automatically grouped by session_id as thread_id
```

该集成会自动：

* 将 ADK 会话 ID 用作 Opik 线程 ID
* 对相关对话与交互进行分组
* 将 app_name 与 user_id 记录为元数据
* 在多次交互之间保持对话上下文

你可以将会话视为一整段对话，并轻松跳转到所需的任一具体 Trace。

![](../../_assets/images/ad4bddb3c471-e48ccf3f85222abf12fc855abcc56c98df9536262dc11db69dd0212e47da1096.webp)

## 错误追踪

`OpikTracer` 提供全面的错误追踪与监控：

* **自动捕获错误**：智能体执行失败
* **详细堆栈跟踪**，包含完整上下文信息
* **工具执行错误**，包含输入/输出数据
* **模型调用失败**，包含提供商相关的错误详情

错误信息会自动记录到 Span 与 Trace 中，便于在生产环境中调试问题：

![](../../_assets/images/17c613d773ca-166ae9d36ad2d3d406293d9e0fb90f9abc910d6bae2b6949c52c1634ad251ffa.webp)

## 故障排查：Trace 缺失

使用 `Runner.run_async` 时，请确保完整处理所有事件，即使已找到最终响应（即 `event.is_final_response()` 为 `True` 时）也要继续。如果过早退出循环，OpikTracer 将无法记录最终响应，你的 Trace 也会不完整。不要使用会提前停止处理事件的代码：

```python wordWrap
async for event in runner.run_async(user_id=user_id, session_id=session_id, new_message=content):
    if event.is_final_response():
        ...
        break  # Stop processing events once the final response is found
```

关于如何最好地解决这一困惑，有一个上游讨论：[https://github.com/google/adk-python/issues/1695](https://github.com/google/adk-python/issues/1695)。

> **提示**
>
> 我们的团队已尝试解决这些问题，并尽可能让集成更健壮。如果你遇到类似
> 问题，首先建议将 `opik` 与 `google-adk` 都更新到最新版本。我们正在
> 积极改进这一集成，因此使用最新版本通常能获得最佳体验。

## 刷新 Trace

`OpikTracer` 对象提供 `flush` 方法，确保在退出脚本前将所有 Trace 都记录到 Opik 平台：

```python wordWrap
from opik.integrations.adk import OpikTracer

opik_tracer = OpikTracer()

# Your ADK agent execution code here...

# Ensure all traces are sent before script exits
opik_tracer.flush()
```

## 提示词集成

`OpikTracer` 可与 [Opik 提示词库](../prompt_engineering/getting-started.md) 一起使用，
轻松访问现有提示词或创建新的提示词，然后将它们关联到 ADK 智能体流程中的 Trace 或 Span。

```python wordWrap
import datetime
import uuid
from typing import Iterator, Optional
from zoneinfo import ZoneInfo

from google.adk import Agent, Runner
from google.adk.agents import LlmAgent
from google.adk.models.lite_llm import LiteLlm
from google.adk.sessions import InMemorySessionService
from google.genai import types as genai_types
from google.adk import events as adk_events

import opik
from opik.opik_context import update_current_trace
from opik.integrations.adk import OpikTracer, track_adk_agent_recursive

# Create prompt
system_prompt = opik.Prompt(
    name="system-prompt",
    prompt="You are a helpful assistant that provides accurate and concise answers.",
    project_name="my-project",
)

# Get prompt from the Prompt library
client = opik.Opik()
user_prompt = client.get_prompt(name="user-prompt")

def get_weather(city: str) -> dict:
    """Get weather information for a city."""
    # Add prompts to the current trace
    update_current_trace(
        prompts=[system_prompt, user_prompt]
    )

    if city.lower() == "new york":
        return {
            "status": "success",
            "report": "The weather in New York is sunny with a temperature of 25 °C (77 °F).",
        }
    elif city.lower() == "london":
        return {
            "status": "success",
            "report": "The weather in London is cloudy with a temperature of 18 °C (64 °F).",
        }
    return {"status": "error", "error_message": f"Weather info for '{city}' is unavailable."}

def get_current_time(city: str) -> dict:
    """Get current time for a city."""
    if city.lower() == "new york":
        tz = ZoneInfo("America/New_York")
        now = datetime.datetime.now(tz)
        return {
            "status": "success",
            "report": now.strftime(f"The current time in {city} is %Y-%m-%d %H:%M:%S %Z%z."),
        }
    elif city.lower() == "london":
        tz = ZoneInfo("Europe/London")
        now = datetime.datetime.now(tz)
        return {
            "status": "success",
            "report": now.strftime(f"The current time in {city} is %Y-%m-%d %H:%M:%S %Z%z."),
        }
    return {"status": "error", "error_message": f"No timezone info for '{city}'."}

# Initialize LiteLLM with OpenAI gpt-4o
llm = LiteLlm(model="openai/gpt-4o")

# Create the basic agent
basic_agent = LlmAgent(
    name="weather_time_agent",
    model=llm,
    description="Agent for answering time & weather questions",
    instruction="Answer questions about the time or weather in a city. Be helpful and provide clear information.",
    tools=[get_weather, get_current_time],
)

# Configure Opik tracer
opik_tracer = OpikTracer(
    name="basic-weather-agent",
    tags=["basic", "weather", "time", "single-agent"],
    metadata={
        "environment": "development",
        "model": "gpt-4o",
        "framework": "google-adk",
        "example": "basic"
    },
    project_name="adk-basic-demo"
)

# Instrument the agent with a single function call - this is the recommended approach
track_adk_agent_recursive(basic_agent, opik_tracer)

```