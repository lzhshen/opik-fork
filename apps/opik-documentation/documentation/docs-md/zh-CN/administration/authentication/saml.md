> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# SAML SSO

SAML（Security Assertion Markup Language）SSO 允许你的用户使用组织的身份提供方（IdP）进行身份认证。本指南带你为 Opik 组织配置 SAML SSO。

> **注意**
>
> SAML SSO 在 Enterprise 计划中提供。此功能在开源部署中不可用。如果你希望为 Opik 部署启用此功能，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

## 前置条件

开始之前，请确保你具备：

* 对 Opik 的**组织管理员访问权限**
* 对你身份提供方（Okta、Azure AD、OneLogin 等）的**管理员访问权限**
* 为你的组织启用了 **Enterprise 计划**
* 你希望用于 SSO 的**邮箱域名**（例如 `company.com`）

## 配置概览

设置 SAML SSO 涉及两个主要步骤：

1. **配置你的 IdP**：在你的身份提供方中将 Opik 添加为 SAML 应用。
2. **配置 Opik**：在 Opik 的管理仪表盘中输入 IdP 的 SAML 设置。

## 步骤 1：选择 Opik 的服务提供方（SP）URL

选择相互匹配的服务提供方（SP）URL，并将其同时填入 Opik 和你的身份提供方（IdP）。

1. 在 Opik 中，导航到 **Admin Dashboard** > **Organization** > **Authentication**。
2. 打开 **Enable SSO Authentication** 开关。SP 和 IdP 表单字段仅在启用 SSO 后显示。
3. 将 **SP Entity ID** 和 **SP ACS URL** 都设置为同一个 URL，格式为 `https://<your-app-base-url>/sso/saml/acs/<organization-id>`。你的应用基础 URL 是你用于访问管理仪表盘的源（例如 `https://www.comet.com`）。你的组织 ID 可在管理仪表盘的 URL 中看到。最后一段路径在内部用作将 SAML 响应路由到你组织的键。

> **提示**
>
> 为 **SP Entity ID** 和 **SP ACS URL** 使用相同的值，并在步骤 2 中将同一个值填入你的 IdP。

## 步骤 2：配置你的身份提供方

在你的 IdP 中将 Opik 添加为新的 SAML 应用。具体步骤因提供方而异，但通常你需要：

1. 创建一个新的 SAML 应用。
2. 输入 Opik 的 SP Entity ID 和 ACS URL。
3. 配置属性映射（见下文）。
4. 下载或复制 IdP 元数据（Entity ID、SSO URL、证书）。

### 必需的属性映射

你的 IdP 必须在 SAML 断言中发送以下属性：

| 属性名称       | 说明                           | 是否必需    |
| -------------- | ------------------------------ | ----------- |
| `guid`         | 用户的唯一标识符               | 是          |
| `email`        | 用户的邮箱地址                 | 是          |
| `firstName`    | 用户的名字                     | 推荐        |
| `lastName`     | 用户的姓氏                     | 推荐        |

### 工作区同步属性（可选）

如果你希望基于 IdP 属性自动将用户分配到工作区：

| 属性名称       | 说明                                                  |
| -------------- | ----------------------------------------------------- |
| `workspaces`   | 以逗号分隔的工作区名称列表                            |
| `groups`       | 用户所属的组（可映射到工作区）                        |

> **注意**
>
> 属性名称可能需要在你的 IdP 中配置为自定义属性或声明。具体配置取决于你的身份提供方。

## 步骤 3：配置 Opik

IdP 配置完成后，在 Opik 中输入相应设置：

1. 导航到 **Admin Dashboard** > **Organization** > **Authentication**。
2. 选择 **SAML** 作为 SSO 协议。
3. 输入以下设置：

### 必需的 SAML 设置

| 字段                      | 说明                                          | 示例                                                         |
| ------------------------- | --------------------------------------------- | ------------------------------------------------------------ |
| **Domain**                | SSO 用户的邮箱域名                            | `company.com`                                                |
| **SP Entity ID**          | 你的服务提供方 Entity ID                      | `https://<your-app-base-url>/sso/saml/acs/<organization-id>` |
| **SP ACS URL**            | Assertion Consumer Service URL                | `https://<your-app-base-url>/sso/saml/acs/<organization-id>` |
| **IdP Entity ID**         | 你 IdP 的 Entity ID                           | `https://idp.company.com/...`                                |
| **IdP SSO URL**           | 用户进行身份认证的 URL                        | `https://idp.company.com/sso/saml`                           |
| **IdP X.509 Certificate** | 用于签名验证的公开证书                        | `-----BEGIN CERTIFICATE-----...`                             |

