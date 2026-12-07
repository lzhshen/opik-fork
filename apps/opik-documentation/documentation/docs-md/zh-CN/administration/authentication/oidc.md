> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OIDC SSO

OpenID Connect（OIDC）是构建在 OAuth 2.0 之上的现代认证协议。本指南将引导你为 Opik 组织配置 OIDC SSO。

> **注意**
>
> OIDC SSO 仅在 Enterprise 计划中可用。此功能在开源部署中不可用。如果希望为你的 Opik 部署启用此功能，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

## 前置条件

在开始之前，请确保你具备：

* 对 Opik 的**组织管理员访问权限**
* 对你的支持 OIDC 的身份提供商的**管理员访问权限**
* 为你的组织启用的 **Enterprise 计划**
* 你想用于 SSO 的**电子邮件域名**（例如 `company.com`）

## OIDC 与 SAML 对比

相比 SAML，OIDC 具有若干优势：

| 特性             | OIDC                  | SAML                  |
| ---------------- | --------------------- | --------------------- |
| 协议             | 基于 REST/JSON        | 基于 XML              |
| 令牌格式         | JWT                   | XML 断言              |
| 设置复杂度       | 更简单                | 更复杂                |
| 移动端/API 友好  | 是                    | 有限                  |
| 工作区同步       | 通过默认工作区        | 通过属性映射          |

在以下情况选择 OIDC：

* 你的 IdP 支持 OIDC（大多数现代 IdP 都支持）
* 你偏好更简单的配置
* 你不需要基于属性的工作区同步

在以下情况选择 [SAML](saml.md)：

* 你需要基于用户属性自动分配工作区
* 你的组织特别要求使用 SAML

## 配置概览

设置 OIDC SSO 包括：

1. 在你的身份提供商中将 **Opik 注册**为 OIDC 应用。
2. 使用你的 IdP 的 OIDC 端点和凭据**配置 Opik**。

## 第 1 步：在 IdP 中注册 Opik

在你的身份提供商中创建新的 OIDC/OAuth 应用：

### 应用设置

| 设置                       | 值                                                              |
| -------------------------- | --------------------------------------------------------------- |
| **应用类型**               | Web 应用                                                        |
| **授权类型**               | 授权码（Authorization Code）                                    |
| **重定向/回调 URL**        | `https://www.comet.com/opik/oauth/callback/<organization-id>`   |

> **提示**
>
> 确切回调 URL 将显示在你的 Opik SSO 配置页面中。请直接从那里复制。

### 必需的 scope

确保你的 OIDC 应用请求以下 scope：

* `openid` - OIDC 必需
* `profile` - 用户资料信息
* `email` - 用户的电子邮件地址

## 第 2 步：收集 IdP 信息

注册应用后，从你的 IdP 收集以下信息：

| 信息                  | 描述                     | 在哪里找到                       |
| --------------------- | ------------------------ | -------------------------------- |
| **Client ID**         | 应用的唯一标识符         | IdP 应用设置                     |
| **Client Secret**     | 用于认证的密钥           | IdP 应用设置                     |
| **Authorization URL** | 授权请求的端点           | IdP 文档或 well-known 端点       |
| **Token URL**         | 用授权码换取令牌的端点   | IdP 文档或 well-known 端点       |
| **User Info URL**     | 获取用户资料的端点       | IdP 文档或 well-known 端点       |

> **提示**
>
> **Well-known 端点**：大多数 OIDC 提供商在 `/.well-known/openid-configuration` 处提供发现文档，其中包含所有端点 URL。

## 第 3 步：配置 Opik

1. 前往 **管理仪表盘** > **SSO 配置**。
2. 选择 **OIDC** 作为 SSO 协议。
3. 输入以下设置：

### 必需的 OIDC 设置

| 字段                  | 描述                       | 示例                                            |
| --------------------- | -------------------------- | ----------------------------------------------- |
| **域名**              | SSO 用户的电子邮件域名     | `company.com`                                   |
| **Client ID**         | 来自 IdP 的应用标识符      | `abc123xyz`                                     |
| **Client Secret**     | 来自 IdP 的密钥            | `secret_...`                                    |
| **Authorization URL** | IdP 的授权端点             | `https://idp.company.com/oauth/authorize`       |
| **Token URL**         | IdP 的令牌端点             | `https://idp.company.com/oauth/token`           |
| **回调 URL**          | Opik 的回调 URL            | `https://www.comet.com/opik/oauth/callback/...` |
| **User Info URL**     | IdP 的用户信息端点         | `https://idp.company.com/oauth/userinfo`        |

