> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 前端

# 为前端贡献代码

本指南将帮助你开始为 Opik 前端贡献代码。

> **提示**
>
> 开始之前，请先阅读我们的通用[贡献概览](../overview.md)以及[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 项目结构

Opik 前端是一个 React 应用，位于 `comet-ml/opik` 仓库的 `apps/opik-frontend` 目录中。它提供了与 Opik 平台交互的用户界面。

### 目录结构

```
apps/opik-frontend/src/
├── api/          # API client and endpoint definitions
├── constants/    # Application-wide constants
├── hooks/        # Shared custom hooks
├── lib/          # Utility libraries
├── store/        # Zustand stores
├── types/        # Shared TypeScript types
├── ui/           # Base UI components (shadcn/ui + Radix)
├── shared/       # Shared business components
├── v1/           # Opik 1 UI (layout, pages, pages-shared)
└── v2/           # Opik 2 UI (layout, pages, pages-shared)
```

**导入规则：**`ui → shared → v{N}/pages-shared → v{N}/pages`（仅单向）。v1 与 v2 不能互相导入。可通过 `npm run deps:validate` 进行校验。

## 搭建开发环境

我们提供多种开发前端的方式。请选择最符合你工作流的方式：

### 本地进程模式（推荐）

**适合带热重载的快速开发**

该模式将前端作为本地进程运行，使用 Vite dev server，保存文件后可即时热重载：

### Linux/Mac

```bash wordWrap
# From repository root - restart everything
scripts/dev-runner.sh

# Or just start (faster if already built)
scripts/dev-runner.sh --start
```

### Windows

```powershell wordWrap
# From repository root - restart everything
scripts\dev-runner.ps1

# Or just start (faster if already built)
scripts\dev-runner.ps1 --start
```

通过 `http://localhost:5174` 访问 UI（带热重载的 Vite dev server）。

**优势：**

* 文件变更即时热重载
* 重建速度快
* 完整的 TypeScript 类型检查与 lint
* 可使用浏览器开发者工具轻松调试

**前置条件：**

* Node.js 24+ 与 npm。可从 [nodejs.org](https://nodejs.org/) 下载。
* Java 开发工具包（JDK）25（用于后端）
* Apache Maven 3.8+（用于后端）

### Docker 模式

**适合测试完整系统**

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

通过 `http://localhost:5173` 访问 UI。

**优势：**

* 最接近生产环境
* 无需在本地安装 Node.js
* 团队内环境一致

**前置条件：**

* Docker 与 Docker Compose

### 手动搭建

**适合理解构建流程**

手动设置每个组件：

### Linux/Mac

1. **启动后端服务：** 这会在后端服务中启用 `CORS: true`，以便本地前端开发。
   ```bash wordWrap
   ./opik.sh --backend --port-mapping
   ```

确认后端正在运行：[http://localhost:8080/is-alive/ping](http://localhost:8080/is-alive/ping)

2. **配置环境变量：**
   更新 `apps/opik-frontend/.env.development`：
   ```ini wordWrap
   VITE_BASE_URL=/
   VITE_BASE_API_URL=http://localhost:8080
   ```

这会告诉前端开发服务器到哪里查找后端 API。

3. **安装依赖：**
   ```bash wordWrap
   cd apps/opik-frontend
   npm install
   ```

4. **启动前端：**
   ```bash wordWrap
   npm run start
   ```

### Windows

1. **启动后端服务：** 这会在后端服务中启用 `CORS: true`，以便本地前端开发。
   ```powershell wordWrap
   .\opik.ps1 --backend --port-mapping
   ```

确认后端正在运行：[http://localhost:8080/is-alive/ping](http://localhost:8080/is-alive/ping)

2. **配置环境变量：**
   更新 `apps\opik-frontend\.env.development`：
   ```ini wordWrap
   VITE_BASE_URL=/
   VITE_BASE_API_URL=http://localhost:8080
   ```

这会告诉前端开发服务器到哪里查找后端 API。

3. **安装依赖：**
   ```powershell wordWrap
   cd apps\opik-frontend
   npm install
   ```

4. **启动前端：**
   ```powershell wordWrap
   npm run start
   ```

通过 `http://localhost:5174` 访问 UI。

**前置条件：**

* Node.js 24+ 与 npm。可从 [nodejs.org](https://nodejs.org/) 下载。
* Docker 与 Docker Compose（用于后端）

关于所有开发模式、故障排查与进阶工作流的完整文档，请参阅[本地开发指南](local-development.md)。

### 4. 代码质量检查

提交 Pull Request 前，请确保代码通过以下检查：

#### Lint

#### 使用 dev-runner（推荐）

#### Linux/Mac

```bash wordWrap
# From repository root
scripts/dev-runner.sh --lint-fe
```

#### Windows

```powershell wordWrap
# From repository root
scripts\dev-runner.ps1 --lint-fe
```

#### 手动使用 npm

```bash wordWrap
cd apps/opik-frontend
npm run lint
```

#### 类型检查与单元测试

在 `apps/opik-frontend` 目录下运行以下命令：

```bash wordWrap
cd apps/opik-frontend

npm run typecheck # TypeScript type checking
npm run test      # Unit tests for utilities and helpers
```

### 5. 提交 Pull Request

完成实现后，提交你的改动并向 `comet-ml/opik` 仓库的 `main` 分支发起 Pull Request。