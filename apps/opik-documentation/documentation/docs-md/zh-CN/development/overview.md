> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 开发概览

Opik 提供了一套完整的智能体开发工作流：通过版本控制管理提示词与模型配置，在 Agent Playground 中带完整 Trace 测试改动，并直接在 UI 中部署新版本。

## 管理提示词与智能体配置

在[提示词库](../prompt_engineering/overview.md)中定义智能体的系统提示词、模型与参数。每次改动都会自动生成版本（`v1`、`v2`、`v3`……），因此你可以并排比较各版本配置，并在需要时回滚。

![](../../_assets/images/47d07ba9338b-c8de88ac5fdc9c61f9251dbcd4ec4d5c4b7c88d3f2cb82ec7610bc8c7b396747.webp)

智能体在运行时拉取所请求的提示词版本，因此无需重新部署代码即可更新提示词。

## 在 Agent Playground 中测试

用一条命令把本地智能体连接到 Opik：

```bash wordWrap
opik endpoint --project <project-name> -- python3 my_agent.py
```

然后在 Opik UI 中运行智能体。输入测试数据，点击 **Run**，即可看到带 Trace 的完整结果——每次 LLM 调用、工具调用和子步骤都会实时捕获。

![带有 Test input、Prompts 和 Result 面板的 Agent Playground](../../_assets/images/3ee1a63da437-1f2899c8ecbf0af6bb78832312fb8773fddd2138fb4691f6532b5d9638ed3eb6.webp)

使用 **Test input** 旁的 **Prompts** 面板，无需修改代码即可编辑智能体从提示词库加载的提示词。Playground 会用未保存的改动运行智能体，因此你可以在保存新版本之前先做测试。

## 发布新版本

当你对某次提示词改动满意时，在提示词库中将其保存为新版本，并
更新代码以固定使用该版本（或保持 `"latest"`）。每次改动都有版本记录，因此你随时可以
回滚。

## 更多工具

[提示词 Playground](../prompt_engineering/playground.md)

跨模型并排测试和比较提示词变体。基于数据集运行，进行系统性评估。

[优化运行](optimization-runs/overview.md)

使用内置优化算法自动优化提示词与智能体配置。