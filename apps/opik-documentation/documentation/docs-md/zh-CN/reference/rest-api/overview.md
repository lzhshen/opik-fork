> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 概览

REST API 既可用于开源平台，也可用于 Opik Cloud。主要区别在于所使用的 URL 与用于认证的请求头。

## 开源版

如果使用开源平台，直接使用 `http://localhost:5173/api/v1/<endpoint_path>`：

```bash wordWrap
curl -X GET 'http://localhost:5173/api/v1/private/projects'
```

## Opik Cloud

如果使用 Opik Cloud 或 Comet 平台的本地部署版本，需要在请求头中指定 Opik API Key 与 Opik Workspace：

```bash wordWrap
curl -X GET 'https://www.comet.com/opik/api/v1/private/projects' \
-H 'Accept: application/json' \
-H 'Comet-Workspace: <your-workspace-name>' \
-H 'authorization: <your-api-key>'
```

> **警告**
>
> 注意 authorization 请求头的值不包含 `Bearer ` 前缀。