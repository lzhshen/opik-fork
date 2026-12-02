> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 服务账号

服务账号为自动化系统、CI/CD 流水线和集成提供对 Opik 的编程式访问。与用户账号不同，服务账号使用 API key 进行认证，无需交互式登录。

> **注意**
>
> 服务账号在 Opik Cloud 和 Enterprise 套餐中可用。该功能在开源部署中不可用。如果你想在自己的 Opik 部署中启用该功能，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

## 创建服务账号

1. 前往 [Admin Dashboard](overview.md)
2. 在侧边栏中点击 **Service Accounts**
3. 点击 **Create service account**
4. 输入服务账号的**名称**
5. 可选：选择一个**默认工作区**
6. 可选：选择**授权工作区**以限制访问范围
7. 点击 **Create**

> **提示**
>
> 使用能表明服务账号用途的描述性名称，例如 `ci-pipeline-prod` 或 `monitoring-service`。

## 管理 API key

每个服务账号可以有多个 API key。管理 key 的步骤：

1. 在 Admin Dashboard 中前往 **Service Accounts** 分区
2. 找到该服务账号并点击 **Manage API keys**

在 API key 弹窗中你可以：

* **添加 key**：生成新的 API key
* **复制 key**：将已有 key 复制到剪贴板
* **删除 key**：移除某个 key（立即生效）

> **警告**
>
> API key 仅在创建时显示一次。请立即复制并安全保存。如果丢失了某个 key，你需要生成新的 key。

## 删除服务账号

> **警告**
>
> 删除服务账号会立即撤销其所有 API key。任何使用这些 key 的系统都将停止工作。

1. 在 Admin Dashboard 中前往 **Service Accounts** 分区
2. 找到要删除的服务账号
3. 点击**删除**操作
4. 确认删除

## 使用服务账号 API key

使用服务账号 API key 配置 Opik SDK：

```python wordWrap
import opik

# Using environment variables (recommended)
# export OPIK_API_KEY=your-service-account-api-key
# export OPIK_WORKSPACE=your-workspace
client = opik.Opik()

# Or configure directly
client = opik.Opik(
    api_key="your-service-account-api-key",
    workspace="your-workspace"
)
```

## 相关文档

* [Roles and Permissions](../roles_and_permissions.md) - 工作区角色配置
* [Workspaces](workspaces.md) - 工作区管理