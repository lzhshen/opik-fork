> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 概览

Opik Cloud 和 Enterprise 提供面向团队与组织的管理功能，包括：

* **基于角色的访问控制**：在组织和工作区级别分配细粒度权限
* **数据匿名化**（Enterprise，预览版）：为无权限查看敏感值的用户掩码 Trace 数据中的敏感值
* **单点登录（SSO）**：通过身份提供商使用 SAML 或 OIDC 验证用户身份
* **工作区隔离**：以独立的访问控制在不同团队之间隔离项目与数据
* **服务账号**：为 CI/CD 流水线和自动化工作流创建 API 密钥
* **用户管理**：从集中式仪表盘邀请团队成员、分配角色并管理访问权限
* **JWT 身份认证**：使用基于令牌的认证将 Opik 集成到现有系统中

> **注意**
>
> 适用于 [Opik Cloud](https://www.comet.com/site/products/opik/) 和 Enterprise。[联系我们](https://www.comet.com/site/about-us/contact-us/) 了解 Enterprise 定价。

## 快速开始

[Admin Dashboard](admin-dashboard/overview.md)

在管理界面中邀请用户、创建工作区并管理组织设置。

[角色与权限](roles_and_permissions.md)

了解组织角色和工作区角色如何控制用户可以访问的内容。

[身份认证](authentication/overview.md)

配置 SAML 或 OIDC 单点登录，或为程序化访问配置 JWT。

[工作区设置](workspace-settings/overview.md)

配置 AI 提供商、反馈定义以及其他工作区级别的偏好设置。

[数据匿名化](data_anonymization.md)

为没有 Original data view 权限的用户掩码邮箱、电话号码及其他敏感值。

## 核心概念

Opik 使用层级结构来组织用户与数据：

| 术语                  | 说明                                                                                     |
| --------------------- | ----------------------------------------------------------------------------------------------- |
| **Organization**      | 你的公司或团队。包含所有用户、工作区和账单设置。                     |
| **Workspace**         | 项目的容器。用户可以属于多个工作区，并在每个工作区中拥有不同角色。 |
| **Project**           | Trace 的容器。实验和数据集位于工作区级别。                   |
| **Organization Role** | 控制组织范围内的权限（例如，Admin 可以管理账单和用户）。              |
| **Workspace Role**    | 控制用户在特定工作区内可以执行的操作（例如，Editor 可以创建项目）。     |

这些概念之间的关系如下：

```mermaid
flowchart TD
    Org[Organization] --> Users[Users + Org Roles]
    Org --> Settings[Settings]
    Org --> WS[Workspaces]
    WS --> WSA[Workspace A]
    WS --> WSB[Workspace B]
    WSA --> MembersA[Members + Roles]
    WSA --> ProjectsA[Projects]
    WSB --> MembersB[Members + Roles]
    WSB --> ProjectsB[Projects]
```

> **提示**
>
> 建议为每个团队创建一个工作区。这样可以保持项目组织有序，并让你根据团队成员的职责为其分配不同的角色。