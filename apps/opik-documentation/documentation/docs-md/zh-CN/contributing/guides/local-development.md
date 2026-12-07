> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 本地开发环境搭建

> 在本地搭建并运行 Opik 进行开发的完整指南

本指南提供在本地搭建 Opik 开发环境的详细说明。我们提供多种开发模式，针对不同的工作流进行了优化。

## 快速开始

选择最符合你开发需求的方式：

| 开发模式               | 使用场景                                  | 命令                                      | 速度   |
| ---------------------- | ----------------------------------------- | ----------------------------------------- | ------ |
| **Docker 模式**        | 测试完整技术栈，最接近生产环境            | `./opik.sh --build`                       | 慢     |
| **本地进程模式**       | 后端 + 前端快速开发                       | `scripts/dev-runner.sh`                   | 快     |
| **仅后端模式**         | 仅进行后端开发                            | `scripts/dev-runner.sh --be-only-restart` | 快     |
| **基础设施**           | 配合 IDE 手动开发                         | `./opik.sh --infra --port-mapping`        | 中     |

> **提示**
>
> **需要同时处理多个分支？** Opik 支持[多 worktree 开发](#多-worktree-支持) —— 可同时运行多个环境，并自动隔离端口。

## 前置条件

### 必需工具

* **Docker** 与 **Docker Compose** —— 用于运行基础设施服务
* **Java 25** 与 **Maven** —— 用于后端开发
* **Node.js 24+** 与 **npm** —— 用于前端开发
* **Python 3.10+** 与 **pip** —— 用于 SDK 开发

### 验证安装

```bash wordWrap
# Check Docker
docker --version
docker compose version

# Check Java and Maven
java -version
mvn -version

# Check Node.js and npm
node --version
npm --version

# Check Python
python --version
```

## 开发模式

### 1. Docker 模式（完整技术栈）

**适用于**：测试完整系统、集成测试，或需要最接近生产环境时。

#### 工作原理

`opik.sh` 脚本通过管理 Docker Compose profile 来启动不同的服务组合：

* 基础设施：MySQL、ClickHouse、Redis、MinIO、ZooKeeper
* 后端：Java 后端应用
* 前端：React 应用
* 可选：Guardrails 服务

#### 在 Docker 中启动 Opik

```bash wordWrap
# Build and start all services (recommended for first time)
./opik.sh --build

# Start without rebuilding (if no code changes)
./opik.sh

# Enable port mapping (useful for debugging)
./opik.sh --build --port-mapping

# Enable debug logging
./opik.sh --build --debug
```

#### 可用 Profile

```bash wordWrap
# Infrastructure only (MySQL, Redis, ClickHouse, ZooKeeper, MinIO)
./opik.sh --infra --port-mapping

# Infrastructure + Backend services
./opik.sh --backend --port-mapping

# All services EXCEPT backend (for local backend development)
./opik.sh --local-be --port-mapping

# Add guardrails services
./opik.sh --build --guardrails
```

#### 管理 Docker 服务

```bash wordWrap
# Check service health
./opik.sh --verify

# View system status
./opik.sh --info

# Stop all services and clean up
./opik.sh --stop

# Rebuild specific service
docker compose -f deployment/docker-compose/docker-compose.yaml build backend
```

#### 访问服务

* **UI**：[http://localhost:5173](http://localhost:5173)
* **后端 API**：[http://localhost:8080](http://localhost:8080)
* **MySQL**：localhost:3306
* **ClickHouse**：localhost:8123
* **Redis**：localhost:6379

### 2. 本地进程模式（快速开发）

**适用于**：需要即时代码重载的快速后端与前端开发。

#### 工作原理

`dev-runner.sh` 脚本会：

1. 在 Docker 中启动基础设施服务（MySQL、Redis、ClickHouse 等）
2. 构建后端并以本地进程方式运行
3. 以本地进程方式运行使用 Vite dev server 的前端
4. 自动执行数据库迁移

#### 启动开发环境

```bash wordWrap
# Full restart (stop, build, start) - DEFAULT
scripts/dev-runner.sh

# Or explicitly
scripts/dev-runner.sh --restart

# Start without rebuilding (faster if no dependency changes)
scripts/dev-runner.sh --start

# Stop all services
scripts/dev-runner.sh --stop

# Check status
scripts/dev-runner.sh --verify

# View logs
scripts/dev-runner.sh --logs
```

#### 调试模式

```bash wordWrap
# Enable verbose logging
scripts/dev-runner.sh --restart --debug

# Or set environment variable
DEBUG_MODE=true scripts/dev-runner.sh --restart
```

#### 服务详情

**后端进程**：

* 端口：8080（默认值，可能随[多 worktree 支持](#多-worktree-支持)变化）
* 日志：`/tmp/opik-<worktree-id>-backend.log`
* PID 文件：`/tmp/opik-<worktree-id>-backend.pid`
* 为本地前端启用 CORS
* 从 `apps/opik-backend` 自动构建

**前端进程**：

* 端口：5174（默认值，可能随[多 worktree 支持](#多-worktree-支持)变化）
* 日志：`/tmp/opik-<worktree-id>-frontend.log`
* PID 文件：`/tmp/opik-<worktree-id>-frontend.pid`
* 启用热重载
* 将 API 调用代理到后端

**基础设施（Docker）**：

* 与 Docker 模式相同的服务
* 为本地访问映射端口（使用多 worktree 支持时可能偏移）

> **提示**
>
> 环境启动时会显示端口分配。启用多 worktree 支持后，端口可能相对默认值发生偏移。

#### 访问服务

* **UI**：[http://localhost:5174](http://localhost:5174)（本地 Vite dev server，端口可能不同）
* **后端 API**：[http://localhost:8080](http://localhost:8080)（端口可能不同）
* **基础设施**：与 Docker 模式相同的端口（可能偏移）

#### SDK 配置

启动后，请配置 SDK 以使用你的本地实例：

```bash wordWrap
opik configure --use_local
```

**重要**：你必须手动编辑 `~/.opik.config`，从 URL 中移除 `/api`：

```ini wordWrap
[opik]
# Change from:
url_override = http://localhost:8080/api/

# To:
url_override = http://localhost:8080
workspace = default
```

或使用环境变量：

```bash wordWrap
export OPIK_URL_OVERRIDE='http://localhost:8080'
export OPIK_WORKSPACE='default'
```

> **注意**
>
> 如果使用[多 worktree 支持](#多-worktree-支持)，请将 `8080` 替换为实际的后端端口（环境启动时会显示）。

### 3. 仅后端模式（后端开发）

**适用于**：不需要修改前端代码的后端专项开发。

#### 工作原理

该模式会：

1. 在 Docker 中启动基础设施服务
2. 在 Docker 中启动前端（预构建）
3. 以本地进程方式运行支持热重载的后端

Docker 中的前端会将 API 调用代理到你的本地后端进程。

#### 启动仅后端模式

```bash wordWrap
# Full restart (stop, build backend, start)
scripts/dev-runner.sh --be-only-restart

# Start without rebuilding
scripts/dev-runner.sh --be-only-start

# Stop services
scripts/dev-runner.sh --be-only-stop

# Check status
scripts/dev-runner.sh --be-only-verify
```

#### 服务详情

**后端进程**（本地）：

* 端口：8080
* 日志：`/tmp/opik-backend.log`
* 自动构建并支持热重载

**前端**（Docker）：

* 端口：5173（Docker 容器）
* 预构建镜像
* 代理到 localhost:8080

**基础设施**（Docker）：

* 全部基础设施服务

#### 访问服务

* **UI**：[http://localhost:5173](http://localhost:5173)（Docker 前端）
* **后端 API**：[http://localhost:8080](http://localhost:8080)（本地进程）

#### SDK 配置

无需手动编辑即可配置 SDK：

```bash wordWrap
opik configure --use_local
# Use URL: http://localhost:5173
```

或使用环境变量：

```bash wordWrap
export OPIK_URL_OVERRIDE='http://localhost:5173/api'
export OPIK_WORKSPACE='default'
```

### 4. 仅基础设施模式

**适用于**：SDK 开发、集成测试，或只需要数据库时。

```bash wordWrap
# Start only infrastructure services
./opik.sh --infra --port-mapping

# Verify infrastructure is running
./opik.sh --infra --verify

# Stop infrastructure
./opik.sh --infra --stop
```

这样你可以访问：

* 端口 3306 上的 MySQL
* 端口 8123 上的 ClickHouse
* 端口 6379 上的 Redis
* 端口 9000 上的 MinIO

## 多 Worktree 支持

Opik 支持从不同的 git worktree 同时运行多个开发环境。当你需要同时处理多个功能或并排比较分支时，这非常有用。

### 工作原理

每个 worktree 会自动获得：

1. **唯一的端口分配** —— 所有服务使用带偏移的端口以避免冲突
2. **隔离的 Docker 容器** —— 每个 worktree 有独立的容器命名空间
3. **独立的日志与 PID 文件** —— worktree 之间互不干扰

端口偏移（0-99）由项目路径的 MD5 哈希确定性地计算得出，确保重启后端口分配保持一致。

### 端口分配

| 服务              | 基础端口  | 含偏移（例如 42）      |
| ----------------- | --------- | ---------------------- |
| 后端              | 8080      | 8122                   |
| 前端              | 5174      | 5216                   |
| MySQL             | 3306      | 3348                   |
| Redis             | 6379      | 6421                   |
| ClickHouse HTTP   | 8123      | 8165                   |
| ClickHouse Native | 9000      | 9042                   |
| Python 后端       | 8000      | 8042                   |
| Zookeeper         | 2181      | 2223                   |
| MinIO API         | 9001      | 9043                   |
| MinIO Console     | 9090      | 9132                   |

### 运行多个 Worktree

```bash wordWrap
# Terminal 1: Main branch
cd ~/opik
scripts/dev-runner.sh --restart
# Access at ports based on hash of ~/opik

# Terminal 2: Feature branch
cd ~/opik-worktrees/feature-xyz
scripts/dev-runner.sh --restart
# Access at different ports based on hash of ~/opik-worktrees/feature-xyz
```

### 手动覆盖端口

如果你需要特定端口（例如使用标准端口或避免冲突）：

```bash wordWrap
# Use standard ports (offset 0)
OPIK_PORT_OFFSET=0 scripts/dev-runner.sh --restart

# Use a specific offset
OPIK_PORT_OFFSET=10 scripts/dev-runner.sh --restart
```

### 端口冲突检测

脚本会在启动前自动检查端口冲突：

```bash wordWrap
# If ports are in use, you'll see:
[ERROR] Port 8122 (Backend) is already in use

Port collision detected! Another process is using one or more required ports.
This might be caused by:
  - Another Opik instance running from a different worktree
  - Stale containers from a previous run
  - Other services using the same ports

To resolve:
  1. Stop other Opik instances: ./scripts/dev-runner.sh --stop
  2. Use a different port offset: export OPIK_PORT_OFFSET=<0-99>
  3. Check running processes: lsof -i :8122
```

### Docker 容器命名

容器名前会加上 worktree 项目名作为前缀：

* 主仓库：`opik-opik-mysql-1`、`opik-opik-backend-1`
* Worktree：`opik-feature-xyz-mysql-1`、`opik-feature-xyz-backend-1`

### Worktree 的 SDK 配置

将 SDK 配置为使用你所在 worktree 的后端端口（环境启动时会显示）：

```bash wordWrap
# Configure SDK (use the backend port shown at startup)
export OPIK_URL_OVERRIDE='http://localhost:8080'  # or your worktree's port
export OPIK_WORKSPACE='default'
```

或编辑 `~/.opik.config`：

```ini wordWrap
[opik]
url_override = http://localhost:8122
workspace = default
```

## Windows 开发

所有脚本都为 Windows 开发者提供了 PowerShell 等价版本。

### Docker 模式（Windows）

```powershell wordWrap
# Build and start all services
.\opik.ps1 --build

# Different profiles
.\opik.ps1 --infra --port-mapping
.\opik.ps1 --backend --port-mapping
.\opik.ps1 --local-be --port-mapping

# Manage services
.\opik.ps1 --verify
.\opik.ps1 --stop
```

### 本地进程模式（Windows）

```powershell wordWrap
# Full restart
scripts\dev-runner.ps1

# Specific commands
scripts\dev-runner.ps1 --restart
scripts\dev-runner.ps1 --start
scripts\dev-runner.ps1 --stop
scripts\dev-runner.ps1 --verify

# BE-only mode
scripts\dev-runner.ps1 --be-only-restart

# Debug mode
scripts\dev-runner.ps1 --restart --debug
```

#### Windows 专属说明

* 日志位置：`$env:TEMP` 目录
* PID 文件：`$env:TEMP` 目录
* 跟踪日志请使用 `Get-Content -Wait`，而非 `tail -f`
* 配置文件：`$env:USERPROFILE\.opik.config`

## 常见开发任务

### 构建组件

```bash wordWrap
# Build backend only
scripts/dev-runner.sh --build-be

# Build frontend only
scripts/dev-runner.sh --build-fe

# Lint backend
scripts/dev-runner.sh --lint-be

# Lint frontend
scripts/dev-runner.sh --lint-fe
```

### 数据库迁移

```bash wordWrap
# Run migrations only
scripts/dev-runner.sh --migrate

# This will:
# 1. Start infrastructure if not running
# 2. Build backend if needed
# 3. Run MySQL migrations
# 4. Run ClickHouse migrations
```

如果迁移失败，可能需要清理：

```bash wordWrap
# Stop all services
scripts/dev-runner.sh --stop  # or ./opik.sh --stop

# Remove Opik Docker volumes (WARNING: DATA LOSS - removes Opik databases)
./opik.sh --clean

# Restart
scripts/dev-runner.sh --restart
```

### 查看日志

```bash wordWrap
# Show recent logs (last 20 lines)
scripts/dev-runner.sh --logs

# Follow logs in real-time
tail -f /tmp/opik-backend.log
tail -f /tmp/opik-frontend.log

# On Windows
Get-Content -Wait $env:TEMP\opik-backend.log
Get-Content -Wait $env:TEMP\opik-frontend.log
```

### 使用 Docker 服务

```bash wordWrap
# View all Opik containers
docker ps --filter "name=opik-"

# View logs from Docker services
docker logs -f opik-backend-1
docker logs -f opik-frontend-1
docker logs -f opik-clickhouse-1

# Execute commands in containers
docker exec -it opik-mysql-1 mysql -u root -p
docker exec -it opik-clickhouse-1 clickhouse-client

# Restart a specific Docker service
docker restart opik-backend-1
```

## 故障排查

### 服务无法启动

```bash wordWrap
# Check Docker is running
docker info

# Check port conflicts (ports shown when environment starts)
lsof -i :5174  # Frontend (default)
lsof -i :8080  # Backend (default)
lsof -i :3306  # MySQL (default)
lsof -i :8123  # ClickHouse (default)

# On Windows
Get-NetTCPConnection -LocalPort 5174
Get-NetTCPConnection -LocalPort 8080
```

> **提示**
>
> 如果与其他 worktree 存在端口冲突，可以覆盖端口偏移：
>
> ```bash wordWrap
> OPIK_PORT_OFFSET=0 scripts/dev-runner.sh --restart
> ```

### 构建失败

```bash wordWrap
# Clean backend build
cd apps/opik-backend
mvn clean
mvn spotless:apply  # Fix formatting issues
mvn clean install

# Clean frontend build
cd apps/opik-frontend
rm -rf node_modules
npm install
npm run lint
```

### 数据库连接问题

```bash wordWrap
# Check MySQL is accessible
docker exec -it opik-mysql-1 mysql -u root -p

# Check ClickHouse is accessible
docker exec -it opik-clickhouse-1 clickhouse-client

# Or via HTTP
echo 'SELECT version()' | curl -H 'X-ClickHouse-User: opik' -H 'X-ClickHouse-Key: opik' 'http://localhost:8123/' -d @-
```

### 进程管理问题

```bash wordWrap
# Kill stuck backend process
pkill -f "opik-backend.*jar"

# Kill stuck frontend process
pkill -f "vite.*opik-frontend"

# On Windows
Get-Process | Where-Object {$_.Path -like "*opik-backend*"} | Stop-Process -Force
Get-Process | Where-Object {$_.Path -like "*opik-frontend*"} | Stop-Process -Force
```

### 彻底清理后重启

```bash wordWrap
# Complete cleanup and restart
scripts/dev-runner.sh --stop
./opik.sh --clean  # WARNING: Deletes Opik data
scripts/dev-runner.sh --restart
```

## 开发工作流示例

### 后端功能开发

```bash wordWrap
# 1. Start BE-only mode (fastest for backend work)
scripts/dev-runner.sh --be-only-restart

# 2. Make changes in apps/opik-backend

# 3. Rebuild and restart backend
scripts/dev-runner.sh --build-be
scripts/dev-runner.sh --be-only-start

# 4. Test changes via UI at http://localhost:5173
```

### 前端功能开发

```bash wordWrap
# 1. Start local process mode
scripts/dev-runner.sh --restart

# 2. Make changes in apps/opik-frontend
# Frontend hot-reloads automatically

# 3. View changes at http://localhost:5174
```

### 全栈功能开发

```bash wordWrap
# 1. Start local process mode
scripts/dev-runner.sh --restart

# 2. Make changes to backend and frontend
# Frontend changes hot-reload
# Backend changes require rebuild:

scripts/dev-runner.sh --build-be
# Backend automatically restarts

# 3. Test at http://localhost:5174
```

### SDK 开发

```bash wordWrap
# 1. Start infrastructure only
./opik.sh --infra --port-mapping

# 2. Start backend separately if needed
cd apps/opik-backend
mvn clean install
java -jar target/opik-backend-*.jar server config.yml

# 3. Configure SDK
opik configure --use_local

# 4. Test SDK changes
cd sdks/python
pip install -e .
pytest tests/e2e
```

### 集成测试

```bash wordWrap
# 1. Start full Docker stack
./opik.sh --build

# 2. Run tests against full environment
cd tests_end_to_end
pytest tests/

# 3. Clean up
./opik.sh --stop
```

## 性能建议

1. **使用本地进程模式**以获得最快的开发循环
2. **使用仅后端模式**（如果你不修改前端）
3. **依赖未变化时使用 `--start` 而非 `--restart`**
4. **仅在需要时启用调试模式** —— 它会增加日志详细程度
5. **保持 Docker 镜像为最新** —— 定期使用 `--build` 重新构建

## 最佳实践

1. **提交前始终运行 linter**：
   ```bash wordWrap
   scripts/dev-runner.sh --lint-be
   scripts/dev-runner.sh --lint-fe
   ```

2. **提交前在本地测试迁移**：
   ```bash wordWrap
   scripts/dev-runner.sh --migrate
   ```

3. **定期清理**以释放磁盘空间：
   ```bash wordWrap
   # Clean up Opik Docker resources (WARNING: DATA LOSS - removes Opik databases)
   ./opik.sh --clean  # Removes Opik containers and volumes

   # Or clean up dangling Docker containers, networks, images (affects all projects)
   docker system prune
   ```

4. **使用调试模式排查问题**：
   ```bash wordWrap
   scripts/dev-runner.sh --restart --debug
   ```

5. **报告问题前检查服务状态**：
   ```bash wordWrap
   scripts/dev-runner.sh --verify
   ./opik.sh --verify
   ```

## IDE 配置

Opik 为 Cursor、Codex、Claude Code 等编辑器提供 AI 编码规则与配置。这些内容存放在 `.agents/` 中，可通过 Makefile 同步到你选择的编辑器。

### 设置

```bash wordWrap
# For Cursor users - creates .cursor symlink to .agents/
make cursor

# For Codex users - creates .codex symlink and generates Codex-compatible AGENTS files
make codex

# For Claude Code users - syncs rules to .claude/ and generates .mcp.json
make claude
```

`make codex` 会让 `.codex` 保持链接到 `.agents`，并生成 `AGENTS.override.md` 以及 `.agents/generated/codex/rules/*.md`，以便 Codex 使用由 `.mdc` 文件派生出的规则内容。

### 目录结构

```
.agents/
├── rules/                    # AI coding rules (.mdc files)
│   ├── *.mdc                 # Root-level rules (git, clean-code, etc.)
│   ├── apps/                 # App-specific rules
│   │   ├── opik-backend/     # Java backend rules
│   │   └── opik-frontend/    # React frontend rules
│   └── sdks/                 # SDK-specific rules
├── commands/                 # Slash commands
└── mcp.json                  # MCP server configuration
```

### Git Hooks

安装 pre-commit hook，在提交前自动运行 lint：

```bash wordWrap
# Install hooks
make hooks

# Remove hooks
make hooks-remove
```

## 后续步骤

* [后端开发指南](backend.md) —— 深入了解后端开发
* [前端开发指南](frontend.md) —— 深入了解前端开发
* [Python SDK 开发指南](python-sdk.md) —— SDK 贡献指南
* [测试指南](#集成测试) —— 运行全栈端到端测试