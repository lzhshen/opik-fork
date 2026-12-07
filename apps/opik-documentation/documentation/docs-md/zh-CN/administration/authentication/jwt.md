> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# JWT 认证

JWT（JSON Web Token）认证允许使用外部签发的令牌对 Opik 进行程序化访问。它非常适合服务间认证、自定义认证流程以及与现有基于 JWT 的系统集成。

> **注意**
>
> JWT 认证仅在 Enterprise 计划中可用。此功能在开源部署中不可用。如果希望为你的 Opik 部署启用此功能，请[联系我们](https://www.comet.com/site/about-us/contact-us/)。

## 何时使用 JWT 认证

JWT 认证最适合以下场景：

* 需要访问 Opik API 的**后端服务**
* 运行自动化实验的 **CI/CD 流水线**
* 已具备 JWT 基础设施的**自定义应用**
* 无需用户交互的**服务间**通信

对于需要交互式登录的人类用户，请考虑改用 [SAML](saml.md) 或 [OIDC](oidc.md) SSO。

## 前置条件

在配置 JWT 认证之前，你需要：

* 对 Opik 的**组织管理员访问权限**
* 为你的组织启用的 **Enterprise 计划**
* 能够签发已签名令牌的 **JWT 基础设施**
* 用于令牌验证的 **JWKS 端点**（推荐）或公钥

## JWT 认证的工作原理

```
┌──────────────┐      ┌──────────────┐      ┌──────────────┐
│   Service/   │      │    Opik      │      │    JWKS      │
│   Client     │      │    API       │      │   Endpoint   │
└──────┬───────┘      └──────┬───────┘      └──────┬───────┘
       │                     │                     │
       │  1. Request with    │                     │
       │     JWT in header   │                     │
       │────────────────────>│                     │
       │                     │  2. Fetch keys      │
       │                     │     (cached)        │
       │                     │────────────────────>│
       │                     │<────────────────────│
       │                     │                     │
       │                     │  3. Verify JWT      │
       │                     │     signature       │
       │                     │                     │
       │                     │  4. Validate claims │
       │                     │     (iss, aud, sub) │
       │                     │                     │
       │  5. API response    │                     │
       │<────────────────────│                     │
```

1. 客户端在 `Authorization` 头中携带 JWT 发送 API 请求。
2. Opik 从你的 JWKS 端点获取公钥（为提升性能而缓存）。
3. Opik 使用相应的密钥验证 JWT 签名。
4. Opik 验证声明（签发者、受众、主体）。
5. 若验证通过，请求将以映射用户身份被处理。

## 配置选项

JWT 认证可通过以下任一方式配置：

| 选项                  | 描述                     | 使用场景           |
| --------------------- | ------------------------ | ------------------ |
| **JWKS URI**          | 动态获取公钥的 URL       | 推荐用于大多数部署 |
| **静态公钥**          | 用于验证的固定公钥       | 仅限本地部署       |

> **注意**
>
> 你必须配置 **JWKS URI** **或** 静态公钥其中之一，但不能同时配置两者。

## 配置 JWT 认证

### 第 1 步：前往 SSO 设置

1. 转到 **管理仪表盘** > **SSO 配置**。
2. 选择 **JWT 认证**（可能位于高级选项下）。

### 第 2 步：选择密钥验证方式

#### JWKS URI（推荐）

### 使用 JWKS URI

JWKS（JSON Web Key Set）是推荐的方式，因为它：

* 支持自动密钥轮换
* 允许多个密钥以实现无缝轮换
* 遵循行业最佳实践

**配置：**

| 字段         | 描述                | 示例                                             |
| ------------ | ------------------- | ------------------------------------------------ |
| **JWKS URI** | 你的 JWKS 端点 URL  | `https://auth.company.com/.well-known/jwks.json` |

**要求：**

* 该端点必须可公开访问（或可从 Opik 的服务器访问）。
* 必须返回有效的 JWKS JSON 格式。
* 必须在各组织间唯一（两个组织不能共享同一个 JWKS URI）。
* 应支持 HTTPS。

**示例 JWKS 响应：**

```json wordWrap
{
  "keys": [
    {
      "kty": "RSA",
      "kid": "key-1",
      "use": "sig",
      "n": "0vx7agoebGcQ...",
      "e": "AQAB"
    }
  ]
}
```

#### 静态公钥（仅限本地部署）

### 使用静态公钥

> **注意**
>
> **仅限本地部署**：静态公钥配置仅适用于本地部署。云部署必须使用 JWKS URI。

静态公钥配置更简单，但需要手动轮换密钥：

| 字段                  | 描述               | 示例                            |
| --------------------- | ------------------ | ------------------------------- |
| **静态公钥**          | PEM 编码的公钥     | `-----BEGIN PUBLIC KEY-----...` |

**格式：**

公钥必须为 PEM 格式：

```
-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...
-----END PUBLIC KEY-----
```

> **警告**
>
> **密钥轮换**：使用静态密钥时，轮换密钥必须在配置中手动更新。请规划轮换流程，以避免服务中断。

### 第 3 步：配置主体映射

主体映射决定 Opik 如何从 JWT 声明中识别用户：

| 字段                     | 描述                       | 选项                   |
| ------------------------ | -------------------------- | ---------------------- |
| **主体映射类型**         | 如何解释主体声明           | `EMAIL` 或 `USER_NAME` |
| **主体声明名称**         | 哪个声明包含主体           | 默认：`sub`            |

**主体映射类型：**

| 类型        | 描述             | 示例声明值          |
| ----------- | ---------------- | ------------------- |
| `EMAIL`     | 主体是电子邮件地址 | `user@company.com`  |
| `USER_NAME` | 主体是用户名       | `jsmith`            |

> **提示**
>
> 当你的 JWT 令牌在主体声明中包含电子邮件地址时，请使用 `EMAIL` 映射。这是最常见的配置。

**自定义声明名称：**

默认情况下，Opik 读取 `sub`（主体）声明。如果你的令牌使用不同的声明：

```json wordWrap
{
  "sub": "12345",
  "email": "user@company.com",
  "preferred_username": "jsmith"
}
```

将 **主体声明名称** 设置为 `email` 或 `preferred_username` 以改用这些声明。

### 第 4 步：配置可选限制

#### 允许的签发者

限制接受哪些令牌签发者：

| 字段             | 描述                        |
| ---------------- | --------------------------- |
| **允许的签发者** | 可接受的 `iss` 声明值列表   |

**示例：**

```
https://auth.company.com
https://auth.partner.com
```

如果已配置，签发者不在此列表中的令牌将被拒绝。

#### 允许的受众

限制接受哪些受众：

| 字段             | 描述                        |
| ---------------- | --------------------------- |
| **允许的受众**   | 可接受的 `aud` 声明值列表   |

**示例：**

```
opik-api
https://api.opik.com
```

如果已配置，没有匹配受众声明的令牌将被拒绝。

> **提示**
>
> **安全最佳实践**：同时配置允许的签发者和受众，以确保只有明确预期的令牌才能访问你的组织。

## JWT 令牌要求

### 必需的声明

你的 JWT 令牌必须包含：

| 声明              | 描述                   | 示例               |
| ----------------- | ---------------------- | ------------------ |
| `sub`（或自定义） | 标识用户的主体         | `user@company.com` |
| `iat`             | 签发时间戳             | `1704067200`       |
| `exp`             | 过期时间戳             | `1704070800`       |

### 推荐的声明

| 声明  | 描述       | 示例                       |
| ----- | ---------- | -------------------------- |
| `iss` | 令牌签发者 | `https://auth.company.com` |
| `aud` | 预期受众   | `opik-api`                 |

### 必需的头部

使用包含多个密钥的 JWKS 时：

| 头部  | 描述                 | 示例    |
| ----- | -------------------- | ------- |
| `kid` | 匹配 JWKS 密钥的密钥 ID | `key-1` |
| `alg` | 算法（必须匹配密钥） | `RS256` |

> **警告**
>
> **多租户要求**：如果你的 JWKS 端点包含多个密钥，JWT **必须包含 `kid`（密钥 ID）** 头部，以指明验证时应使用哪个密钥。缺少 `kid` 头部可能导致认证失败。

## 使用 JWT 认证

### API 请求

在 `Authorization` 头中包含 JWT：

```bash wordWrap
curl -X GET "https://api.opik.com/v1/projects" \
  -H "Authorization: Bearer <your-jwt-token>"
```

### SDK 配置

配置 Opik SDK 使用 JWT 认证：

#### Python

```python wordWrap
import opik

# Configure with JWT token
client = opik.Opik(
    api_key="<your-jwt-token>",
    workspace="your-workspace"
)
```

#### TypeScript

```typescript wordWrap
import { Opik } from 'opik';

const client = new Opik({
  apiKey: '<your-jwt-token>',
  workspace: 'your-workspace'
});
```

## 密钥缓存与性能

### JWKS 缓存

Opik 会缓存 JWKS 响应以提升性能：

* **缓存时长**：密钥会被缓存并定期刷新。
* **自动刷新**：在缓存过期或遇到新的 `kid` 时获取密钥。
* **回退**：如果 JWKS 端点临时不可用，则使用已缓存的密钥。

### 配置选项（本地部署）

本地部署可以配置缓存行为：

| 环境变量                    | 描述                     | 默认值           |
| --------------------------- | ------------------------ | ---------------- |
| `JWKS_CACHE_UPDATE_SECONDS` | 刷新缓存的频率           | 300（5 分钟）    |
| `JWKS_FETCH_TIMEOUT_MS`     | JWKS 获取请求的超时时间  | 5000（5 秒）     |

## 故障排查

### 常见问题

| 问题                       | 可能原因                  | 解决方案                                     |
| -------------------------- | ------------------------- | -------------------------------------------- |
| "Invalid token signature"  | 密钥不匹配                | 验证 JWKS 端点返回正确的密钥                 |
| "Token expired"            | `exp` 声明已过期          | 签发具有合适过期时间的令牌                   |
| "Unknown key ID"           | `kid` 不在 JWKS 中        | 确保令牌的 `kid` 与 JWKS 中的某个密钥匹配    |
| "Invalid issuer"           | `iss` 不在允许列表中      | 将签发者加入允许列表或移除限制               |
| "Invalid audience"         | `aud` 不在允许列表中      | 将受众加入允许列表或移除限制                 |
| "User not found"           | 主体未映射到用户          | 验证主体声明包含有效的电子邮件/用户名        |

### 调试 JWT 令牌

解码并检查你的 JWT 令牌（请勿用于包含机密的生产令牌）：

```bash wordWrap
# Decode JWT header and payload (without verification)
echo "<your-jwt>" | cut -d'.' -f1 | base64 -d 2>/dev/null | jq .
echo "<your-jwt>" | cut -d'.' -f2 | base64 -d 2>/dev/null | jq .
```

或者使用 [jwt.io](https://jwt.io) 检查令牌内容。

### 验证 JWKS 端点

测试你的 JWKS 端点是否可访问并返回有效 JSON：

```bash wordWrap
curl -s "https://auth.company.com/.well-known/jwks.json" | jq .
```

验证以下内容：

* 端点返回 HTTP 200。
* 响应是包含 `keys` 数组的有效 JSON。
* 密钥包含 `kid`、`kty` 以及算法相关字段。

### 令牌生成检查清单

在集成之前，请检查你的令牌：

1. **签名**：令牌使用你 JWKS 中的某个密钥签名。
2. **头部**：包含与 JWKS 中某个密钥匹配的 `kid`（如果存在多个密钥）。
3. **主体**：在配置的声明中包含用户电子邮件或用户名。
4. **过期时间**：`exp` 声明位于未来。
5. **签发者**：匹配允许的签发者（如果已配置）。
6. **受众**：匹配允许的受众（如果已配置）。

## 安全最佳实践

### 令牌生命周期

* **短期过期**：使用有效期短的令牌（例如 1 小时）。
* **刷新令牌**：为长时间运行的进程实现令牌刷新。
* **撤销**：制定密钥泄露时的轮换流程。

### 密钥管理

* **密钥轮换**：定期轮换密钥（例如每 90 天）。
* **多密钥**：在轮换期间于 JWKS 中维护多个密钥。
* **安全存储**：保护用于签名的私钥。

### 访问限制

* **限制签发者**：配置允许的签发者，防止来自未授权来源的令牌。
* **限制受众**：配置允许的受众，确保令牌是发给 Opik 的。
* **监控使用**：检查认证日志中的异常。

## 后续步骤

* [配置 SAML](saml.md) 以实现交互式用户认证。
* [配置 OIDC](oidc.md) 以实现基于 OAuth 的认证。
* [创建服务账号](../admin-dashboard/service_accounts.md) 作为程序化访问的替代方式。