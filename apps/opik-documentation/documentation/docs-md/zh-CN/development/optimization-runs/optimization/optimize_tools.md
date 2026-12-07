> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化工具（MCP）

> 在不改动提示词文本的前提下改进 MCP 工具及参数描述。

当你希望把**工具签名**（描述 + 参数描述）与提示词文本或智能体逻辑分开优化时，请使用本指南。

## 本指南涵盖的内容

* 在不触碰提示词内容的情况下优化 MCP 工具描述。
* 在改进工具调用行为的同时保持 system/assistant/user 消息不变。
* 当服务器暴露大量工具时，只针对特定工具进行优化。

> **与提示词优化或智能体优化相互独立**
>
> 工具优化更新工具签名。提示词优化更新 system/user/assistant 内容。
> 智能体优化聚焦多步智能体逻辑。请让这些运行彼此独立，以隔离变更影响。

## 快速开始：仅工具优化

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    system="Use tools when needed.",
    user="{user_query}",
    tools=[
        {
            "type": "mcp",
            "server_label": "context7",
            "server_url": "https://mcp.context7.com/mcp",
            "allowed_tools": ["resolve-library-id", "query-docs"],
        }
    ],
)

optimizer = MetaPromptOptimizer(model="openai/gpt-4o-mini")
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=my_dataset,
    metric=answer_quality,
    optimize_prompts=False,  # keep prompt text fixed
    optimize_tools=True,     # optimize tool + parameter descriptions
)
```

除 `FewShotBayesianOptimizer`、`ParameterOptimizer` 和 `GepaOptimizer`（目前）之外，所有优化器都支持工具优化。

## 工具调用与 MCP 格式

你可以使用下列任一受支持的格式定义工具。工具优化会将其规范化为函数调用工具，同时保留原始 MCP 配置以保证可复现性。

### 支持的格式

| 格式                           | 适用场景                                 | 示例                                                                            |
| ------------------------------ | ---------------------------------------- | ------------------------------------------------------------------------------- |
| OpenAI MCP 工具条目（本地）     | 在本地运行 MCP 工具服务器                | `{"type": "mcp", "server_label": "...", "command": "...", "args": [...]}`       |
| OpenAI MCP 工具条目（远程）     | 调用远程 MCP 服务器                      | `{"type": "mcp", "server_label": "...", "server_url": "...", "headers": {...}}` |
| Cursor MCP 配置                | 从 Cursor 的 `mcpServers` JSON 转换      | `cursor_mcp_config_to_tools(cursor_config)`                                     |
| 函数工具                       | OpenAI 函数格式的非 MCP 工具             | `{"type": "function", "function": {...}}`                                       |

### OpenAI MCP 工具条目（本地/远程）

```python wordWrap
prompt = ChatPrompt(
    system="Use tools when needed.",
    user="{user_query}",
    tools=[
        {
            "type": "mcp",
            "server_label": "local_docs",
            "command": "npx",
            "args": ["-y", "@upstash/context7-mcp"],
            "env": {},
            "allowed_tools": ["resolve-library-id", "query-docs"],
        },
        {
            "type": "mcp",
            "server_label": "remote_docs",
            "server_url": "https://mcp.context7.com/mcp",
            "headers": {"CONTEXT7_API_KEY": "YOUR_API_KEY"},
            "allowed_tools": ["query-docs"],
        },
    ],
)
```

### Cursor MCP 配置（JSON）→ 工具

```python wordWrap
from opik_optimizer.utils.toolcalling import cursor_mcp_config_to_tools

cursor_config = {
    "mcpServers": {
        "context7": {
            "url": "https://mcp.context7.com/mcp",
            "headers": {"CONTEXT7_API_KEY": "YOUR_API_KEY"},
        }
    }
}

prompt = ChatPrompt(
    system="Use tools when needed.",
    user="{user_query}",
    tools=cursor_mcp_config_to_tools(cursor_config),
)
```

### Cursor 与 OpenAI ChatPrompt 风格对比

`ChatPrompt.tools` 直接接受 OpenAI 风格的 MCP 条目。Cursor 配置使用不同的
结构（`mcpServers`），必须先进行转换：

```python wordWrap
# OpenAI-style MCP tool entry (directly supported by ChatPrompt.tools)
openai_tools = [
    {
        "type": "mcp",
        "server_label": "context7",
        "server_url": "https://mcp.context7.com/mcp",
        "headers": {"CONTEXT7_API_KEY": "YOUR_API_KEY"},
        "allowed_tools": ["resolve-library-id", "query-docs"],
    }
]

