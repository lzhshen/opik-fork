> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 工作区成员

> **注意**
>
> 工作区成员功能在 Opik Cloud 和 Enterprise 套餐中提供。该功能在开源部署中不可用。如果你希望为你的 Opik 部署启用该功能，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

## 概览

工作区成员管理允许工作区所有者查看成员、邀请新用户、移除用户，并分配工作区角色。

## 访问工作区成员

1. 在 Opik 中导航到你的工作区
2. 在左侧边栏点击 **Configuration**
3. 选择 **Members** 标签页

> **注意**
>
> Members 标签页仅对工作区所有者可见。

## 查看工作区成员

成员表格显示：

| Column              | Description                           |
| ------------------- | ------------------------------------- |
| **Name / Username** | The member's display name or username |
| **Email**           | The member's email address            |
| **Joined**          | When the member joined the workspace  |
| **Workspace role**  | The member's role in this workspace   |

## 添加用户

要邀请新用户：

1. 点击右上角的 **Add users** 按钮
2. 按用户名或邮箱地址搜索用户
3. 选择要添加的用户
4. 点击以确认邀请

**添加现有的组织成员：**

* 按用户名搜索，查找已在你的组织中的用户
* 他们会立即被添加到工作区

> **注意**
>
> 用户名搜索只会返回已经是你组织成员的用户。

**通过邮箱邀请：**

* 输入尚未加入组织的某个人的邮箱地址
* 他们会收到一封邮件邀请
* 一旦他们接受并加入组织，就会被添加到工作区

> **提示**
>
> 通过邮箱邀请的用户在接受邀请并创建账户之前，会以其邮箱地址显示。

## 更改成员角色

1. 在表格中找到该成员
2. 在 **Workspace role** 列中点击其当前角色
3. 从下拉列表中选择新角色
4. 更改立即生效

> **警告**
>
> 组织管理员始终对所有工作区拥有完整访问权限，无论其被分配的工作区角色是什么。

关于可用角色与权限的详情，见[角色与权限](../roles_and_permissions.md)。

## 移除成员

要从工作区移除成员：

1. 在表格中找到该成员
2. 点击其所在行的操作菜单（三个点）
3. 选择 **Remove from workspace**
4. 确认移除

> **警告**
>
> 被移除的用户会立即失去访问权限。他们的历史数据（Trace、实验）会保留。你无法将自己从工作区中移除。

## 相关文档

* [角色与权限](../roles_and_permissions.md) - 详细的权限模型与自定义角色
* [用户](../admin-dashboard/users.md) - 组织级用户管理
* [工作区](../admin-dashboard/workspaces.md) - 工作区概念与层级