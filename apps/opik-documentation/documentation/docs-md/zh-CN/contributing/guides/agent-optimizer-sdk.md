> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik Optimizer

# 智能体优化器 SDK 贡献指南

本指南帮助你上手为智能体优化器 SDK 做贡献，该 SDK 是我们的提示词优化与模型性能提升工具。

开始之前，请先阅读通用的[贡献概览](../overview.md)与[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 项目结构

智能体优化器位于 `sdks/opik_optimizer` 目录。以下是主要组件的概览：

* `src/`：主要源码
* `benchmarks/`：基准测试工具与结果
* `notebooks/`：示例 notebook 与教程
* `tests/`：测试文件
* `docs/`：附加文档
* `scripts/`：实用脚本
* `setup.py`：包配置
* `requirements.txt`：Python 依赖

## 环境准备

### 创建虚拟环境

```bash wordWrap
python -m venv venv
source venv/bin/activate  # On Windows: venv\Scripts\activate
```

### 安装依赖

```bash wordWrap
cd sdks/opik_optimizer
pip install -r requirements.txt
pip install -e .
```

### 运行测试

```bash wordWrap
pytest tests/
```

## 开发工作流

### 创建分支

为你的改动创建一个新分支

### 进行改动

进行你的改动

### 添加测试

为新功能添加测试

### 运行测试

运行测试套件

### 运行基准测试

如适用，运行基准测试

### 提交 PR

提交一个 Pull Request

## 测试

我们使用 pytest 进行测试。添加新功能时：

### 编写单元测试

在 `tests/` 目录中编写单元测试

### 运行测试

使用 `pytest tests/` 确保所有测试通过

## 基准测试

优化器包含用于衡量性能提升的基准测试工具：

### 运行基准测试

`bash cd benchmarks python run_benchmark.py `

### 查看结果

在 `benchmark_results/` 目录中查看结果

### 添加基准测试

为新的优化策略添加新的基准测试

## 文档

添加新功能或进行改动时：

### 更新 README

更新 README.md

### 添加 docstring

为新函数和类添加 docstring

### 添加示例

在 `notebooks/` 目录中包含示例

### 更新文档

如有必要，更新主文档。详见[文档指南](documentation.md)。

## 代码风格

我们遵循 PEP 8 准则。提交 PR 之前：

### 运行 linter

运行 `flake8` 检查风格问题

### 修复问题

修复所有 lint 错误

### 检查风格

确保你的代码遵循 Python 最佳实践

## Pull Request 流程

### Fork 仓库

Fork 该仓库

### 创建分支

创建你的功能分支

### 进行改动

进行你的改动

### 运行检查

运行测试与基准测试

### 提交 PR

提交一个 Pull Request

你的 PR 应该：

* 对改动有清晰的描述
* 为新功能包含测试
* 通过所有 CI 检查
* 遵循项目的编码标准
* 如适用，包含基准测试结果

## Notebook 与示例

`notebooks/` 目录包含示例与教程。添加新功能时：

### 创建 notebook

创建一个演示该功能的新 notebook

### 添加说明

包含清晰的说明与注释

### 展示用法

同时展示基础与进阶用法

### 添加对比

如相关，添加性能对比

## 需要帮助？

如果你需要帮助或有疑问：

* 在 GitHub 上提交 issue
* 加入我们的 [Comet Chat](https://chat.comet.com) 社区
* 查阅现有文档与 notebook

---

*在贡献之前，请记得阅读我们的[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。*