### 可选的 OIDC 设置

| 字段                        | 描述                     | 默认值     |
| --------------------------- | ------------------------ | ---------- |
| **默认工作区**              | 新 SSO 用户的工作区      | 组织默认值 |
| **Application Resource ID** | 自定义资源标识符         | 未设置     |

## 字段参考

### Client ID

在向 IdP 注册 Opik 时为其分配的唯一标识符：

* 在注册应用时创建
* 用于授权请求中以标识 Opik
* 应视为公开信息（并非机密）

### Client Secret

用于向 IdP 认证 Opik 的密钥：

* 在注册应用时创建
* 用于用授权码换取令牌
* **必须保密** —— 切勿在客户端代码中暴露

> **警告**
>
> **安全**：客户端密钥属于敏感信息。如果发生泄露，请在 IdP 中重新生成，并更新 Opik 中的配置。

### Authorization URL（Auth Base URL）

将用户重定向以进行认证的端点：

```
https://idp.company.com/oauth/authorize
```

此 URL 接收携带以下参数的授权请求：

* `client_id` - 你应用的客户端 ID
* `redirect_uri` - 回调 URL
* `scope` - 请求的权限
* `response_type` - 对于授权码流程始终为 `code`
* `state` - 用于防止 CSRF 的安全参数

### Token URL（Access Token URL）

Opik 用授权码换取访问令牌的端点：

```
https://idp.company.com/oauth/token
```

Opik 会发送包含以下内容的 POST 请求：

* `grant_type` - 始终为 `authorization_code`
* `code` - 收到的授权码
* `redirect_uri` - 回调 URL
* `client_id` 与 `client_secret` - 用于认证

### 回调 URL

认证后 IdP 将用户重定向到的 URL：

```
https://www.comet.com/opik/oauth/callback/<organization-id>
```

* 必须在你的 IdP 允许的重定向 URI 中注册
* 必须完全匹配（包括末尾斜杠）
* Opik 根据你的组织 ID 生成此 URL

### Protected Resource URL（User Info URL）

Opik 获取用户资料信息的端点：

```
https://idp.company.com/oauth/userinfo
```

Opik 使用访问令牌请求以下内容：

* `sub` - 用户的唯一标识符
* `email` - 用户的电子邮件地址
* `name` - 用户的显示名称

### 默认工作区

当用户首次通过 OIDC 认证时：

* 他们会被加入 SSO 设置中指定的**默认工作区**。
* 如果未指定，则加入组织的默认工作区。
* 首次登录后可手动管理工作区分配。

> **注意**
>
> 与支持工作区同步的 SAML 不同，OIDC 不支持基于用户属性自动分配工作区。用户首次登录时会被加入默认工作区。

## 特定 IdP 配置指南

### Okta

### 配置 Okta

1. 在 Okta 管理控制台中，转到 **Applications** > **Create App Integration**。
2. 选择 **OIDC - OpenID Connect** 和 **Web Application**。
3. 配置设置：
   * **Sign-in redirect URI**：来自 Opik 的回调 URL
   * **Sign-out redirect URI**：`https://www.comet.com/opik`
   * **Controlled access**：按需分配用户/组
4. 记下 **Client ID** 和 **Client Secret**。
5. 在 Okta 的 **OpenID Connect Metadata** 中查找端点，或使用：
   * Authorization：`https://<your-domain>.okta.com/oauth2/v1/authorize`
   * Token：`https://<your-domain>.okta.com/oauth2/v1/token`
   * User Info：`https://<your-domain>.okta.com/oauth2/v1/userinfo`

#### Azure AD (Entra ID)

### 配置 Azure AD

1. 在 Azure 门户中，转到 **Azure Active Directory** > **App registrations**。
2. 点击 **New registration**：
   * **Name**：Opik
   * **Supported account types**：根据你的需求选择
   * **Redirect URI**：Web，来自 Opik 的回调 URL
3. 创建后，记下 **Application (client) ID**。
4. 转到 **Certificates & secrets** > **New client secret** 并记下该值。
5. 使用以下端点（替换 `<tenant-id>`）：
   * Authorization：`https://login.microsoftonline.com/<tenant-id>/oauth2/v2.0/authorize`
   * Token：`https://login.microsoftonline.com/<tenant-id>/oauth2/v2.0/token`
   * User Info：`https://graph.microsoft.com/oidc/userinfo`

