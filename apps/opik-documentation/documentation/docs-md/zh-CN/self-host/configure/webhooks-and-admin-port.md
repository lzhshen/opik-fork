> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Webhook 目标与管理端口

## Webhook 目标

告警由后端发送 webhook，因此 webhook URL 决定了后端向何处发起请求。有两个设置控制接受哪些 URL：

| 变量                         | 默认值             | 取值                                                                                                                         |
| ---------------------------- | ------------------ | ---------------------------------------------------------------------------------------------------------------------------- |
| `WEBHOOK_DESTINATION_GUARD`  | `strict`           | `strict` 拒绝解析到回环、链路本地、私有或无法解析地址的 webhook URL；`relaxed` 则允许这些地址                              |
| `WEBHOOK_DESTINATION_SCHEME` | `plaintext_or_tls` | `plaintext_or_tls` 允许 `http` 和 `https`；`https_only` 仅允许 `https`。仅在 `strict` 模式下检查                                 |

所有启动路径的默认值都是 `strict`，因此 webhook URL 无法访问你的内部网络。如果 webhook 指向内部服务（例如位于私有网络中的聊天或事件响应工具），请设置为 `relaxed`：

```yaml
# Helm values
component:
  backend:
    env:
      WEBHOOK_DESTINATION_GUARD: "relaxed"
```

对于 Docker Compose，在启动前导出该变量：`WEBHOOK_DESTINATION_GUARD=relaxed ./opik.sh`。

取值不区分大小写，任何其他值都会导致后端在启动时停止。

## 管理端口

除应用端口（`8080`）外，后端还在 `SERVER_ADMIN_PORT`（默认 `8081`）上运行 Dropwizard 的管理服务器。它提供运维任务（日志级别、垃圾回收）、`/healthcheck`、`/metrics`、`/threads` 和 `/ping`。Helm chart 的探针通过应用端口上的 `/health-check` 进行探测，其 Service 不会暴露管理端口。

| 变量                   | 默认值  | 取值                                                                                                  |
| ---------------------- | ------- | ----------------------------------------------------------------------------------------------------- |
| `SERVER_ADMIN_ENABLED` | `true`  | `false` 不启动管理连接器，因此任何接口上的管理端口都不会有监听                                            |

设置 `SERVER_ADMIN_ENABLED=false` 后，上述管理端点将不可用，包括通过 `kubectl port-forward` 访问；在排查需要这些端点的问题时（例如 [Troubleshooting](../troubleshooting.md) 中描述的健康检查消息），请将其改回 `true`。