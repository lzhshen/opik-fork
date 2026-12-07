> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 数据匿名化

> **注意**
>
> 数据匿名化处于**预览**阶段，在 Opik Enterprise 中提供。请联系
> 你的 Comet 客户团队为你的组织启用此功能。

当 Opik 向用户展示 Trace 数据时，数据匿名化会遮蔽敏感值，例如邮箱地址、电话号码或你自己的客户 ID。Opik 完全按日志记录时的原样存储 Trace。每次读取 Trace 数据时，Opik 服务器都会检查读取者的权限：拥有 **Original data view** 权限的用户看到原始值，其他所有用户则看到诸如 `[EMAIL]` 之类的令牌。遮蔽发生在服务器端，因此适用于 Opik UI、REST API 和 SDK。

用它可以让分析师、标注员或外部评审者访问生产 Trace，同时不暴露其中的个人数据。

![数据流：你的应用记录一条 Trace，Opik 存储原始数据，读取时工作区管理员看到邮箱地址，而没有 Original data view 权限的评审者看到 \[EMAIL\]](../../_assets/images/9ef351d7e3af-data_anonymization_flow.svg)

> **警告**
>
> 所有默认工作区角色（Manage、Write、Annotate 和 Read）都包含
> **Original data view** 权限。启用匿名化后，在你分配一个排除该权限的
> [自定义角色](#设置数据匿名化)之前，不会有任何数据被遮蔽。组织管理员可看到原始数据。

## 数据匿名化与 SDK 匿名化器

Opik 有两种保护敏感数据的方式，你可以同时使用。

|                          | 数据匿名化（本页）                               | [SDK 匿名化器](../production/gateway-guardrails/anonymizers.md) |
| ------------------------ | ------------------------------------------------ | ------------------------------------------------------------- |
| **运行位置**             | 在 Opik 服务器上，于读取数据时运行               | 在你的应用中（Python SDK），于数据发送到 Opik 之前            |
| **原始数据**             | 会被存储，并对拥有该权限的用户可见               | 从不发送到 Opik，且无法恢复                                    |
| **谁看到被遮蔽的数据**   | 角色中不包含 Original data view 的用户           | 所有用户                                                      |
| **由谁配置**             | 你的 Comet 客户团队，按部署配置                  | 你的开发者，在代码中配置                                      |
| **可用性**               | Opik Enterprise（预览）                          | Python SDK，适用于任何 Opik 部署                              |

对于绝不允许离开你应用的数据（例如密码或 API 密钥），请使用 SDK 匿名化器。当某些用户必须看到原始数据（例如为了排查客户问题），而其他用户不得看到时，请使用数据匿名化。

## 哪些内容会被遮蔽

你的 Comet 客户团队会为你的部署配置遮蔽规则：常见数据类型的规则（例如邮箱地址和电话号码），以及特定于你组织的格式的规则。对于没有该权限的用户，Opik 会对它返回的文本应用这些规则，包括：

* Trace 与 Span 的输入、输出和元数据，覆盖 JSON 的每一层。
* Trace 与 Span 的名称、标签、评论和反馈分数原因。
* 线程消息、数据集项、实验项和提示词文本。

某些值永远不会被遮蔽：

* ID，包括 Trace、Span 和线程 ID。
* 项目、数据集、提示词和实验的名称。
* Span 的模型和提供方。
* JSON 对象的键。只有值会被遮蔽，因此不要把敏感数据放在键名中，例如 `{"jane.doe@example.com": "..."}`。
* 数字和 true/false 值。只有文本会被遮蔽，因此请将电话号码等敏感值以文本而非数字记录。
* 附件，例如图片和文件。如果无权限用户能访问该工作区，请不要将敏感数据放入附件。

## 设置数据匿名化

> **注意**
>
> 请你的 Comet 客户团队为你的组织启用数据匿名化。

为应当看到被遮蔽数据的用户分配一个排除 **Original data view** 的自定义角色。

### 1. 创建自定义角色

1. 点击右上角的头像并选择 **Admin Dashboard**。
2. 在 **Organization** 下选择 **Roles & permissions**，然后点击 **Create custom role**。
3. 输入**角色名称**（例如 `redacted-viewer`）以及可选的描述。
4. 在 **Base role** 下选择 **Read** 或 **Annotate**。
5. 在 **Customize permissions** 下展开 **Opik Traces**。
6. 清除 **Original data view** 复选框。[权限表](roles_and_permissions.md#各角色的权限)将此权限列为 **View unanonymized data**。标签会变为 **Original data view (excluded)**，并且 **Excluded:** 下方列表旁会出现 **Original data view**。
7. 点击 **Create role**。

![Create custom role 表单：已输入角色名称和描述，选择 Read 作为基础角色，并在 Opik Traces 下清除了 Original data view](../../_assets/images/072c60a9030f-data_anonymization_create_role.gif)

> **警告**
>
> 不要基于 **Write** 创建该角色。没有该权限的用户看到的是被遮蔽
> 的值，因此如果该用户编辑并保存提示词、数据集项或实验，被遮蔽的文本会替换原始文本。

### 2. 为用户分配角色

你可以从管理仪表盘或从工作区分配角色：

* **管理仪表盘**：转到 **Workspaces**，点击工作区的菜单（**⋮**），然后选择 **Manage users**。在 **Workspace role** 列中，为每位用户选择自定义角色。更改会立即保存。
* **工作区**：拥有 **Manage** 角色的用户可以转到 **Configuration** > **[Members](workspace-settings/workspace_members.md)**，并更改每位用户的 **Workspace role**。

![Manage users 对话框中的 Workspace role 列表，显示默认角色和两个自定义角色](../../_assets/images/72078ffeb886-06fd3cee4102e62e24df6886066065f171fb9c7d832d01803e9d812ac7373f34.webp)

角色变更会在几秒内生效。用户无需重新登录。

### 3. 检查结果

组织管理员能看到原始数据，因此请使用非组织管理员的用户进行测试。请该用户打开一条包含与你的某条规则匹配的数据（例如邮箱地址）的 Trace。匹配到的值会在 Trace 的输入、输出和元数据中显示为令牌，例如 `[EMAIL]`。

## 须知

* **规则匹配的是格式，而非语义。** 规则按格式查找值，例如邮箱地址的形状。它们无法可靠地找到姓名、街道地址或其他自由形式的个人数据。
* **规则适用于所有文本。** 一条规则也可能匹配到并非敏感的值。例如，电话号码规则也可能匹配到相同长度的订单号。当你申请自定义规则时，请尽可能精确地描述数据的格式。

## 后续步骤

* 了解[角色与权限](roles_and_permissions.md)如何工作。
* [管理工作区成员](workspace-settings/workspace_members.md)及其角色。
* 使用 [SDK 匿名化器](../production/gateway-guardrails/anonymizers.md)在数据被记录之前进行遮蔽。