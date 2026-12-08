# Opik 企业版自建编码与架构规范（评审标准）

> 本文件专供代码评审节点（`review-standards`）与实现阶段参考。机械可检查的规则优先由门禁脚本、Linter 或 ArchUnit 强制拦截，本文件聚焦需要工程判断与跨文件核对的规范。

## 1. 权威目录约定（全仓唯一口径）

- **管理服务代码**：`enterprise/management-service/`（Java 17 / Spring Boot 3 / Maven）
- **前端自建插件**：`apps/opik-frontend/src/plugins/enterprise/`（唯一插件目录名）
- **部署与本地代理配置**：`enterprise/deploy/`（含 compose override、nginx 配置，以及使用 Vite `mergeConfig` 包装上游配置的 `vite.enterprise.config.ts`）
- **端到端验收脚本**：`enterprise/e2e/`（复用 Playwright，不改动上游 `tests_end_to_end/e2e/`）
- **领域术语表与 ADR**：`enterprise/GLOSSARY.md`、`enterprise/adr/`
- **进度账本**：`enterprise/delivery-status.yaml`（**仅在 PR 合入主线后更新，故事分支禁止修改**）

## 2. 硬红线（任一违反均为阻塞项）

1. **零修改 Opik 开源核心代码与编排基础设施**
   - 故事分支的改动**仅允许**落在 `enterprise/`（不含 `enterprise/delivery-status.yaml`）和 `apps/opik-frontend/src/plugins/enterprise/`。
   - 严禁修改 `apps/opik-backend/`、`apps/opik-frontend/` 非自建插件源码（包括 `vite.config.ts`）、`sdks/`、`deployment/`、`tests_end_to_end/`、`AGENTS.md`、`.github/` 与 `.archon/`。
2. **四条 ArchUnit 包依赖规则及两条例外**（见 `enterprise/design/opik-enterprise-design.md` §3.1.4）
   - 聚合（`domain/<agg>/`）不依赖任何其他业务包或框架基础设施。
   - `domain` 只依赖本模块 `south/port` 接口，不直接依赖 `south/adapter` 或 MyBatis/HTTP 实现。
   - 跨上下文调用只能从 `south` 发起，且只允许使用目标上下文的 `pl` 与 `north/local`。
   - 模块依赖方向严格限定：`workspace → identity`；`audit` 只消费 `workspace/pl` 与 `identity/pl` 的事件类；`identity` 与 `usage` 不依赖其他业务模块。
   - **两处明确例外（不得误报阻塞）**：
     - 订阅事件时，`north/remote` 可以使用发出方 `pl` 里的事件类。
     - `shared/` 谁都可以用，它自己不依赖任何业务模块。
3. **权限场景必须双向验证**
   - 凡涉及权限的故事，必须同时测试「有权限放行」与「无权限被拒」。
   - 无权限一侧必须直接请求接口验证返回 `401` 或 `403` 且无数据副作用，不能只测前端隐藏按钮。
4. **敏感凭据安全**
   - API Key 仅存散列与前缀，完整 Key 仅在生成接口返回一次；日志、错误信息与测试证据中禁止明文泄露密钥或会话 Token。
5. **中英文双语文案**
   - 自建新增界面每一句可见文案必须同时提供中文与英文词条，不写死孤立文本；角色英文名严格使用 `Manage / Write / Annotate / Read`。
6. **严守范围边界**
   - 不实现 PRD 明确声明「本期不做」的能力（个人 API Key、限流/配额、站内通知、邀请机制、按项目授权、删除工作区、UASS 生产实现）。

## 3. 并行 Worktree 防冲突约定

- **Flyway 迁移脚本**：一律使用时间戳版本号（`VYYYYMMDDHHMMSS__<story_id>_<desc>.sql`），严禁使用递增序号 `V1`/`V2` 引发同波并发冲突；管理服务同时开启 `spring.flyway.out-of-order=true` 以允许并行分支乱序合入后持久库平滑迁移。
- **前端双语词条**：按功能域或故事分文件组织（如 `i18n/zh/<module>.ts`），避免同波多分支争抢同一个大 JSON。
- **插件路由与验收端口**：`manifest.ts` 路由注册保持按路径字母序；本地验收起服务必须绑定随机空闲端口，不抢占默认固定端口。

