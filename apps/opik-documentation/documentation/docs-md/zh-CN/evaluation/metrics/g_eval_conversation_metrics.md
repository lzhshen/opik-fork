> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 会话级 GEval 指标

> 如何在完整会话上运行基于 GEval 的评审

# 会话级 GEval 指标

Opik 提供了封装基于 GEval 评审的适配器，使它们能够为整个会话线程评分。每个适配器都实现了 `ConversationThreadMetric`，这意味着你可以将它们插入 `evaluate_threads` 或任何处理聊天记录的流水线。

> \[!NOTE]
> 每个适配器只把最新一条助手消息的文本发送给底层评审。更早的轮次和用户消息不会进入评审提示词。适配器保留评审的推理过程：例如，`ConversationComplianceRiskMetric` 对同一条消息返回与 `ComplianceRiskJudge` 相同的理由。

| Metric                                       | Description                                                         | Underlying Judge                |
| -------------------------------------------- | ------------------------------------------------------------------- | ------------------------------- |
| `ConversationComplianceRiskMetric`           | 在受监管场景中标记非事实性 / 不合规的陈述。                          | `ComplianceRiskJudge`           |
| `ConversationDialogueHelpfulnessMetric`      | 为最终助手回复的有用程度评分。                                      | `DialogueHelpfulnessJudge`      |
| `ConversationQARelevanceMetric`              | 检查最终答案是否相关且直接。                                        | `QARelevanceJudge`              |
| `ConversationSummarizationConsistencyMetric` | 衡量摘要对源讨论内容的忠实程度。                                    | `SummarizationConsistencyJudge` |
| `ConversationSummarizationCoherenceMetric`   | 评估会话摘要的连贯性。                                              | `SummarizationCoherenceJudge`   |
| `ConversationPromptUncertaintyMetric`        | 估计最新助手消息的模糊程度。                                        | `PromptUncertaintyJudge`        |

## 用法

```python wordWrap
from opik.evaluation.metrics import ConversationComplianceRiskMetric
from opik.evaluation import evaluate_threads

metrics = [ConversationComplianceRiskMetric(model="gpt-4o-mini")]

results = evaluate_threads(
    dataset="my_threads_dataset",
    metrics=metrics,
)
```

每个适配器接受与底层 GEval 评审相同的关键字参数（`model`、`track`、`temperature`、`project_name` 等）。

### ConversationComplianceRiskMetric

当最新助手回复涉及不合规或高风险内容（财务建议、医疗指导、KYC 违规等）时将其标记出来。底层 ComplianceRiskJudge 会对最近的助手轮次评分，因此非常适合智能体转交人工审核的收件箱式工作流。可将其与自动路由配合使用，让高风险线程立即升级。

### ConversationDialogueHelpfulnessMetric

基于最终助手回复回答「助手最终是否帮助了用户？」这一问题。评审会奖励具体、可操作的回复。它看不到更早的轮次，因此无法发现助手是否忽略了某个澄清请求。可用于在客服或新用户引导流程中跟踪助手质量，这些场景下最后一条回复就是交还给用户的环节。

### ConversationQARelevanceMetric

为最终答案的相关性和直接程度评分。评审看不到用户的问题，只能看到答案。它能够捕捉细微的回避形式（「请参阅我们的文档」）或幻觉式的后续内容。团队常将其与基于检索的护栏结合，确保智能体每条最终答案都以正确的片段为依据。

### ConversationSummarizationConsistencyMetric

验证自动生成的摘要是否一致。评审只能看到最新一条助手消息，因此该消息必须同时包含摘要和用于核对的源事实。当你为较长的客服聊天或销售通话生成摘要，并需要确保概要不会捏造承诺或遗漏关键阻碍时，它尤其有用。可将其与人工抽检一起使用，以确定哪些摘要需要审核。

### ConversationSummarizationCoherenceMetric

从写作质量角度审视同一份摘要：是否有条理、易于浏览、逻辑分组合理？将其与一致性评审结合使用，可确保摘要在写入 CRM 备注或工单待办之前既忠实又易读。

### ConversationPromptUncertaintyMetric

精准定位缺少关键上下文的模糊文本（「你能把它完成吗？」）或包含互相冲突指令的内容。评审为最新助手消息评分，而不是用户提示词。找出这些情况后，你就可以主动向用户请求澄清，或在重新运行代价高昂的评估之前补充缺失的元数据来丰富提示词。