# Cursor-style config (convert before assigning to ChatPrompt.tools)
cursor_config = {
    "mcpServers": {
        "context7": {
            "url": "https://mcp.context7.com/mcp",
            "headers": {"CONTEXT7_API_KEY": "YOUR_API_KEY"},
        }
    }
}
```

规范化之后，两种风格在评估与优化过程中的执行方式完全相同。

### 混合函数工具与 MCP 工具

```python wordWrap
prompt = ChatPrompt(
    system="Use tools when needed.",
    user="{user_query}",
    tools=[
        {
            "type": "function",
            "function": {
                "name": "search_wikipedia",
                "description": "Search Wikipedia abstracts.",
                "parameters": {
                    "type": "object",
                    "properties": {"query": {"type": "string"}},
                    "required": ["query"],
                },
            },
        },
        {
            "type": "mcp",
            "server_label": "context7",
            "server_url": "https://mcp.context7.com/mcp",
            "allowed_tools": ["query-docs"],
        },
    ],
)
```

## 只针对特定工具

当服务器暴露大量工具时，传入一个字典以选择你想要的子集：

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=my_dataset,
    metric=answer_quality,
    optimize_prompts=False,
    optimize_tools={
        "context7.resolve-library-id": True,
        "context7.query-docs": False,
    },
)
```

## 工具优化限制

为了让运行保持可控，`optimize_tools=True` 受
`DEFAULT_TOOL_CALL_MAX_TOOLS_TO_OPTIMIZE` 限制（默认值：3）。如果需要更多，请传入字典
以选择更小的工具子集。

## 优化工具时禁用工具使用

如果你希望优化工具描述但在评估期间不执行工具，请设置
`allow_tool_use=False`：

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=my_dataset,
    metric=answer_quality,
    optimize_prompts=False,
    optimize_tools=True,
    allow_tool_use=False,  # do not execute tools during evaluation
)
```

## 会改动哪些内容

* 工具的**描述**会被更新。
* 工具的**参数描述**会被更新。
* 当 `optimize_prompts=False` 时，提示词文本保持不变。

### 优化后的工具签名存放在哪里

优化后的工具在 `result.prompt.tools` 中返回。历史记录条目同时包含解析后的工具与原始 MCP 配置，以保证可复现性。

## 何时使用工具优化

| 场景                                     | 使用工具优化？ | 原因                                                  |
| ---------------------------------------- | -------------- | ----------------------------------------------------- |
| MCP 客户端注入 assistant 指令             | 是             | 保持 assistant 文本固定并改进工具使用。               |
| 提示词措辞需要改进                       | 否             | 改用 `optimize_prompts`。                             |
| 多智能体工作流                           | 可能           | 在智能体级改动之前先单独优化工具。                    |

## 限制

* 工具优化仅支持**单个提示词**。
* 在 `FewShotBayesianOptimizer`、`ParameterOptimizer` 或 `GepaOptimizer` 中不受支持。

## 疑难排查

### 查看工具调用调试日志

设置优化器日志级别以显示工具调用：

```bash wordWrap
export OPIK_OPTIMIZER_LOG_LEVEL=DEBUG
```

你将看到类似下面的工具调用日志行：

```
tool: event=tool_call call=query-docs({...})
```

### 出现「MCP remote server missing url」

请确认你的工具条目包含 `server_url`（OpenAI MCP 格式）或 `url`（Cursor 配置）。

### 工具没有出现

* 确认 MCP 服务器可达。
* 如果使用了 `allowed_tools`，请确认名称与服务器的工具列表一致。
* 对于远程服务器，请确认鉴权请求头正确。

### 评估期间工具调用很慢或失败

* 设置 `allow_tool_use=False`，在不运行工具的情况下优化描述。
* 在迭代工具描述期间缩小数据集规模。

## 后续步骤

* [优化提示词](optimize_prompts.md)
* [优化智能体](optimize_agents.md)
* [工具优化算法](../algorithms/tool_optimization.md)