> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 未使用的技能

## 如何按开发者发现未使用的技能

Cost Intelligence 会看到开发者编码智能体发出的每一个请求。对于每位开发者和每个已安装的技能，它会在最近 30 天内测量两件事：

* **承载该技能的成本。** 每个已安装的技能都会把自己的名称和描述加入随每个请求发送的技能列表中。Cost Intelligence 按该开发者的请求实际支付的模型与缓存费率来计算这一条目的费用。
* **该技能运行的频率。**

在**这 30 天内运行零次**却被承载的技能，即为该开发者的未使用技能。同一个技能可能对某位开发者未使用，对另一位开发者却不可或缺，因此这一判断从不以整个团队为单位作出。建议中的金额，是对所有符合条件的（开发者，技能）对的承载成本求和。

与大多数建议不同，这一项不会改变组织的基线。应用它会为每位受影响的开发者写入一份**用户策略**，其中只列出该开发者未使用的技能；其他人都不会受到影响。策略下发到设备的方式见[下发成本策略](../roll-out-cost-policies.md)。在设备上，未使用的技能会保留技能列表中的名称，但会去掉描述，而重量几乎全部来自描述。

## 为什么这能省钱

技能列表位于每个请求的开头附近，因此会话中的每个请求都会再次携带它。缓存能让重复的列表更便宜，但缓存 Token 在每次被读取时仍会计费。

![一次会话的十轮对话以水平条形表示。系统提示词和未使用的技能始终存在，在每个请求中都相同；对话随每一轮增长，而每一轮都会再次发送整个对话。](../../../_assets/images/541947ab7f3c-unused-skills-cache.svg)

## 在需要时仍能使用技能

仅凭名称，智能体往往无法判断某个技能是否适用。`review-pr` 能自我说明；而像 `payments-runbook-v2` 这样的团队专用名称，几乎无法说明何时该用它。**技能门控**确保当提示词需要时，隐藏的技能仍能被找到。它运行在开发者的笔记本电脑上。

在 Claude 读取提示词之前，门控会把它连同隐藏的技能一起发送给一个小型决策模型，并得到一个「是」或「否」的回答。

**当某个技能适用时**，模型会回答「是」并指出该技能。门控会把这个技能的描述注入提示词，于是 Claude 看到该技能，就如同它一直被列出一样。

![当某个技能适用时：技能门控把提示词和隐藏技能发送给决策模型，模型回答 yes: docs。docs 技能描述被注入提示词，Claude 使用该技能。](../../../_assets/images/7a0de7ef5b68-skill-gate-yes.svg)

**当没有技能适用时**，模型回答「否」。不会注入任何内容，提示词原样到达 Claude。

![当没有技能适用时：决策模型回答否。不会注入任何内容，提示词原样到达 Claude。](../../../_assets/images/0ceca2971545-skill-gate-no.svg)

每个技能在每个会话中最多被添加一次，在会话被压缩之后会再次添加。这项检查的成本，只是它所节省请求成本的一小部分。

### 门控提出的问题

对决策模型的一次调用会询问两个关于提示词和隐藏技能的问题：是否有任何技能适用，以及哪一个最适用。

**`Request`**

```json title="Request" wordWrap
{
  "state": "USER MESSAGE:\nTurn these meeting notes into a doc the team can comment on\n\nSKILLS:\n- docs: Editable docs people share and comment on…\n…",
  "questions": {
    "any": { "type": "noul", "instructions": "Would any of the listed skills help answer the user's message?" },
    "skill0": {
      "type": "choice",
      "instructions": "Which listed skill would best help answer the user's message?",
      "criteria": { "docs": null, "skill-creator": null, "…": null }
    }
  }
}
```

### 决策模型的回答

`any` 表示存在某个技能有帮助的可能性。`skill0` 会在各技能之间分配概率，因此门控会加入所有高于某个小下限的技能，最多三个。

**`Response`**

```json title="Response" wordWrap
{
  "answers": {
    "any": { "type": "noul", "noul": 0.78 },
    "skill0": {
      "type": "choice",
      "probabilities": { "docs": 0.71, "skill-creator": 0.22, "…": 0.07 }
    }
  }
}
```

## 能省多少

在使用 Cost Intelligence 的各组织中，未使用的技能描述约占编码智能体支出的 5%。你自己的比例取决于组织使用技能的多少：安装的技能越多、每位开发者的请求越多，节省就越大。

* **技能描述的大部分成本，都花在没人运行的技能上。** 在我们自己的组织中，承载技能描述所花费的每 10 美元中，有接近 9 美元花在了该开发者在 30 天内从未使用过的技能上。一名典型开发者承载了大约 150 个这样的技能。
* **这项检查远比它移除的东西便宜。** 决策模型会把每个提示词连同该开发者的隐藏技能一起读取，每个提示词一次。按典型的决策模型价格计算，检查每个提示词的成本不到隐藏描述成本的一百零一分之一。

|                                                     | 每月编码智能体支出的占比 |
| --------------------------------------------------- | ----------------------------------- |
| 未使用的技能描述，随每个请求承载 | 约 5%，取决于技能使用情况    |
| 决策模型，检查每个提示词               | 低于 0.05%                         |

当需要某个隐藏技能时，它的描述会在该会话中回来，这会加回一点成本。

## 下一步

[减少编码智能体支出](../reduce-agent-spend.md)

在你自己的流量上发现并估算可节省的金额。

[下发成本策略](../roll-out-cost-policies.md)

用户策略如何到达设备并持续生效。