> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 角色与权限

Opik 使用基于角色的访问控制（RBAC）系统，让你定义用户在工作区内可以执行的操作。本指南说明角色与权限的工作方式、可用的默认角色，以及如何创建自定义角色。

## 组织角色与工作区角色

Opik 有两级协同工作的角色：

| 层级                  | 用途                                      | 范围               | 示例                        |
| ---------------------- | -------------------------------------------- | ------------------- | ------------------------------- |
| **Organization roles** | 控制对组织范围功能的访问 | 整个组织 | Admin、Member、View-Only Member |
| **Workspace roles**    | 控制用户在工作区内可以执行的操作 | 单个工作区    | Manage、Write、Annotate、Read   |

用户的有效访问权限由**组织角色**和**工作区角色**共同决定：

* 组织角色设定用户在全部工作区中可拥有的最高访问级别（例如，View-Only Member 在整个组织范围内被限制为只读访问）。
* 工作区角色决定用户在其所属的每个工作区内可以执行的操作，以组织角色设定的上限为准。

## 组织角色

组织中的每个用户都恰好拥有一个组织角色：

| 角色                 | 说明                                                                                                            |
| -------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| **Admin**            | 对 [Admin Dashboard](admin-dashboard/overview.md) 以及组织内所有工作区拥有完全访问权限。 |
| **Member**           | 对加入的任何工作区拥有完全访问权限。无权访问 Admin Dashboard。                             |
| **View-Only Member** | 对加入的工作区拥有只读访问权限。在任何工作区中都不能被授予写入权限。                |

新用户默认被分配 **Member** 角色。组织管理员可以在 Admin Dashboard 的 [Users](admin-dashboard/users.md) 页面更改用户的角色。

## 工作区角色

工作区角色控制用户在特定工作区内可以执行的操作。用户可以在不同工作区中拥有不同角色。

### 默认角色

这些角色在所有 Opik 组织中均可用，并作为自定义角色的基础：

| 角色         | 说明                                                      |
| ------------ | ---------------------------------------------------------------- |
| **Manage**   | 完全管理权限。管理成员、设置和所有资源。  |
| **Write**    | 读写权限。创建项目、记录 Trace、运行实验。 |
| **Annotate** | 标注权限。查看数据并添加标注/反馈。       |
| **Read**     | 只读权限。查看所有数据但不能进行更改。         |

### 各角色的权限

下表展示每个角色的默认权限。自定义角色可以以不同方式组合这些权限。

