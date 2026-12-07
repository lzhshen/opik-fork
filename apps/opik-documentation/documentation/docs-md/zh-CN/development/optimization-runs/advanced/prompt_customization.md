> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义优化器提示词

> 了解如何覆盖和自定义 Opik 优化器使用的内部提示词模板，以添加领域约束、安全要求或自定义格式化。

Opik Optimizer 使用 **PromptLibrary** 系统，让你可以自定义每个优化器使用的内部提示词。适用于以下场景：

* 添加领域特定约束（法律、医疗、编码规范）
* 注入安全或合规要求
* 调整输出格式或风格
* 试验不同的推理方式

## 快速开始

每个优化器都接受 `prompt_overrides` 参数：

```python wordWrap
from opik_optimizer import MetaPromptOptimizer

# Simple dict override
optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides={"reasoning_system": "Be concise. Focus on clarity."}
)
```

## 工作原理

每个优化器都定义了各自的 `DEFAULT_PROMPTS` 字典，其键与该算法相关。PromptLibrary 会：

1. 存储默认提示词
2. 应用你的覆盖（字典或可调用对象）
3. 校验覆盖用到的键是否存在（尽早发现拼写错误）
4. 提供 `get_prompt()` 供运行时访问

```mermaid
flowchart LR
    subgraph Optimizer
        D[DEFAULT_PROMPTS<br />reasoning: ...<br />synthesis: ...]
    end

    subgraph PromptLibrary
        M[Merge with overrides]
        V[Validate keys]
        F[Format templates]
    end

    O[prompt_overrides<br />dict or callable]

    D --> M
    O --> M
    M --> V --> F

    F --> G[optimizer.get_prompt]
```

## 覆盖方法

### 字典覆盖（简单替换）

当你知道要用静态字符串替换哪个提示词时，这是最佳选择：

```python wordWrap
from opik_optimizer import EvolutionaryOptimizer

optimizer = EvolutionaryOptimizer(
    model="gpt-4o",
    prompt_overrides={
        "synonyms_system_prompt": "Return exactly ONE synonym. No explanation.",
        "infer_style_system_prompt": "Analyze the writing style briefly.",
    }
)
```

### 可调用对象覆盖（动态修改）

当你需要修改已有提示词、应用条件逻辑或更新多个提示词时，这是最佳选择：

```python wordWrap
from opik_optimizer import MetaPromptOptimizer
from opik_optimizer.utils.prompt_library import PromptLibrary

def customize_prompts(prompts: PromptLibrary) -> None:
    # List available keys
    print("Available keys:", prompts.keys())

    # Prepend a constraint to the reasoning prompt
    original = prompts.get("reasoning_system")
    prompts.set("reasoning_system", "Always respond in English.\n\n" + original)

    # Append format instructions to another prompt
    if "candidate_generation" in prompts.keys():
        prompts.set(
            "candidate_generation",
            prompts.get("candidate_generation") + "\n\nUse markdown formatting."
        )

optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides=customize_prompts
)
```

## 发现可用的键

每个优化器的提示词键各不相同。使用 `list_prompts()` 可以发现它们：

```python wordWrap
from opik_optimizer import MetaPromptOptimizer

optimizer = MetaPromptOptimizer(model="gpt-4o")
print("Available prompt keys:")
for key in optimizer.list_prompts():
    print(f"  - {key}")
```

### 各优化器的常用键

| 优化器                           | 键示例                                                                                      |
| ----------------------------------- | ------------------------------------------------------------------------------------------------- |
| **MetaPromptOptimizer**             | `reasoning_system`、`candidate_generation`、`synthesis`、`pattern_extraction_system`              |
| **EvolutionaryOptimizer**           | `infer_style_system_prompt`、`synonyms_system_prompt`、`semantic_mutation_system_prompt_template` |
| **FewShotBayesianOptimizer**        | `example_placeholder`、`system_prompt_template`                                                   |
| **HierarchicalReflectiveOptimizer** | `batch_analysis_prompt`、`synthesis_prompt`、`improve_prompt_template`                            |

## 在运行时读取提示词

创建优化器后，你可以查看当前的提示词：