#### Google Workspace

### 配置 Google Workspace

1. 转到 [Google Cloud Console](https://console.cloud.google.com/)。
2. 创建或选择一个项目。
3. 转到 **APIs & Services** > **Credentials**。
4. 点击 **Create Credentials** > **OAuth client ID**。
5. 配置：
   * **Application type**：Web application
   * **Authorized redirect URIs**：来自 Opik 的回调 URL
6. 记下 **Client ID** 和 **Client Secret**。
7. 使用以下端点：
   * Authorization：`https://accounts.google.com/o/oauth2/v2/auth`
   * Token：`https://oauth2.googleapis.com/token`
   * User Info：`https://openidconnect.googleapis.com/v1/userinfo`

#### Auth0

### 配置 Auth0

1. 在 Auth0 仪表盘中，转到 **Applications** > **Create Application**。
2. 选择 **Regular Web Applications**。
3. 配置设置：
   * **Allowed Callback URLs**：来自 Opik 的回调 URL
   * **Allowed Logout URLs**：`https://www.comet.com/opik`
4. 记下 **Domain**、**Client ID** 和 **Client Secret**。
5. 使用以下端点（替换 `<your-domain>`）：
   * Authorization：`https://<your-domain>.auth0.com/authorize`
   * Token：`https://<your-domain>.auth0.com/oauth/token`
   * User Info：`https://<your-domain>.auth0.com/userinfo`

## 测试配置

在同时配置好 Opik 和你的 IdP 之后：

1. **打开无痕/隐私浏览窗口**（以避免缓存的会话）。
2. 前往 Opik 的登录页面。
3. 输入使用已配置域名的电子邮件地址。
4. 你应被重定向至你的 IdP 进行认证。
5. 认证完成后，你应被重定向回 Opik 并已登录。

## 故障排查

### 常见问题

| 问题                         | 可能原因            | 解决方案                                          |
| ---------------------------- | ------------------- | ------------------------------------------------- |
| "Invalid redirect URI"       | 回调 URL 不匹配     | 验证 Opik 与 IdP 中的回调 URL 完全一致            |
| "Invalid client"             | 客户端 ID 错误      | 验证客户端 ID 复制正确                            |
| "Invalid client credentials" | 客户端密钥错误      | 验证客户端密钥，必要时重新生成                    |
| "Scope not allowed"          | IdP 范围限制        | 确保允许 `openid`、`profile`、`email` scope       |
| 用户未创建                   | 缺少 email 声明     | 验证 IdP 在用户信息响应中返回 email               |

### 故障排查检查清单

1. **验证客户端凭据**：仔细核对客户端 ID 和密钥。
2. **检查回调 URL**：必须完全匹配（包括协议、末尾斜杠）。
3. **验证端点 URL**：确保所有 URL 正确且可访问。
4. **查看 IdP 日志**：检查身份提供商的日志中的错误。
5. **测试 well-known 端点**：验证 `/.well-known/openid-configuration` 返回有效 JSON。
6. **检查 scope**：确保已配置所需 scope 且被允许。

### 使用浏览器工具调试

使用浏览器开发者工具检查认证流程：

1. 在开始登录前打开 **Network** 标签页。
2. 查找发往你的 IdP 授权端点的请求。
3. 检查回调 URL 中的错误参数。
4. 查看令牌端点的任何错误响应。

## 安全注意事项

### 客户端密钥保护

* 在 Opik 的配置中安全存储客户端密钥。
* 切勿在日志或客户端代码中暴露客户端密钥。
* 根据你的安全策略定期轮换密钥。

### 回调 URL 验证

* 仅配置 Opik 提供的精确回调 URL。
* 除非必要，不要添加额外的重定向 URI。
* 定期检查已注册的重定向 URI。

### 令牌处理

Opik 会安全地处理令牌：

* 访问令牌仅在服务端使用。
* 令牌不会暴露给浏览器。
* 认证后会话会被安全管理。

## 后续步骤

* 如果你需要工作区同步功能，请[配置 SAML](saml.md)。
* 为程序化访问[设置 JWT 认证](jwt.md)。
* [管理用户](../admin-dashboard/users.md)与工作区分配。