### 可选的 SAML 设置

| 字段                  | 说明                                             | 默认值              |
| --------------------- | ------------------------------------------------ | ------------------- |
| **SP Private Key**    | 用于签名请求的私钥                               | 非必需              |
| **Sync Workspaces**   | 启用自动工作区分配                               | 已禁用              |
| **IdP Debug**         | 启用详细日志以进行故障排查                       | 已禁用              |
| **Default Workspace** | 为没有工作区属性的用户指定工作区                 | 组织默认值          |

## 字段参考

### SP Entity ID

服务提供方 Entity ID 向你的 IdP 唯一标识 Opik。该值应满足：

* 形式为 `https://<your-app-base-url>/sso/saml/acs/<organization-id>` 的 URL，并与 SP ACS URL 设置为相同的值。
* 在 Opik 的 SSO 配置表单和 IdP 的 SAML 应用配置中完全相同地输入。
* 在 Opik 与你的 IdP 之间保持一致（区分大小写）。

### ACS URL（Assertion Consumer Service）

ACS URL 是身份认证成功后 IdP 发送 SAML 断言的目标地址：

* 必须是 HTTPS URL。
* 必须在 Opik 与你的 IdP 配置之间完全一致。
* Opik 在处理断言时会校验该 URL。

### IdP Entity ID

你的身份提供方的唯一标识符。可在你 IdP 的 SAML 元数据或配置中找到：

* **Okta**：在 SAML 设置说明或元数据 XML 中查找。
* **Azure AD**：SAML 配置中的「Identifier (Entity ID)」。
* **OneLogin**：SSO 设置中的「Issuer URL」。

### IdP SSO URL

用户被重定向以进行身份认证的 URL。这是 SAML 身份认证流程的入口：

* 通常以 `/sso/saml` 或类似路径结尾。
* 可在你 IdP 的 SAML 配置或元数据中找到。

### IdP X.509 证书

用于验证 SAML 断言签名的公开证书：

* 必须为 PEM 格式（以 `-----BEGIN CERTIFICATE-----` 开头）。
* 从你 IdP 的 SAML 配置下载。
* 如果你的 IdP 正在轮换密钥，可以提供多个证书。

> **警告**
>
> **证书到期**：SAML 证书会到期。请监控到期日期并在到期前更新，以避免身份认证中断。

## 工作区同步

启用工作区同步以基于 IdP 属性自动将用户分配到工作区。

### 启用工作区同步

1. 在 SSO 配置中启用 **Sync Workspaces**。
2. 配置你的 IdP 以将工作区信息作为 SAML 属性发送。
3. 将该属性映射到 Opik 工作区名称。

### 工作区同步的工作方式

当用户通过 SAML 进行身份认证且启用了工作区同步时：

1. Opik 从 SAML 断言中读取工作区属性。
2. 用户被添加到指定的工作区（不存在则创建）。
3. 用户被从属性中未列出的工作区移除。

> **警告**
>
> **工作区同步覆盖**：启用后，工作区同步会在每次登录时覆盖手动的工作区分配。用户将只能访问由你的 IdP 指定的工作区。

### 工作区的属性格式

工作区属性应包含以逗号分隔的工作区名称列表：

```
engineering,data-science,ml-platform
```

请确保工作区名称完全匹配（区分大小写）。

## 特定 IdP 配置指南

### Okta

### 配置 Okta

1. 在 Okta Admin Console 中，转到 **Applications** > **Create App Integration**。
2. 选择 **SAML 2.0** 并点击 **Next**。
3. 输入应用名称（例如 "Opik"）并点击 **Next**。
4. 配置 SAML 设置：
   * **Single Sign-On URL**：来自 Opik 的 ACS URL
   * **Audience URI (SP Entity ID)**：来自 Opik 的 SP Entity ID
   * **Name ID format**：EmailAddress
   * **Application username**：Email
5. 添加属性语句：
   * `guid` → `user.id`
   * `email` → `user.email`
   * `firstName` → `user.firstName`
   * `lastName` → `user.lastName`