```python wordWrap
optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides={"reasoning_system": "Custom prompt here..."}
)

# Get the current (possibly overridden) prompt
current = optimizer.get_prompt("reasoning_system")
print(current)

# Get the original default (before any overrides)
default = optimizer.prompts.get_default("reasoning_system")
print(default)
```

## 模板变量

有些提示词包含占位符，会在运行时用 Python 的 `{variable}` 格式填充。覆盖含占位符的提示词时，**要保持相同的占位符**：

```python wordWrap
# Original: "Generate {num_prompts} variations of the prompt."
# Your override should keep {num_prompts}:
prompt_overrides = {
    "candidate_generation": "Be creative. Generate {num_prompts} diverse variations."
}
```

## 使用场景

### 添加领域约束

```python wordWrap
def add_legal_constraints(prompts: PromptLibrary) -> None:
    for key in prompts.keys():
        original = prompts.get(key)
        prompts.set(key,
            "LEGAL CONTEXT: Do not reference specific case law.\n\n" + original
        )

optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides=add_legal_constraints
)
```

### 强制输出格式

```python wordWrap
optimizer = EvolutionaryOptimizer(
    model="gpt-4o",
    prompt_overrides={
        "infer_style_system_prompt": """
Analyze writing style. Return a JSON object with:
{
  "tone": "formal|casual|technical",
  "complexity": "simple|moderate|complex",
  "key_patterns": ["list", "of", "patterns"]
}
"""
    }
)
```

### 添加安全护栏

```python wordWrap
def add_safety_layer(prompts: PromptLibrary) -> None:
    safety_prefix = """
SAFETY REQUIREMENTS:
- Never generate harmful or offensive content
- Avoid personal identifiable information
- Flag uncertain responses

"""
    for key in prompts.keys():
        if "system" in key.lower():
            prompts.set(key, safety_prefix + prompts.get(key))

optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides=add_safety_layer
)
```

## 错误处理

PromptLibrary 会校验键，以尽早发现拼写错误：

```python wordWrap
# This will raise KeyError - "reasoing_system" is misspelled
optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides={"reasoing_system": "Oops, typo!"}  # KeyError!
)

# Error message shows available keys:
# KeyError: "Unknown prompt keys: ['reasoing_system'].
#            Available: ['candidate_generation', 'reasoning_system', ...]"
```

## 最佳实践

> **信息**
>
> **提示词自定义的实用建议：**
>
> 1. **先列出键** – 覆盖前始终先用 `list_prompts()` 查看可用的键
> 2. **保留占位符** – 若提示词含 `{variables}`，覆盖时务必保留
> 3. **增量测试** – 每次只覆盖一个提示词，以便定位影响
> 4. **复杂逻辑用可调用对象** – 字典更简单，可调用对象更强大
> 5. **不要破坏 JSON** – 有些提示词期望 JSON 输出，要保持该结构

## 完整示例

```python wordWrap
from opik_optimizer import MetaPromptOptimizer
from opik_optimizer.utils.prompt_library import PromptLibrary

def my_customizations(prompts: PromptLibrary) -> None:
    """Customize prompts for a code generation task."""

    # 1. Add coding focus to reasoning
    prompts.set(
        "reasoning_system",
        "You are an expert code prompt engineer.\n\n" + prompts.get("reasoning_system")
    )

    # 2. Enforce Python-specific patterns
    prompts.set(
        "candidate_generation",
        prompts.get("candidate_generation") + """

ADDITIONAL REQUIREMENTS:
- Prompts should encourage well-documented code
- Prefer type hints and docstrings
- Emphasize error handling and edge cases
"""
    )

# Create optimizer with customizations
optimizer = MetaPromptOptimizer(
    model="gpt-4o",
    prompt_overrides=my_customizations
)

# Verify customizations applied
print("Customized reasoning prompt:")
print(optimizer.get_prompt("reasoning_system")[:200] + "...")
```

## 相关

* [API 参考](api_reference.md) – 完整参数文档
* [自定义指标](custom_metrics.md) – 构建专用的评估指标
* [扩展优化器](extending_optimizers.md) – 创建自定义优化器子类