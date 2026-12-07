> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 大型 CSV 上传

# 启用大型 CSV 上传

Opik 在创建数据集时接受最大 2GB 的 CSV 文件上传。对于需要处理大型 CSV 文件的自托管部署，请应用以下额外配置。

## 概述

CSV 上传支持：

* **最大 2GB 的 CSV 文件**
* **异步处理** - 文件上传后在后台处理

## 配置步骤

### 1. 增加空闲超时

大型文件上传需要更多传输时间。请增加服务器空闲超时：

```bash wordWrap
SERVER_IDLE_TIMEOUT: 10m
```

默认超时为 1 分钟，对于大型文件上传来说不够。对于最大 2GB 的文件，建议将其设置为 10 分钟。

### 2. 配置 Nginx（Kubernetes/Helm 部署）

如果你使用 Helm chart 部署，请在 `values.yaml` 中添加以下配置：

```yaml wordWrap
component:
  frontend:
    # Increase client body size limit to 2GB
    clientMaxBodySize: "2g"
    
    # Increase proxy timeouts for large file uploads
    upstreamConfig:
      proxy_read_timeout: 600s
      proxy_connect_timeout: 600s
      proxy_send_timeout: 600s
      client_max_body_size: 2g
```

### 3. 确保磁盘空间充足

后端服务在处理上传的 CSV 文件之前会将其临时缓冲到磁盘。请确保你的后端 Pod/容器具备：

* **至少 50GB 的可用磁盘空间**
* **足够的 IOPS** 以支持并发的文件操作

### 4. 可选：调整批处理大小

你可以选择性地配置 CSV 处理的批处理大小：

```bash wordWrap
BATCH_OPERATIONS_CSV_BATCH_SIZE: 1000
```

默认批处理大小为每批 1000 行。请根据以下因素调整：

* 可用内存
* 行的复杂度（列数、数据大小）
* 期望的处理速度

## Docker Compose 部署

对于 Docker Compose 部署，配置略有不同：

### 1. 更新 docker-compose.yml

将环境变量添加到后端服务：

```yaml wordWrap
services:
  backend:
    environment:
      - SERVER_IDLE_TIMEOUT=10m
      - BATCH_OPERATIONS_CSV_BATCH_SIZE=1000
```

### 2. 更新 Nginx 配置

nginx 配置文件已包含本地部署的 2GB 限制。`nginx_default_local.conf` 和 `nginx_local_be_local.conf` 无需额外修改。

## Kubernetes/Helm 部署示例

以下是 Helm chart 部署的完整示例：

```yaml wordWrap
# values.yaml
component:
  backend:
    env:
      SERVER_IDLE_TIMEOUT: "10m"
      BATCH_OPERATIONS_CSV_BATCH_SIZE: "1000"
    
    # Ensure adequate disk space
    persistence:
      enabled: true
      size: 100Gi  # Adjust based on your needs
  
  frontend:
    clientMaxBodySize: "2g"
    
    upstreamConfig:
      proxy_read_timeout: 600s
      proxy_connect_timeout: 600s
      proxy_send_timeout: 600s
      client_max_body_size: 2g
```

然后升级你的 Helm release：

```bash wordWrap
helm upgrade opik opik/opik -n opik -f values.yaml
```

## 验证

应用配置后：

1. **重启服务** 以应用更改
2. 先用**小型 CSV**（\< 100MB）**测试**，验证功能正常
3. 上传期间**监控日志**，确保处理正常：

```bash wordWrap
# Kubernetes
kubectl logs -n opik deployment/opik-backend -f | grep CSV

# Docker Compose
docker-compose logs -f backend | grep CSV
```

你应该会看到类似以下的日志消息：

```
CSV upload request for dataset 'xxx' on workspaceId 'xxx'
CSV upload accepted for dataset 'xxx' on workspaceId 'xxx', processing asynchronously
Starting asynchronous CSV processing for dataset 'xxx' on workspaceId 'xxx'
CSV processing completed for dataset 'xxx', total items: 'xxx'
```

## 故障排查

### 上传失败并返回 413 错误

**问题**：HTTP 413 Request Entity Too Large

**解决方案**：确认 nginx 配置在服务器级别（而不只是 location 块中）包含 `client_max_body_size: 2g`。

### 上传成功但处理失败

**问题**：文件上传成功，但条目未出现在数据集中

**解决方案**：

1. 检查后端日志中的处理错误
2. 确认可用磁盘空间充足
3. 检查内存限制 - 大型 CSV 文件处理需要足够的内存

### 超时错误

**问题**：上传在完成前超时

**解决方案**：

1. 进一步增加 `SERVER_IDLE_TIMEOUT`（例如增加到 15m 或 20m）
2. 增加 `upstreamConfig` 中的 nginx 代理超时
3. 检查客户端与服务器之间的网络带宽

### 内存不足错误

**问题**：后端服务在处理过程中崩溃或重启

**解决方案**：

1. 降低 `BATCH_OPERATIONS_CSV_BATCH_SIZE` 以处理更小的批次
2. 增加后端服务的内存限制
3. 处理更小的 CSV 文件，或将大文件拆分为多次上传

## 其他资源

* [Scaling Opik](../scaling.md) - 通用扩展指南
* [Kubernetes Deployment](../kubernetes.md) - Helm chart 文档
* [Troubleshooting](../troubleshooting.md) - 常见问题与解决方案