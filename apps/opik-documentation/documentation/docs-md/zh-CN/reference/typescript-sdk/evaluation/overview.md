> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估

TypeScript SDK 提供了简洁的方式来评估你的 LLM 应用，`evaluate` 函数可处理各种评估场景。

```mermaid
flowchart LR
    A[Dataset item] --> B[Evaluation Task]
    B --> C[Data Processing]
    C --> D[Metrics Scoring]
    D --> E[Evaluation Results]

    style A fill:#f9f9f9,stroke:#333,stroke-width:2px
    style B fill:#e1f5fe,stroke:#333,stroke-width:2px
    style C fill:#e8f5e9,stroke:#333,stroke-width:2px
    style D fill:#e3f2fd,stroke:#333,stroke-width:2px
    style E fill:#fff3e0,stroke:#333,stroke-width:2px
```

## 结构

TypeScript SDK 评估文档包含：

* **[快速开始](quick-start.md)**：从基础评估开始上手
* **[数据集](datasets.md)**：使用评估数据集
* **[Evaluate 函数](evaluate_function.md)**：使用 evaluate 函数
* **[评估指标](metrics.md)**：可用指标以及创建自定义指标
* **[实验](experiments.md)**：创建和管理评估实验
* **[测试套件](test_suites.md)**：使用断言和执行策略进行回归测试