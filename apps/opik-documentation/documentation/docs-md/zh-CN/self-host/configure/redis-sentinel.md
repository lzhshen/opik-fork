> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Redis Sentinel

默认情况下，Opik 各后端通过 `REDIS_URL` 直接连接单个 Redis 端点。当你希望后端自动发现活跃的 Redis 主节点，并在 Sentinel 提升某个副本后重新连接时，请启用 Redis Sentinel。Opik 只负责配置客户端；Redis 主节点、副本和 Sentinel 进程需要由你提供并运维。

> **警告**
>
> 请**同时**在 Java 后端和运行 RQ worker 的 Python 后端上配置 Sentinel。仍停留在固定 Redis 地址上的服务在故障转移后会继续向旧主节点写入：这些写入在 Sentinel 将其降级后丢失，之后的写入则以 `READONLY` 失败。

## 前置条件

在启用 Sentinel 模式之前，请确认：

* 一个 Redis 主节点和至少一个副本正在运行且已同步。
* 所有 Sentinel 进程监控同一个主节点集名称。
* Sentinel 通告的 Redis 与 Sentinel 地址可从两个后端访问。
* 整个拓扑中的认证与 TLS 设置保持一致。
* 生产部署至少使用三个处于独立故障域的 Sentinel 进程。典型的三 Sentinel 部署使用 `2` 作为 quorum。

