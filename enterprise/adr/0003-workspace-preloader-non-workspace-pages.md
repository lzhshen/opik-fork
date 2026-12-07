# ADR-0003: 四类非工作区页面由前端插件 `WorkspacePreloader` 短路接管

- **日期**：2026-12-07
- **状态**：已采纳（Accepted）

## 背景

企业版新增了四类不在任何工作区上下文内的页面：登录页、平台管理员管理后台、「你还没有加入任何工作区」页、「账号已停用」页。Opik 前端的插件路由注册点 `PluginManifest.routes({ workspaceGuard })` 只能挂在 `workspaceGuardRoute` 下。

## 决策

由前端插件的 **`WorkspacePreloader`** 槽位短路接管这四类页面，同时在插件 `manifest.ts` 中向 `workspaceGuardRoute` 注册 `/login`、`/admin/*`、`/no-workspace`、`/account-disabled` 路由。

源码核查确认（`apps/opik-frontend/src/v2/layout/WorkspaceGuard/WorkspaceGuard.tsx`）：`WorkspacePreloader` 包裹在 `PermissionsProvider`、`FeatureTogglesProvider`、`ServerSyncProvider` 与 `PageLayout` **最外层**。因此在未登录、账号停用、无工作区或访问 `/admin/*` 时，`WorkspacePreloader` 可直接短路渲染对应页面而不渲染 `{children}`，既不触发工作区宿主请求，也完整复用 React 19 / Tailwind / Radix UI 与 EN-04 双语机制。

## 放弃的方案

- 由管理服务单独托管一套静态前端页面：需要维护两套前端构建、独立组件样式和双语切换体系；仅作为 EN-01 实测出现不可克服的宿主冲突时的退路。

## 后果

- EN-01 须优先用端到端场景实测验证 `WorkspacePreloader` 短路渲染登录页与未登录拦截，彻底关闭槽位可行性风险。
