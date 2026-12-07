> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 后端

# 为后端贡献代码

本指南将帮助你开始为 Opik 后端贡献代码。

> **提示**
>
> 开始之前，请先阅读我们的通用[贡献概览](../overview.md)以及[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 项目结构

Opik 后端是一个 Java 应用（源码位于 `apps/opik-backend`），构成 Opik 平台的核心。它负责数据摄取、存储、API 请求等。

## 搭建开发环境

我们提供多种开发后端的方式。请选择最符合你工作流的方式：

### 本地进程模式（推荐）

**适合快速开发**

该模式将后端作为本地进程运行，而基础设施与其他服务运行在 Docker 中：

### Linux/Mac

```bash wordWrap
# From repository root - restart everything
scripts/dev-runner.sh --be-only-restart

# Or just start (faster if already built)
scripts/dev-runner.sh --be-only-start
```

### Windows

```powershell wordWrap
# From repository root - restart everything
scripts\dev-runner.ps1 --be-only-restart

# Or just start (faster if already built)
scripts\dev-runner.ps1 --be-only-start
```

后端 API 可通过 `http://localhost:8080` 访问。

**优势：**

* 重建与重启速度快
* 调试方便
* 无需重建 Docker 容器即可快速应用代码改动

**前置条件：**

* Java 开发工具包（JDK）25
* Apache Maven 3.8+

### Docker 模式

**适合端到端测试完整系统**

该模式将所有内容都运行在 Docker 容器中：

### Linux/Mac

```bash wordWrap
# From repository root
./opik.sh --build

# Or start without rebuilding
./opik.sh
```

### Windows

```powershell wordWrap
# From repository root
.\opik.ps1 --build

# Or start without rebuilding
.\opik.ps1
```

后端 API 可通过 `http://localhost:8080` 访问。

**优势：**

* 最接近生产环境
* 无需在本地安装 Java/Maven
* 团队内环境一致

**前置条件：**

* Docker 与 Docker Compose

### 手动搭建

**适合理解构建流程**

手动设置每个组件：

### Linux/Mac

1. **启动基础设施服务：** 后端依赖 Clickhouse、MySQL 和 Redis 等。
   ```bash wordWrap
   ./opik.sh --infra --port-mapping
   ```

2. **构建后端：**
   ```bash wordWrap
   cd apps/opik-backend
   mvn clean install
   ```

3. **运行数据库迁移：**
   ```bash wordWrap
   # MySQL migrations
   java -jar target/opik-backend-*.jar db migrate config.yml

   # ClickHouse migrations
   java -jar target/opik-backend-*.jar dbAnalytics migrate config.yml
   ```

4. **启动后端：**
   ```bash wordWrap
   java -jar target/opik-backend-*.jar server config.yml
   ```

### Windows

1. **启动基础设施服务：** 后端依赖 Clickhouse、MySQL 和 Redis 等。
   ```powershell wordWrap
   .\opik.ps1 --infra --port-mapping
   ```

2. **构建后端：**
   ```powershell wordWrap
   cd apps\opik-backend
   mvn clean install
   ```

3. **运行数据库迁移：**
   ```powershell wordWrap
   # MySQL migrations
   java -jar target\opik-backend-*.jar db migrate config.yml

   # ClickHouse migrations
   java -jar target\opik-backend-*.jar dbAnalytics migrate config.yml
   ```

4. **启动后端：**
   ```powershell wordWrap
   java -jar target\opik-backend-*.jar server config.yml
   ```

后端 API 可通过 `http://localhost:8080` 访问。

**前置条件：**

* Java 开发工具包（JDK）25
* Apache Maven 3.8+
* Docker 与 Docker Compose（用于基础设施）

关于所有开发模式、故障排查与进阶工作流的完整文档，请参阅[本地开发指南](local-development.md)。

### 4. 代码格式化

我们使用 Spotless 进行代码格式化。提交 PR 前，请确保代码格式正确：

#### 使用 dev-runner（推荐）

#### Linux/Mac

```bash wordWrap
# From repository root
scripts/dev-runner.sh --lint-be
```

#### Windows

```powershell wordWrap
# From repository root
scripts\dev-runner.ps1 --lint-be
```

#### 手动使用 Maven

```bash wordWrap
cd apps/opik-backend
mvn spotless:apply
```

我们的 CI（持续集成）会使用 `mvn spotless:check` 检查格式，格式不正确会导致构建失败。

### 5. 运行测试

确保你的改动通过所有后端测试：

```bash wordWrap
cd apps/opik-backend
mvn test
```

测试借助 `testcontainers` 库，针对外部服务（Clickhouse、MySQL 等）的真实实例运行集成测试。测试期间，该库会为这些服务随机分配端口以避免冲突。

### 6. 提交 Pull Request

完成改动、确保测试通过且代码格式正确后，提交你的工作并向 `comet-ml/opik` 仓库的 `main` 分支发起 Pull Request。

## 后端进阶主题

### 健康检查

要检查本地运行的后端应用健康状况，可在浏览器中访问健康检查端点，或使用 `curl` 访问 `http://localhost:8080/healthcheck`。

### 数据库迁移（Liquibase）

Opik 使用 [Liquibase](https://www.liquibase.com/) 管理 MySQL 与 ClickHouse 的数据库 schema 变更（DDL 迁移）。

* **位置**：迁移脚本位于 `apps/opik-backend/src/main/resources/liquibase/{{DB}}/migrations`（其中 `{{DB}}` 在 MySQL 下为 `db`，在 ClickHouse 下为 `dbAnalytics`）。
* **自动化**：在部署环境中，通常通过 `apps/opik-backend/run_db_migrations.sh` 脚本、Docker 镜像和 Helm chart 自动执行。

**在本地开发中运行迁移：**

### 使用 dev-runner（推荐）

### Linux/Mac

```bash wordWrap
# From repository root
scripts/dev-runner.sh --migrate
```

### Windows

```powershell wordWrap
# From repository root
scripts\dev-runner.ps1 --migrate
```

该命令会：

* 按需启动基础设施服务
* 若不存在 JAR 文件则构建后端
* 自动运行 MySQL 与 ClickHouse 迁移

### 手动执行

手动运行 DDL 迁移（按需替换 `{project.pom.version}` 与 `{database}`）：

* **检查待执行的迁移：** `java -jar target/opik-backend-{project.pom.version}.jar {database} status config.yml`
* **运行迁移：** `java -jar target/opik-backend-{project.pom.version}.jar {database} migrate config.yml`
* **创建 schema 标记：** `java -jar target/opik-backend-{project.pom.version}.jar {database} tag config.yml {tag_name}`
* **回滚迁移：**
  * `java -jar target/opik-backend-{project.pom.version}.jar {database} rollback config.yml --count 1`
  * 或 `java -jar target/opik-backend-{project.pom.version}.jar {database} rollback config.yml --tag {tag_name}`

其中 `{database}` 为 `db`（MySQL）或 `dbAnalytics`（ClickHouse）。

**DDL 迁移的要求：**

* 必须向后兼容（新增字段可选或带默认值、分阶段删除列、不得重命名活跃的表/列）。
* 必须与应用代码改动相互独立。
* 不得造成停机。
* 必须具有唯一名称。
* 必须包含回滚语句（若 Liquibase 无法自动生成，则使用 `empty`）。可参阅[演进式数据库设计](https://martinfowler.com/articles/evodb.html)与 [Liquibase 回滚文档](https://docs.liquibase.com/secure/user-guide-5-0/what-is-a-rollback)。
* 对于更复杂的迁移，请应用过渡阶段。可参阅[演进式数据库设计](https://martinfowler.com/articles/evodb.html)

### 数据迁移（DML）

DML（数据操作语言）迁移针对的是数据本身的变更，而非 schema。

* **执行**：这类迁移不会自动运行，必须由系统管理员使用数据库客户端手动执行。
* **文档**：DML 迁移记录在[自托管变更日志](../../self-host/changelog.md)中，脚本及其详细说明位于
  `apps/opik-backend/data-migrations`。
* **DML 迁移的要求**：
  * 必须向后兼容（除非 100% 安全，否则不得删除数据，需支持回滚，不得导致性能下降）。
  * 必须包含详细的执行说明。
  * 必须适当分批，以免影响正常运营。

- 不得造成停机。
- 必须具有唯一名称。
- 必须包含回滚语句。

### 直接访问 ClickHouse

你可以直接查询 ClickHouse REST 端点。例如，获取版本号：

```bash wordWrap
echo 'SELECT version()' | curl -H 'X-ClickHouse-User: opik' -H 'X-ClickHouse-Key: opik' 'http://localhost:8123/' -d @-
```

示例输出：`23.8.15.35`