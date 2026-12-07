> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 更新日志

> 聚焦 Agent Optimizer 功能的发布说明。

及时了解 Agent Optimizer 的更新。以下每条记录对应 `main` 分支上 `sdks/opik_optimizer/pyproject.toml` 的一次版本提升。对比链接可直接跳转到该版本落地的提交。由于 Opik 是一个 monorepo，你会看到下方提交链接中也包含与优化器无关的其他改动。

## 3.x 版本

要点：完整的公开、可用于生产的版本，设计与 Optimization Studio 协同工作。由于兼容性原因，MCP/工具优化在 `3.0.0`–`3.0.1` 中被暂时移除。

### 3.x 版本要点

* 首次在所有优化器上端到端支持完全原生的多智能体与多提示词优化。
* 所有优化器均支持与训练分离的专用推理模型。
* 所有优化器均支持多模态优化。
* 通过 `n` 参数与选择策略，在所有优化器上支持 pass\@k 评估。
* 对所有优化器进行了全面重构与规范化，代码更简洁、性能更好。

| 日期           | 版本 | 要点                                                                                                                                                                                                                                                                                                                                                |
| -------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **2026-02-24** | `3.1.0` | 重新在所有优化器上引入 MCP/工具优化，新增优化器基准测试运行时/引擎重构，改进多指标 Span 接线与快速失败评分行为，并新增对 Python 3.14 的支持。[提交 →](https://github.com/comet-ml/opik/compare/0bdabe06505db3cbe50fb12f8d0ee9d055448fef...7a7c15ff2593faad503ef18324ae730433fe9cd6) |
| **2026-01-28** | `3.0.1` | 抑制 Hugging Face notebook 中的噪声警告，通过新的 LiteLLM 调用 + JSON 模式修复 HotpotQA 多跳智能体，映射缺失的错误枚举使 UI 显示“Error”，HRPO 丰富输出修复与性能改进，清理附件 Span 以避免输出错误，修复 notebook 中的 HRPO 异步问题。                                                    |
| **2026-01-26** | `3.0.0` | 大规模重写：原生多智能体/多提示词优化、推理模型支持、pass\@k 评估以及优化器重构。破坏性变更：移除基于 MCP 的优化器。[提交 →](https://github.com/comet-ml/opik/compare/105f3ef0340d3e2c7c2e8d342766576c3519f748...98434bb3374280054ef6d8902b0cdc887bab25aa)                          |

## 2.x 版本

要点：引入包括 HRPO 与 GEPA 在内的新优化器、工具优化，并将覆盖范围扩展到早期仅支持提示词的工作流之外。破坏性变更包括放弃 MIPRO 转而采用 GEPA。

| 日期           | 版本  | 要点                                                                                                                                                                                                                                              |
| -------------- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **2026-01-22** | `2.3.12` | 修复优化器的破坏性问题。[提交 →](https://github.com/comet-ml/opik/compare/a327fa3c2fb4f7a9fac2d9bba05c02c8cc234a1e...105f3ef0340d3e2c7c2e8d342766576c3519f748)                                                                          |
| **2026-01-06** | `2.3.11` | 修复分层优化器的原因（reason）处理与数值相等判断。[提交 →](https://github.com/comet-ml/opik/compare/fe02947b0843f28d8f0e67eee55e6ba377a3cc42...a327fa3c2fb4f7a9fac2d9bba05c02c8cc234a1e)                                              |
| **2025-12-24** | `2.3.10` | 为 HRPO 补充缺失的 model 参数。[提交 →](https://github.com/comet-ml/opik/compare/2735ea6fcaf06d1dd275fbe0ef8297b0d5e5f490...fe02947b0843f28d8f0e67eee55e6ba377a3cc42)                                                                        |
| **2025-12-19** | `2.3.9`  | 修复分层优化器在提供 ID 时重复创建优化的问题。[提交 →](https://github.com/comet-ml/opik/compare/2f51ca37d072b91e0c6e1611884e254bfa95556a...2735ea6fcaf06d1dd275fbe0ef8297b0d5e5f490)                                    |
| **2025-12-15** | `2.3.8`  | 修复 Evolutionary 优化器对 OpenAI Responses API 的支持，在 GEPA 中新增校验，更新多模态示例。[提交 →](https://github.com/comet-ml/opik/compare/f1cd349e30a1ec8672733f0219ec5304cf6e4bc3...2f51ca37d072b91e0c6e1611884e254bfa95556a) |
| **2025-12-15** | `2.3.7`  | 将 Hierarchical 优化器重命名为 HAPO，修复 MetaPrompt 继承问题，清理 lint 问题。[提交 →](https://github.com/comet-ml/opik/compare/f98b169510ae185b269990d01995fe1594dbc6a5...f1cd349e30a1ec8672733f0219ec5304cf6e4bc3)                           |
| **2025-12-02** | `2.3.6`  | 提升 opik_optimizer 版本，新增 optimization_id 跳过逻辑、成本/延迟指标，修复 GEPA API/日志问题。[提交 →](https://github.com/comet-ml/opik/compare/68b46e0af5cd362b1ba80a83f8187e6596680d78...f98b169510ae185b269990d01995fe1594dbc6a5)                  |
| **2025-11-24** | `2.3.5`  | 修复版本不一致问题并改进 Few-Shot 优化器。[提交 →](https://github.com/comet-ml/opik/compare/04e8bab7b96d7cf94551bfc41bd44620813a8a6b...68b46e0af5cd362b1ba80a83f8187e6596680d78)                                                     |
| **2025-11-24** | `2.3.4`  | 优化器测试、基准测试与 MetaPrompt 改进。[提交 →](https://github.com/comet-ml/opik/compare/6a1bdba25642f4e5a1d3d54c4572b356b1d4f6b8...04e8bab7b96d7cf94551bfc41bd44620813a8a6b)                                                     |
| **2025-11-22** | `2.3.3`  | 基准测试重构，修复 Few-Shot 优化器对验证数据集的支持。[提交 →](https://github.com/comet-ml/opik/compare/5aa839b303c260b682f84693bbb60bbd10c7f5f3...6a1bdba25642f4e5a1d3d54c4572b356b1d4f6b8)                                  |
| **2025-11-21** | `2.3.2`  | 智能体示例修复。[提交 →](https://github.com/comet-ml/opik/compare/57aca7223afccabad482a9a1fcc9223f7e1d887f...5aa839b303c260b682f84693bbb60bbd10c7f5f3)                                                                                         |
| **2025-11-21** | `2.3.1`  | 修复验证数据集，将优化器重构为专用的 prompts 模块。[提交 →](https://github.com/comet-ml/opik/compare/eaea2994b870c8e587e01bc6cdc23832bb70e462...57aca7223afccabad482a9a1fcc9223f7e1d887f)                                |
| **2025-11-21** | `2.3.0`  | 支持验证数据集、更好的日志与评估 Trace、优化器版本提升。[提交 →](https://github.com/comet-ml/opik/compare/8e27945686005acf5e7c0e60e7fc0ce9ba58e4e8...eaea2994b870c8e587e01bc6cdc23832bb70e462)                           |
| **2025-11-21** | `2.2.7`  | 为 e2e 与工作流提供缓存/速度改进，修复 GEPA 适配器。[提交 →](https://github.com/comet-ml/opik/compare/aa39d0bab2b03d85de99cebc96275c497efffe84...8e27945686005acf5e7c0e60e7fc0ce9ba58e4e8)                                           |
| **2025-11-20** | `2.2.6`  | 重构 Datasets API。[提交 →](https://github.com/comet-ml/opik/compare/670dc8e0318719a9a133d527544babedd77671f9...aa39d0bab2b03d85de99cebc96275c497efffe84)                                                                                      |
| **2025-11-20** | `2.2.5`  | 确保 OptimizableAgent 支持，若干小修复。[提交 →](https://github.com/comet-ml/opik/compare/15c079f39785320d8e7ca7f0353452ffc94d2be7...670dc8e0318719a9a133d527544babedd77671f9)                                                                |
| **2025-11-19** | `2.2.4`  | 新增多模态优化 e2e 测试。[提交 →](https://github.com/comet-ml/opik/compare/edc874c1905fe3b2bc6ad532ae8d3f992567accd...15c079f39785320d8e7ca7f0353452ffc94d2be7)                                                                       |
| **2025-11-19** | `2.2.3`  | 基于 manifest 的任务支持，新增基准数据集。[提交 →](https://github.com/comet-ml/opik/compare/7d545959ad198c3ba3a9474c5e9e18b4fe3b938d...edc874c1905fe3b2bc6ad532ae8d3f992567accd)                                                        |
| **2025-11-18** | `2.2.2`  | HRPO 支持多模态输入，algorithms 包重构，支持自定义运行名。[提交 →](https://github.com/comet-ml/opik/compare/582646e0c8da8d8ea74c3424e1aca94c18cc3666...7d545959ad198c3ba3a9474c5e9e18b4fe3b938d)                             |
| **2025-11-08** | `2.2.1`  | 移除缓存，新增 MCP 智能体提示词与基准测试，修复 GEPA e2e 测试。[提交 →](https://github.com/comet-ml/opik/compare/54eeef28c7eb0ddfd25bd471c3e33d8c95d3a57f...582646e0c8da8d8ea74c3424e1aca94c18cc3666)                                      |
| **2025-10-23** | `2.2.0`  | 公共方法重构与优化器清理。[提交 →](https://github.com/comet-ml/opik/compare/ae4eb603337cd298013dfc54e3f3c3eb3084e102...54eeef28c7eb0ddfd25bd471c3e33d8c95d3a57f)                                                                 |
| **2025-10-23** | `2.1.3`  | 多指标优化目标、HRPO 日志改进、公共方法重构。[提交 →](https://github.com/comet-ml/opik/compare/a0d049f8a45a010f8ae1f6eecc73ff4c2c1ba29f...ae4eb603337cd298013dfc54e3f3c3eb3084e102)                      |
| **2025-10-11** | `2.1.2`  | 修复元数据中缺失的优化器名称。[提交 →](https://github.com/comet-ml/opik/compare/04e0937e26bead34a70421057025bc182bf957e3...a0d049f8a45a010f8ae1f6eecc73ff4c2c1ba29f)                                                                |
| **2025-10-10** | `2.1.1`  | 引入 Hierarchical Reflective 优化器。[提交 →](https://github.com/comet-ml/opik/compare/47354f6d41123acd45330a0e3969892f86281ece...04e0937e26bead34a70421057025bc182bf957e3)                                                             |
| **2025-10-09** | `2.1.0`  | 固定 LiteLLM 版本，发布优化器 API 文档，新增仅参数调优。[提交 →](https://github.com/comet-ml/opik/compare/516ba494ffeeaf7ba9d49337f336ac7cd360a4f2...47354f6d41123acd45330a0e3969892f86281ece)                                      |
| **2025-10-02** | `2.0.1`  | 新增 GEPA 依赖与测试包 init 文件。[提交 →](https://github.com/comet-ml/opik/compare/c2230e13a2d956635f588bc0a52df16421507b6f...516ba494ffeeaf7ba9d49337f336ac7cd360a4f2)                                                            |
| **2025-10-01** | `2.0.0`  | 为 v2.0 发布更新 pyproject.toml。[提交 →](https://github.com/comet-ml/opik/compare/69dd9e6e61d3cd8aabe30a1ef814a5a57d74ef50...c2230e13a2d956635f588bc0a52df16421507b6f)                                                                      |

## 1.x 版本

要点：面向早期内部优化器 MetaPrompter、Evolutionary 以及 MIPRO 支持的初始研究版本。

| 日期           | 版本 | 要点                                                                                                                                                                                                                    |
| -------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **2025-10-01** | `1.1.0` | 优化器 MCP 与 EO、签名重构、为优化器发布准备文档与 dotfiles。[提交 →](https://github.com/comet-ml/opik/compare/67d147a8be9ad8ae70dea37fe2f649cda3a34ad3...69dd9e6e61d3cd8aabe30a1ef814a5a57d74ef50) |
| **2025-09-24** | `1.0.6` | 初始优化器打包清理。[提交 →](https://github.com/comet-ml/opik/commit/67d147a8be9ad8ae70dea37fe2f649cda3a34ad3)                                                                                             |

> **信息**
>
> 在找更早的更新？请浏览 [完整 Opik 更新日志](https://www.comet.com/docs/opik/changelog) 并按 **Agent Optimization** 标签筛选。