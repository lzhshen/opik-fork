> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# TypeScript SDK

# TypeScript SDK 贡献指南

本指南帮助你上手为 Opik TypeScript SDK 做贡献。

> **提示**
>
> 开始之前，请先阅读通用的[贡献概览](../overview.md)与[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 项目结构

TypeScript SDK 位于 `sdks/typescript` 目录。以下是主要文件与目录的概览：

* `src/`：包含主要源码
* `tests/`：包含测试文件
* `examples/`：包含 SDK 的示例用法
* `package.json`：项目依赖与脚本
* `tsconfig.json`：TypeScript 配置
* `tsup.config.ts`：构建配置
* `vitest.config.ts`：测试配置

## 环境准备

### 在本地启动 Opik

要开发和测试 TypeScript SDK 功能，你需要运行一个本地 Opik 实例：

### Linux/Mac

```bash wordWrap
# From the root of the repository
./opik.sh --port-mapping
```

### Windows

```powershell wordWrap
# From the root of the repository
.\opik.ps1 --port-mapping
```

**注意：** `--port-mapping` 标志会暴露所有服务端口（包括 3306 上的 MySQL、8123 上的 ClickHouse、6379 上的 Redis），这在调试时很有用。TypeScript SDK 通过前端服务中的 API 网关（nginx）路由流量。

本地 Opik 服务可通过 `http://localhost:5173` 访问。

### 安装依赖

`bash cd sdks/typescript npm install `

### 构建 SDK

`bash npm run build `

### 运行测试

`bash npm test `

## 开发工作流

### 创建新分支

为你的改动创建一个新分支

### 进行改动

实现你的改动

### 添加测试

为新功能添加测试

### 运行测试套件

运行测试套件以确保一切正常

### 构建 SDK

构建 SDK 以确保其能正确编译

### 提交 PR

提交一个 Pull Request

## 测试

我们使用 Vitest 进行测试。测试位于 `tests/` 目录。添加新功能时：

### 编写单元测试

为你的改动编写单元测试

### 运行测试

使用 `npm test` 确保所有测试通过

### 检查覆盖率

保持或提升测试覆盖率

## 构建

SDK 使用 tsup 构建。构建方式：

```bash wordWrap
npm run build
```

这会在 `dist/` 目录中生成分发文件。

## 文档

添加新功能或进行改动时：

### 更新 README

如有必要，更新 README.md

### 添加 JSDoc

为新函数和类添加 JSDoc 注释

### 添加示例

在 `examples/` 目录中包含示例

### 更新文档

如有必要，更新主文档。详见[文档指南](documentation.md)。

## 代码风格

我们使用 ESLint 强制执行代码风格。配置位于 `eslint.config.js`。提交 PR 之前：

### 运行 linter

运行 `npm run lint` 检查风格问题

### 修复问题

修复所有 lint 错误

### 检查风格

确保你的代码遵循项目的风格准则

## Pull Request 流程

### Fork 仓库

Fork 该仓库

### 创建分支

创建你的功能分支

### 在工作流中进行改动

进行你的改动

### 运行检查

运行测试与 lint

### 提交 PR

提交一个 Pull Request

你的 PR 应该：

* 对改动有清晰的描述
* 为新功能包含测试
* 通过所有 CI 检查
* 遵循项目的编码标准

## 需要帮助？

如果你需要帮助或有疑问：

* 在 GitHub 上提交 issue
* 加入我们的 [Comet Chat](https://chat.comet.com) 社区
* 查阅现有文档

---

*在贡献之前，请记得阅读我们的[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。*