## 4. 目录与建模约定（见技术方案 §3.1.3）

- **领域模型模块**（`workspace`、`identity`）：严格分层 `north/remote`（仅协议转换）、`north/local`（事务与编排，不写业务规则）、`pl`（发布语言）、`domain`（聚合与领域服务）、`south/port`、`south/adapter`。
- **事务脚本模块**（`audit`、`usage`）：使用同名外层目录 `north/remote`、`north/local`、`pl`、`south`，不强行套聚合。
- **深模块原则（`codebase-design`）**：对外暴露小而稳的接口，隐藏内部复杂度；避免无意义的透传薄层（删除测试：删掉该层后复杂度是否真的分散到调用方）。
- **测试质量（`tdd`）**：只测公开接缝（HTTP 接口、鉴权回调防腐层、南向适配器契约、插件 UI 行为），不测私有方法，不 mock 内部协作者，不写重算实现逻辑的同义反复断言。
- **鉴权回调热路径故障隔离（ADR-0004）**：在 `/opik/auth`、`/opik/auth-session` 回调中，凡仅为审计/统计目的追加的额外查询或事件发布，要么整体放入异步线程执行，要么在回调线程包裹 `try/catch` 降级并仅记日志，严禁因审计辅助逻辑异常改变鉴权回调本身的 `200`/`401`/`403` 响应。
- **跨模块 `pl` 事件类型化**：事件中属于有限集合的语义字段（拒绝原因、角色/操作类型、结果状态等）优先在发出方 `pl` 包暴露强类型枚举；若兼容既有 `String` 码值，消费方映射必须使用 `getOrDefault` 或 fail-fast 校验，禁止无兜底的 `Map.get()`。
- **入口鉴权单次裁决与归档语义显式化**：`OperationAuthorizationInterceptor` 仅负责提取注解/Cookie/路径参数并将 `AccessAppService` 单次裁决结果转换为 `401`/`403`，严禁在拦截器中串联或回落多次 `AccessAppService` 调用拼装权限规则；任何新入口权限语义（含已归档工作区对平台管理员的放行/拒绝差异）必须建模为 `workspace/domain/Requirement` 变体并在 `AccessDecision.decide` 内统一裁决、补齐 `AccessDecisionTest` 单测；`shared/` 工作区级鉴权注解需显式标明归档放行策略，避免只读注解被写接口误用。
- **已有页面追加只读区块须联动缓存失效**：向已有前端页面新增基于 TanStack Query 的只读展示区块（如最近操作、统计卡片）时，必须核对同页既有 mutation 的 `invalidateQueries` / `refresh` 回调，确保操作后新增区块能同页即时刷新。

## 5. Fowler 代码坏味道基线（判断建议，非硬阻塞）

评审时检查以下 12 项（已被 Linter/ArchUnit 覆盖的跳过；项目成文规范优先于基线）：

- **Mysterious Name**：命名无法揭示职责 → 按 `enterprise/GLOSSARY.md` 重命名。
- **Duplicated Code**：多处出现相同逻辑形态 → 提取公共逻辑。
- **Feature Envy**：方法频繁伸手访问另一对象内部数据 → 移到数据所属聚合/对象。
- **Data Clumps**：同一组字段/参数反复结伴传递 → 封装为值对象。
- **Primitive Obsession**：用裸字符串/整数承载领域概念（如角色码、工作区状态） → 封装为领域类型/枚举。
- **Repeated Switches**：针对同一枚举/状态的分支散落多处 → 改为多态或集中映射。
- **Shotgun Surgery**：一个逻辑变更迫使修改大量分散文件 → 收拢到同一模块。
- **Divergent Change**：一个类因多种无关原因被修改 → 按职责拆分。
- **Speculative Generality**：为未要求的未来需求引入多余抽象/开关 → 删除并内联。
- **Message Chains**：冗长的 `a.b().c().d()` 链式访问 → 在起点提供单一方法。
- **Middle Man**：几乎纯转发的包装类 → 移除并直调目标。
- **Refused Bequest**：子类忽略或破坏父类契约 → 改用组合。
