> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Admin Dashboard

Admin Dashboard 是在 Opik 中管理组织的中心枢纽。组织管理员可以在这里管理用户、工作区、认证设置等。

> **注意**
>
> **访问要求**：你必须拥有 **Admin** 组织角色才能访问 Admin Dashboard。如果你的菜单中没有看到 Admin 选项，请联系你的组织管理员。

## 访问 Admin Dashboard

打开 Admin Dashboard：

1. 点击顶部导航栏中的 **工作区选择器**
2. 点击组织名称旁的 **设置图标**

![访问 Admin Dashboard](../../../_assets/images/e0fb24b12321-7762a5e77fab5616e9ebb729b566cd77ec33b37935ba42da75d6ca56aa0c4341.webp)

## 仪表盘分区

Admin Dashboard 提供以下分区的访问入口：

### Workspaces

管理组织中的工作区：

* **查看所有工作区**：查看组织中所有工作区的列表。
* **创建工作区**：为不同团队或项目新增工作区。
* **删除工作区**：移除不再需要的工作区。

在 [Workspaces](workspaces.md) 中了解更多。

### Users

管理用户对组织的访问权限：

* **查看成员**：查看组织中的所有用户及其角色。
* **查看待处理邀请**：查看发往组织的待处理邀请。
* **移除用户**：撤销不应再属于该组织的用户的访问权限。
* **更改角色**：在组织级别更新用户角色。

在 [Users](users.md) 中了解更多。

### Roles & Permissions

配置工作区级别的访问控制：

* **查看工作区角色**：查看可用角色及其权限。
* **创建自定义角色**：定义适合你组织需求的自定义角色。
* **管理权限**：理解并配置权限层级。

在 [Roles and Permissions](../roles_and_permissions.md) 中了解更多。

### Authentication

为组织设置单点登录认证：

* **SAML 配置**：与你的身份提供商配置基于 SAML 的 SSO。
* **OIDC 配置**：设置 OpenID Connect 认证。
* **JWT 认证**：配置基于 JWT token 的认证。

在 [Authentication Overview](../authentication/overview.md) 中了解更多。

### Service Accounts

管理对 Opik 的编程式访问：

* **创建服务账号**：为自动化系统和 CI/CD 流水线设置账号。
* **管理 API key**：生成、重新生成和撤销 API key。
* **配置工作区访问权限**：定义每个服务账号可以访问哪些工作区。

在 [Service Accounts](service_accounts.md) 中了解更多。

### Opik Usage

跟踪你的组织记录的 Span 数量：

* **用量图表**：查看任意日期范围内每天或每月的 Span 数量。
* **筛选器**：将图表缩小到特定的工作区和项目。
* **Top 10**：查看 Span 用量最高的工作区和项目。
* **导出**：以总计或按工作区和项目明细的形式，将用量下载为 CSV 文件。

在 [Opik Usage](opik_usage.md) 中了解更多。

### Billing

> **注意**
>
> 计费管理在 Opik Cloud 和 Enterprise 套餐中可用。该功能在开源部署中不可用。如有计费相关咨询，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

管理组织的订阅与计费：

* **查看当前套餐**：查看组织的订阅层级与用量。
* **升级套餐**：升级到更高层级以获得更多功能或容量。
* **管理支付方式**：更新信用卡或计费信息。
* **查看发票**：访问历史发票和付款记录。

## 后续步骤

* 在你的组织中[管理工作区](workspaces.md)。
* [邀请用户](users.md)并分配角色。
* 为你的组织[配置 SSO](../authentication/overview.md)。