6. 完成向导并分配用户/组。
7. 将 **IdP Issuer**、**Single Sign-On URL** 和 **X.509 Certificate** 复制到 Opik。

#### Azure AD

### 配置 Azure AD

1. 在 Azure Portal 中，转到 **Azure Active Directory** > **Enterprise applications**。
2. 点击 **New application** > **Create your own application**。
3. 选择 **Integrate any other application you don't find in the gallery**。
4. 转到 **Single sign-on** > **SAML**。
5. 编辑 **Basic SAML Configuration**：
   * **Identifier (Entity ID)**：来自 Opik 的 SP Entity ID
   * **Reply URL (ACS URL)**：来自 Opik 的 ACS URL
6. 编辑 **Attributes & Claims**：
   * 确保已配置 `email` 声明
   * 为 `guid`、`firstName`、`lastName` 添加自定义声明
7. 下载 **Certificate (Base64)**。
8. 将 **Azure AD Identifier** 和 **Login URL** 复制到 Opik。

#### OneLogin

### 配置 OneLogin

1. 在 OneLogin Admin 中，转到 **Applications** > **Add App**。
2. 搜索 "SAML Custom Connector (Advanced)" 并添加。
3. 配置该应用：
   * **Audience (EntityID)**：来自 Opik 的 SP Entity ID
   * **ACS URL**：来自 Opik 的 ACS URL
   * **ACS URL Validator**：你的 ACS URL（为 regex 转义）
4. 转到 **Parameters** 并添加：
   * `guid` → User ID
   * `email` → Email
   * `firstName` → First Name
   * `lastName` → Last Name
5. 转到 **SSO** 标签页并复制：
   * **Issuer URL** → IdP Entity ID
   * **SAML 2.0 Endpoint** → IdP SSO URL
   * **X.509 Certificate** → IdP Certificate

## 测试配置

在配置好 Opik 和你的 IdP 之后：

1. **打开无痕/隐私浏览窗口**（以避免使用缓存的会话）。
2. 导航到 Opik 的登录页。
3. 输入使用你已配置域名的邮箱地址。
4. 你应被重定向到你的 IdP 进行身份认证。
5. 身份认证完成后，你应被重定向回 Opik 并已登录。

> **提示**
>
> **调试模式**：如果遇到问题，请在 SSO 配置中启用 **IdP Debug** 以查看详细日志。

## 故障排查

### 常见问题

| 问题                          | 可能原因               | 解决方案                                            |
| ----------------------------- | ---------------------- | --------------------------------------------------- |
| 「Invalid SAML response」     | 证书不匹配             | 验证 IdP 证书是否被正确复制                         |
| 用户未被重定向到 IdP          | 域名未配置             | 检查域名设置是否与用户邮箱匹配                      |
| 「User not found」            | 缺少必需属性           | 验证 `guid` 和 `email` 属性是否已映射               |
| 工作区分配错误                | 属性映射问题           | 检查工作区属性格式与同步设置                        |
| 证书验证错误                  | 证书已过期             | 更新 IdP 证书                                       |

### 故障排查清单

1. **验证域名配置**：确保邮箱域名与你的 SSO 配置匹配。
2. **检查 Entity ID**：SP 和 IdP 的 Entity ID 必须完全一致（区分大小写）。
3. **校验 ACS URL**：ACS URL 在 Opik 与你的 IdP 中必须完全相同。
4. **检查属性映射**：确保你的 IdP 发送了 `guid` 和 `email` 属性。
5. **检查证书格式**：证书应为带头部信息的 PEM 格式。
6. **在启用调试的情况下测试**：启用 IdP Debug 以查看详细错误信息。
7. **检查 IdP 日志**：查看你身份提供方的日志以排查 SAML 错误。

### 获取帮助

如果你仍然遇到问题：

1. 在启用 IdP Debug 的情况下收集调试日志。
2. 捕获 SAML 断言（可从浏览器开发者工具或 IdP 日志中获取）。
3. 将日志和断言提供给 Opik 支持团队以获取协助。

## 后续步骤

* [配置 OIDC](oidc.md) 作为替代的 SSO 方式。
* [设置 JWT 身份认证](jwt.md) 以进行程序化访问。
* [管理用户](../admin-dashboard/users.md)及其工作区分配。