| 分组                    | 权限                          | Manage | Write | Annotate | Read |
| ------------------------ | ----------------------------------- | ------ | ----- | -------- | ---- |
| Workspace administration | 管理用户和角色              | 是    | 否    | 否       | 否   |
| Workspace administration | 邀请用户加入工作区           | 是    | 是   | 否       | 否   |
| Workspace administration | 配置工作区偏好设置     | 是    | 否    | 否       | 否   |
| Workspace administration | 配置 AI 提供商              | 是    | 是   | 否       | 否   |
| Experiment management    | 管理项目可见性           | 是    | 否    | 否       | 否   |
| Experiment management    | 管理模型注册表           | 是    | 否    | 否       | 否   |
| Opik observability       | 创建 Opik 项目                | 是    | 是   | 否       | 否   |
| Opik observability       | 删除 Opik 项目                | 是    | 是   | 否       | 否   |
| Opik observability       | 查看 Trace 和日志                | 是    | 是   | 是      | 是  |
| Opik observability       | 查看未匿名化的数据              | 是    | 是   | 是      | 是  |
| Opik observability       | 记录 Trace、Span 和线程      | 是    | 是   | 否       | 否   |
| Opik observability       | 标注 Trace、Span 和线程 | 是    | 是   | 是      | 否   |
| Opik observability       | 删除 Trace、Span 和线程   | 是    | 是   | 否       | 否   |
| Opik observability       | 查看仪表盘                     | 是    | 是   | 否       | 是  |
| Opik observability       | 创建仪表盘                   | 是    | 是   | 否       | 否   |
| Opik observability       | 编辑仪表盘                     | 是    | 是   | 否       | 否   |
| Opik observability       | 删除仪表盘                   | 是    | 是   | 否       | 否   |
| Opik development         | 查看提示词                        | 是    | 是   | 否       | 是  |
| Opik development         | 创建提示词                      | 是    | 是   | 否       | 否   |
| Opik development         | 编辑提示词                        | 是    | 是   | 否       | 否   |
| Opik development         | 删除提示词                      | 是    | 是   | 否       | 否   |
| Opik development         | 使用智能体 Playground            | 是    | 是   | 否       | 是  |
| Opik development         | 使用提示词 Playground           | 是    | 是   | 否       | 否   |
| Opik development         | 查看优化运行              | 是    | 是   | 否       | 是  |
| Opik development         | 使用优化 Studio         | 是    | 是   | 否       | 否   |
| Opik development         | 删除优化运行            | 是    | 是   | 否       | 否   |
| Opik evaluation          | 查看数据集和测试套件       | 是    | 是   | 否       | 是  |
| Opik evaluation          | 创建数据集和测试套件     | 是    | 是   | 否       | 否   |
| Opik evaluation          | 编辑数据集和测试套件       | 是    | 是   | 否       | 否   |
| Opik evaluation          | 删除数据集和测试套件     | 是    | 是   | 否       | 否   |
| Opik evaluation          | 查看实验                    | 是    | 是   | 否       | 是  |
| Opik evaluation          | 创建实验                  | 是    | 是   | 否       | 否   |
| Opik evaluation          | 查看标注队列              | 是    | 是   | 是      | 是  |
| Opik evaluation          | 创建标注队列            | 是    | 是   | 否       | 否   |
| Opik evaluation          | 标注队列中的条目            | 是    | 是   | 是      | 是  |
| Opik evaluation          | 编辑标注队列              | 是    | 是   | 否       | 否   |
| Opik evaluation          | 导出标注队列结果     | 是    | 是   | 是      | 是  |
| Opik evaluation          | 删除标注队列            | 是    | 是   | 否       | 否   |
| Opik production          | 查看在线评估规则        | 是    | 是   | 否       | 是  |
| Opik production          | 管理在线评估规则      | 是    | 是   | 否       | 否   |
| Opik production          | 查看告警                         | 是    | 是   | 否       | 是  |
| Opik production          | 管理告警                       | 是    | 是   | 否       | 否   |

> **注意**
>
> **View unanonymized data**（在自定义角色编辑器中显示为 **Original data view**，
> 位于 **Opik Traces** 下）仅在启用 [数据匿名化](data_anonymization.md)
> 时生效。没有该权限的用户会看到敏感值被替换为 `[EMAIL]` 之类的令牌。
> 数据匿名化处于预览阶段；请联系你的 Comet 客户团队以启用该功能。

### 自定义角色

> **注意**
>
> 自定义角色在 Enterprise 套餐中可用。[联系我们](https://www.comet.com/site/about-us/contact-us/) 以启用此功能。

创建自定义角色：

1. 前往 **Admin Dashboard** > **Roles & permissions**。
2. 点击 **Create custom role**。
3. 选择一个 **Base role**（Write、Annotate 或 Read）作为起点，然后添加或排除权限。

完整示例见 [设置数据匿名化](data_anonymization.md#设置数据匿名化)。

## 分配角色

角色可以在不同位置更新，具体取决于角色类型：

* **组织角色**可由组织管理员在 **Admin Dashboard** > **[Users](admin-dashboard/users.md)** 中更新。
* **工作区角色**可由任何拥有 Manage 工作区角色的用户在 **Configuration** > **[Members](workspace-settings/workspace_members.md)** 中更新。

## 后续步骤

* 通过角色映射 [配置身份认证](authentication/overview.md)。
* [管理用户](admin-dashboard/users.md) 并分配角色。
* 创建具有适当工作区访问权限的 [服务账号](admin-dashboard/service_accounts.md)。