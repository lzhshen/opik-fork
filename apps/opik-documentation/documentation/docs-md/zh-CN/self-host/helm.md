> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 从 Bitnami Chart 和镜像迁移

> **Important:** 如果你正在使用或考虑 Opik 或 Comet 的企业版，请联系 [Sales@comet.com](mailto:Sales@comet.com) 获取企业版部署文档。

# 从 Bitnami Chart 和镜像迁移

Opik 的 Helm chart 已从 Bitnami chart 和镜像迁移到官方 Docker 镜像和替代 Helm chart。这一迁移带来了更好的兼容性、安全性和可维护性。

## 为什么要从 Bitnami 迁移？

Bitnami 在 2025 年更改了其分发模式：

* **免费的旧公共镜像已弃用**：带版本号的镜像被移到一个不再维护的「legacy」仓库，没有任何安全更新
* **加固镜像现改为订阅制**：访问持续维护的安全镜像需要付费订阅
* **Bitnami chart 与 Bitnami 镜像紧密耦合**：Bitnami chart 无法切换到官方镜像，从而形成对订阅模式的依赖

通过迁移到官方 Docker 镜像和替代 Helm chart，我们确保：

* **持续免费访问**：来自上游项目的官方镜像（例如 `mysql`、`redis`、`zookeeper`、`minio`）仍然可免费获取，并支持完整版本
* **安全更新**：直接获得官方维护者提供的安全补丁和更新
* **生产稳定性**：能够为生产部署固定具体版本
* **长期可持续性**：降低对第三方商业服务的依赖
* **社区标准**：官方镜像遵循行业最佳实践并被广泛采用，更容易找到文档和社区支持

## 升级说明

如果你正在从 **1.9.39** 或更早版本升级 Opik Helm chart，需要启用 chart 迁移：

```yaml wordWrap
chartMigration:
  enabled: true
```

> **警告**
>
> **重要：** 仅在首次包含 Bitnami 迁移的升级中设置 `chartMigration.enabled: true`。迁移成功完成后，请在后续升级中将其改回 `false`。

### 迁移如何工作

该迁移是**无缝**且**保留数据**的：

1. **自动重建资源**：迁移 Job 会自动删除并重建与你安装相关的 StatefulSet 和 Deployment
2. **数据保留**：所有 PersistentVolumeClaim（PVC）都会被保留，确保无数据丢失
3. **零停机**：迁移作为 pre-upgrade hook 执行，新资源会在此之后立即创建

### 数据目录配置

MySQL、MinIO 和 Zookeeper 默认配置为使用 Bitnami 数据路径，以确保迁移无缝进行：

* **MySQL**：使用 `/bitnami/mysql/data` 数据目录
* **MinIO**：使用与 Bitnami 兼容的路径
* **Zookeeper**：使用 `/bitnami/zookeeper/data` 数据目录

> **注意**
>
> 如果你最初在配置中覆盖了默认的 Bitnami 数据路径，请确保 `values.yaml` 与那些自定义路径一致，以便迁移能够访问你现有的数据。

## 有哪些变化

以下组件已迁移为使用官方 Docker 镜像：

* **Zookeeper**：从 `bitnami/zookeeper` 迁移到官方 `zookeeper:3.9.4` 镜像，使用 [CloudPirates Zookeeper](https://github.com/CloudPirates-io/helm-charts/tree/main/charts/zookeeper) chart
* **MySQL**：从 Bitnami MySQL chart 迁移到 [comet-mysql-helm](https://github.com/comet-ml/comet-mysql-helm) chart，使用官方 `mysql:8.4.2` 镜像
* **Redis**：从 Bitnami Redis chart 迁移到 [CloudPirates Redis](https://github.com/CloudPirates-io/helm-charts/tree/main/charts/redis) chart，使用官方 `redis/redis-stack-server:7.2.0-v10` 镜像
* **MinIO**：从 Bitnami MinIO chart 迁移到 [CloudPirates MinIO](https://github.com/CloudPirates-io/helm-charts/tree/main/charts/minio) chart，使用官方 `minio/minio` 镜像

## 迁移带来的好处

* **官方镜像**：使用官方 Docker 镜像可获得更好的安全更新和社区支持
* **配置简化**：降低了 chart 依赖的复杂度
* **更好的兼容性**：提升了与现代 Kubernetes 版本的兼容性
* **持续维护的 chart**：由社区积极维护和更新

## 需要帮助？

如果在迁移过程中遇到问题，请查看[故障排查指南](troubleshooting.md)或联系支持。