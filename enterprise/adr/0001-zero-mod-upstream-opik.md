# ADR-0001: 零修改 Opik 开源核心代码与 `/enterprise-api/` 同域入口

- **日期**：2026-12-07
- **状态**：已采纳（Accepted）

## 背景

我们在开源 Opik 2.4.0 之上自建企业级认证、工作区隔离、RBAC、服务账号与审计能力。升级到未来开源 Opik 版本时，希望仅重新构建即可，不陷入合并冲突。同时，Opik 后端（`/api/`）与新建的管理服务必须读取同一个浏览器会话 Cookie（`sessionToken`），因此必须在同一域名下对外暴露。

## 决策

1. **硬红线：不修改 Opik 开源核心代码**。所有自建路径统一收敛为四处：
   - 管理服务代码：`enterprise/management-service/`
   - 前端自建插件：`apps/opik-frontend/src/plugins/enterprise/`（唯一插件目录名）
   - 部署与本地代理配置：`enterprise/deploy/`
   - 端到端验收脚本：`enterprise/e2e/`（复用 Playwright，不改动上游 `tests_end_to_end/e2e/`）
   通过 Opik 原生认证回调开关（`AUTH_ENABLED`、`REACT_SERVICE_URL`、`AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC=0`）和前端插件槽位集成。
2. **同域网关与路径前缀**：在 `enterprise/deploy/` 下自带 compose override 与 nginx 配置（挂载到前端容器，不修改上游 `deployment/` 文件），管理服务对外统一使用 `/enterprise-api/` 前缀；本地前端开发在 `enterprise/deploy/vite.enterprise.config.ts` 中通过 Vite `mergeConfig` 包装上游 `apps/opik-frontend/vite.config.ts` 并注入 `/enterprise-api/` 代理，经 `vite --config` 启动（不改上游 `vite.config.ts`）。

## 放弃的方案

- 直接在 `apps/opik-backend` 和 `deployment/docker-compose/` 上打补丁：短期省事，但每次升级开源 Opik 都会产生高成本合并冲突。
- 使用 `/auth-api/` 前缀：管理服务覆盖工作区、角色、服务账号、审计与用量，远不止认证，`/enterprise-api/` 语义更准确且与 Opik 已占用的 `/api/`、`/oauth/`、`/.well-known/` 零冲突。
- 在 Opik 前再套一层独立网关容器：多维护一个组件，增加本地联调复杂度。

## 后果

- 由 `.archon/workflows/opik-enterprise/.shared/scripts/verify_gates.sh` 在每轮开发自动强制校验「零修改开源代码」红线。
- `enterprise/deploy/` 需维护一份与上游 `nginx_default_local.conf` 兼容的入口配置，并在升级 Opik 时复核上游新增的 nginx location（如 `/oauth/`）。