Redis 侧的部署与 quorum 指导见 [Redis Sentinel 文档](https://redis.io/docs/latest/operate/oss_and_stack/management/sentinel/)。

## 配置后端

下面的示例使用：

* `mymaster` 作为 Sentinel 主节点集名称
* `sentinel-1:26379` 作为初始 Sentinel 种子
* `sentinel-2:26379` 和 `sentinel-3:26379` 作为额外种子
* `redis-password` 用于 Redis 数据节点认证
* `sentinel-password` 用于 Sentinel 认证
* Redis 数据库 `0`

### Docker Compose

在 `deployment/docker-compose/docker-compose.override.yaml` 中为两个后端添加相同的覆盖配置：

```yaml
x-redis-sentinel: &redis-sentinel
  REDIS_URL: "redis://:redis-password@sentinel-1:26379/0"
  OPIK_REDIS_SENTINEL_ENABLED: "true"
  OPIK_REDIS_SENTINEL_MASTER_NAME: "mymaster"
  OPIK_REDIS_SENTINEL_NODES: "redis://sentinel-2:26379,redis://sentinel-3:26379"
  OPIK_REDIS_SENTINEL_PASSWORD: "sentinel-password"

services:
  backend:
    environment: *redis-sentinel
  python-backend:
    environment: *redis-sentinel
```

在 `deployment/docker-compose` 目录下应用更改：

```bash
docker compose up -d backend python-backend
```

### Kubernetes / Helm

在 Helm values 文件中为两个后端添加相同的环境变量：

```yaml
component:
  backend:
    env:
      REDIS_URL: "redis://:redis-password@sentinel-1:26379/0"
      OPIK_REDIS_SENTINEL_ENABLED: "true"
      OPIK_REDIS_SENTINEL_MASTER_NAME: "mymaster"
      OPIK_REDIS_SENTINEL_NODES: "redis://sentinel-2:26379,redis://sentinel-3:26379"
      OPIK_REDIS_SENTINEL_PASSWORD: "sentinel-password"
  python-backend:
    env:
      REDIS_URL: "redis://:redis-password@sentinel-1:26379/0"
      OPIK_REDIS_SENTINEL_ENABLED: "true"
      OPIK_REDIS_SENTINEL_MASTER_NAME: "mymaster"
      OPIK_REDIS_SENTINEL_NODES: "redis://sentinel-2:26379,redis://sentinel-3:26379"
      OPIK_REDIS_SENTINEL_PASSWORD: "sentinel-password"
```

应用更改：

```bash
helm upgrade opik opik/opik -n opik -f values.yaml
```

## `REDIS_URL` 的解析方式

Sentinel 模式关闭时，`REDIS_URL` 仍是直接的单节点 Redis URL。Sentinel 模式开启时，同一个 URL 按如下方式解析：

| URL 部分                           | 在 Sentinel 模式下的含义                                                                              |
| ---------------------------------- | ----------------------------------------------------------------------------------------------------- |
| Scheme（`redis://` 或 `rediss://`） | Sentinel 拓扑的连接 scheme                                                                            |
| 主机与端口                          | 初始 Sentinel 种子。端口是必需的，因为 Sentinel 可以监听任意端口（常见为 `26379`）                     |
| 用户名与密码                        | Redis 数据节点的凭据，而非 Sentinel 的凭据                                                            |
| Path                               | 在发现的主节点上选择的 Redis 数据库                                                                    |

Sentinel 认证通过 `OPIK_REDIS_SENTINEL_USERNAME` 和 `OPIK_REDIS_SENTINEL_PASSWORD` 独立配置。

对于基于 ACL 的认证，请为数据节点和 Sentinel 使用不同的凭据：

```bash
REDIS_URL="redis://redis-user:redis-password@sentinel-1:26379/0"
OPIK_REDIS_SENTINEL_USERNAME="sentinel-user"
OPIK_REDIS_SENTINEL_PASSWORD="sentinel-password"
```

如果 Sentinel 不要求认证，请省略 Sentinel 用户名与密码变量。

## 配置参考

请以相同的值在 Java 后端和 Python 后端上配置这些环境变量。两者以相同方式读取它们，并且只要启用了 Sentinel，就会在启动时校验它们，遇到无效值即拒绝启动。`OPIK_REDIS_SENTINEL_ENABLED` 设为空值时表示禁用，节点、用户名和密码都视为未设置；其他任何空变量均视为无效。布尔变量请设为 `true` 或 `false`。

| 环境变量                                   |                             默认值 | 描述                                                                                                                                                                                                                                      |
| ------------------------------------------ | ---------------------------------: | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `REDIS_URL`                                | `redis://:opik@localhost:6379/0` | 单节点模式下的直接 Redis URL。在 Sentinel 模式下，其主机与端口标识初始 Sentinel 种子，而其凭据与数据库适用于 Redis 数据节点。                                                                                                             |
| `OPIK_REDIS_SENTINEL_ENABLED`              |                          `false` | 设为 `true` 以启用基于 Sentinel 的主节点发现，或设为 `false` 以保持单节点模式。                                                                                                                                                           |
| `OPIK_REDIS_SENTINEL_MASTER_NAME`          |                            空 | Sentinel 主节点集名称。启用 Sentinel 模式时必需。                                                                                                                                                                                         |
| `OPIK_REDIS_SENTINEL_NODES`                |                            空 | 逗号分隔的额外 Sentinel 种子地址，每个都包含主机、端口，以及与 `REDIS_URL` 相同的 `redis://` 或 `rediss://` scheme。不要内嵌凭据；请使用 Sentinel 用户名与密码变量。                                                                      |
| `OPIK_REDIS_SENTINEL_USERNAME`             |                            空 | 启用 Sentinel ACL 时用于向 Sentinel 节点认证的用户名。                                                                                                                                                                                    |
| `OPIK_REDIS_SENTINEL_PASSWORD`             |                            空 | 用于向 Sentinel 节点认证的密码。                                                                                                                                                                                                          |
| `OPIK_REDIS_SENTINEL_RETRY_ATTEMPTS`       |                              `3` | 拓扑变更期间失败命令的重试次数，介于 `0` 与 `20` 之间。                                                                                                                                                                                    |
| `OPIK_REDIS_SENTINEL_RETRY_BACKOFF_BASE`   |                          `500ms` | 全抖动退避的基数：每次重试等待一个随机时长，上限为 `min(base × 2^attempt, cap)`。                                                                                                                                                        |
| `OPIK_REDIS_SENTINEL_RETRY_BACKOFF_CAP`    |                             `2s` | 重试之间的最长等待时间。必须不小于基数。请让总重试时间长于你的 Sentinel 提升时间，即 `down-after-milliseconds` 加选举时间。                                                                                                             |
| `OPIK_REDIS_SENTINEL_CHECK_SENTINELS_LIST` |                           `true` | 要求 Sentinel 发现至少报告两个 Sentinel 节点。仅对单 Sentinel 的开发环境设为 `false`。                                                                                                                                                    |
| `OPIK_REDIS_SENTINEL_CONNECT_TIMEOUT`      |                            `10s` | 建立 Redis 或 Sentinel 连接的超时时间。                                                                                                                                                                                                    |
| `OPIK_REDIS_SENTINEL_TIMEOUT`              |                             `5s` | Redis 命令响应的超时时间。                                                                                                                                                                                                                |
| `OPIK_REDIS_SENTINEL_SCAN_INTERVAL`        |                             `2s` | 仅限 Java 后端。Redisson 轮询 Sentinel 以获取拓扑变更的间隔。Python 客户端无需轮询：它在每次新建连接时向 Sentinel 询问主节点，并在旧主节点不再接受写入时重新连接。                                                                        |

时长值接受 `500ms`、`5s` 和 `1m` 等形式。超时与扫描间隔必须在 `100ms` 到 `5m` 之间；退避基数与上限在 `1ms` 到 `5m` 之间。

> **信息**
>
> Sentinel 模式不能与 AWS IAM 认证（`redis.awsIamAuth`）配合使用。适用 IAM 认证的 ElastiCache 和 MemoryDB 不提供 Sentinel；请以单节点模式将 `REDIS_URL` 指向它们的主端点。

## TLS

当 Sentinel 拓扑要求 TLS 时，请在 `REDIS_URL` 以及 `OPIK_REDIS_SENTINEL_NODES` 中的每个地址使用 `rediss://` scheme。

Opik 不为 Sentinel 与 Redis 数据节点提供各自独立的连接 scheme，因此本配置不支持将明文 Sentinel 连接与 TLS 数据节点连接混用（或反之）的拓扑。

对于 TLS 部署，请确保 Sentinel 通告的主机名或地址：

* 可从两个后端访问
* 与 Redis 服务端证书中的 subject alternative names 匹配

## 生产环境建议

* 生产环境保持 `OPIK_REDIS_SENTINEL_CHECK_SENTINELS_LIST=true`。
* 通过 `OPIK_REDIS_SENTINEL_NODES` 提供多个种子地址，使后端启动不依赖单个 Sentinel 的可达性。
* 将 Sentinel 进程放置在独立的故障域中。
* 在测试故障转移之前，确保副本已同步并有资格被提升。
* 将 Redis 与 Sentinel 凭据存放在部署所用密钥管理器中，而不是直接写入提交的 values 或 Compose 文件。
* 请记住 Redis 复制是异步的。Sentinel 提升了可用性，但并不保证每个已确认的写入都能在每次故障后存活。

## 验证配置

### 在启动时确认 Sentinel 模式

检查 Java 后端日志：

```text
Built redis config with address 'redis://sentinel-1:26379', database '0', sentinel 'true'
```

#### Docker Compose

```bash
docker compose logs backend | grep "Built redis config"
```

#### Kubernetes / Helm

```bash
kubectl logs -n opik deployment/opik-backend \
  | grep "Built redis config"
```

如果日志报告 `sentinel 'false'`，说明 Java 后端进程未启用 Sentinel 模式。

Python 后端在启动时会记录 `Redis: using Sentinel master 'mymaster' through 3 sentinels, database 0`。

### 检查 Redis 健康状态

在部署内部或通过端口转发查询后端健康端点：

#### Docker Compose

```bash
docker compose exec backend \
  curl -fsS "http://localhost:8080/health-check?name=redis"
```

#### Kubernetes / Helm

在一个终端中：

```bash
kubectl port-forward -n opik deployment/opik-backend 8080:8080
```

在另一个终端中：

```bash
curl -i "http://localhost:8080/health-check?name=redis"
```

健康的 Redis 拓扑返回 HTTP `200`。

> **信息**
>
> Redis 健康检查会对当前通过 Sentinel 发现的主节点执行 ping，该节点是唯一承载 Opik 流量的节点。丢失副本或 Sentinel 不会使后端变为未就绪；在 Sentinel 提升新主节点期间，该检查可能短暂报告不健康。

### 验证故障转移

> **警告**
>
> 仅在开发或预发布环境中执行此流程。触发故障转移会改变可写的 Redis 节点，并可能中断进行中的请求。

执行此检查时请保持两个 Opik 后端持续运行。

以下命令使用 `OPIK_REDIS_SENTINEL_USERNAME` 和 `OPIK_REDIS_SENTINEL_PASSWORD`。请在运行 `redis-cli` 的 shell 中设置这些变量。若用户名未设置，命令将以 Redis 的 `default` ACL 用户认证。

#### 确认当前主节点

```bash
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 \
  SENTINEL GET-MASTER-ADDR-BY-NAME mymaster
```

#### 触发受控故障转移

或者按你的 Redis 运维流程停止当前主节点：

```bash
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 \
  SENTINEL FAILOVER mymaster
```

#### 等待提升完成

重复第一步，直到 `SENTINEL GET-MASTER-ADDR-BY-NAME` 报告被提升的副本。

#### 检查 Opik 仍然正常

不要重启任一后端，重复一次使用 Redis 的常规 Opik 操作并确认其成功，并确认两个后端进程在整个故障转移期间都保持运行。

在 Sentinel 提升副本、Redisson 重新连接期间，请求可能短暂失败或超时。请调整重试与超时设置，使其与你的 Sentinel 故障检测和故障转移时序相匹配。

## 故障排查

| 症状                                                                                | 可能原因                                                                                          | 解决办法                                                                                                                                   |
| ----------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| `Master node is undefined` 或 `GET-MASTER-ADDR-BY-NAME` 不返回地址                  | 配置的主节点名称与 Sentinel 主节点集不匹配                                                        | 运行 `SENTINEL MASTERS`，并将 `OPIK_REDIS_SENTINEL_MASTER_NAME` 设为报告的名称。                                                            |
| 启动时报告少于两个 Sentinel 节点                                                    | Sentinel 发现无法访问足够多的节点                                                                 | 检查网络访问与通告地址。仅在本地单 Sentinel 测试时使用 `OPIK_REDIS_SENTINEL_CHECK_SENTINELS_LIST=false`。                                   |
| Sentinel 认证成功，但 Redis 命令因认证错误失败                                      | Sentinel 凭据也被用作数据节点凭据，或反之                                                          | 将 Redis 数据节点凭据放在 `REDIS_URL` 中，Sentinel 凭据放在专用的 Sentinel 变量中。                                                        |
| TLS 握手或主机名验证失败                                                            | URL scheme 不正确，或 Sentinel 通告的地址与证书不匹配                                              | 使用正确的 `redis://` 或 `rediss://` scheme，并配置可路由且证书有效的通告主机名。                                                          |
| Sentinel 报告了新主节点，但 Opik 无法重新连接                                       | 被提升节点通告的地址无法从 Java 后端访问                                                          | 修正 Redis 与 Sentinel 的 announce 设置、DNS、防火墙规则或网络路由。                                                                       |
| Python 后端或 RQ worker 在故障转移后以 `READONLY` 失败                              | Python 后端仍在使用固定的 Redis 地址                                                              | 在 Python 后端上设置与 Java 后端相同的 `REDIS_URL` 和 `OPIK_REDIS_SENTINEL_*` 变量。                                                       |

有用的 Sentinel 诊断命令：

```bash
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 SENTINEL MASTERS
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 SENTINEL SENTINELS mymaster
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 SENTINEL REPLICAS mymaster
REDISCLI_AUTH="$OPIK_REDIS_SENTINEL_PASSWORD" redis-cli \
  --user "${OPIK_REDIS_SENTINEL_USERNAME:-default}" \
  -h sentinel-1 -p 26379 SENTINEL CKQUORUM mymaster
```