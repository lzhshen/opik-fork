> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 提示词 Playground

Playground 让你无需编写代码即可测试提示词改动并比较模型。你可以创建多个提示词变体、并排运行它们，并用测试套件验证结果——全部在 Opik UI 中完成。

![Playground 中两个提示词变体针对测试套件运行，显示通过/失败结果](../../_assets/images/2d642c3b69c0-b845a048a0ac3ad83a013e80af1030aa2d1ac0c1d354b6c1821d5e536b557795.webp)

## 并排比较提示词变体

Playground 中的每个变体都是独立的——它有自己的模型、消息和配置。这意味着你可以在同一视图中针对当前版本测试提示词改动、对同一条提示词尝试不同模型，或试验 temperature 和采样参数。

支持的提供商包括 OpenAI、Anthropic、Gemini、OpenRouter、Vertex AI 和自定义端点。Claude 和 o1/o3 等推理模型还提供思考强度（thinking effort）等额外控制。

点击 **Run**（Mac 上按 **Cmd+Enter**，Windows 和 Linux 上按 **Ctrl+Enter**）可一次性执行所有变体。当光标位于某个变体内时，快捷键只运行该变体。结果会实时流式返回，并附带模型响应、token 用量、延迟以及指向完整 Trace 的链接。

## 用测试套件验证

Playground 的真正威力在于让提示词变体针对数据集或测试套件运行。无需手动检查少量输入，你可以跨全套测试用例进行验证，并看清哪个变体表现更好。

### 绑定数据集或测试套件

点击页头的 **Run experiment**，选择 **Dataset** 或 **Test suite**，然后选中一个。对于数据集，还需选择用于打分的指标；测试套件则由其自带的断言打分。如果你使用模板变量（`{{variable_name}}`），它们会自动映射到数据集列。

### 运行实验

启动运行，让所有提示词变体针对每个条目执行。每个提示词变体各自成为一个实验。
结果显示在提示词下方的表格中，每个变体的输出并排展示。

### 查看结果

使用测试套件时，每个输出都会按测试套件的评估规则打分，并显示为通过/失败。你可以点击任意结果，查看完整的 Trace。

实验会自动保存——在 **Experiments** 标签页中可以随时比较它们。

## 模板变量

在提示词消息中使用 `{{variable_name}}` 语法即可创建动态模板。在标准模式下运行时，Playground 会要求你填写取值。在数据集模式下，变量会自动映射到数据集列。

### 图像、视频与音频

使用用户消息下方的图像、音频或视频按钮来附加媒体。输入 URL，或输入 `{{image}}` 之类的模板变量，读取存放 URL 或 base64 data URI 的数据集列。

如果希望每个数据集条目发送不同数量的图像，请把它们以列表形式存于一列，并把该列作为 `{{images}}` 添加一次。列表中的每一项都会成为独立的部分，因此包含三项的条目会发送三张图像，而列表为空的条目则什么都不发送。视频和音频列表的工作方式相同，以 JSON 文本保存的列表（例如 CSV 上传所保存的形式）也是如此。测试套件运行只读取顶层列，因此在那种场景下请使用 `{{images}}` 而不是 `{{input.images}}`。

```json
{ "images": ["https://example.com/front.jpg", "data:image/png;base64,iVBORw0KGgo..."] }
```

## 下一步

* [提示词库](overview.md) —— 在一个地方管理提示词以及智能体配置的其余部分
* [测试套件](../evaluation/building_evaluation_suites.md) —— 构建 Playground 实验所针对运行的测试用例
* [实验](../evaluation/advanced/evaluate_your_llm.md) —— 随时查看并比较实验结果