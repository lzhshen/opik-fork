> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Documentation

# 文档贡献指南

本指南帮助你上手为 Opik 的文档做贡献。

> **提示**
>
> 开始之前，请先阅读通用的[贡献概览](../overview.md)与[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 文档结构

本指南涵盖如何为 Opik 文档的两个主要部分做贡献：**本文档网站**：使用 [Fern](https://www.buildwithfern.com/) 构建，以及 **Python SDK 参考文档**：使用 [Sphinx](https://www.sphinx-doc.org/en/master/) 构建。

以下是使用其中任一部分的方法：

### 为本文档网站做贡献（Fern）

本网站（源码位于 `apps/opik-documentation/documentation`）是我们的主要指南、教程与概念性文档所在之处。

### 1. 安装前置依赖

确保已安装 Node.js 与 npm。你可以参考官方指南，见[此处](https://docs.npmjs.com/downloading-and-installing-node-js-and-npm/)。

### 2. 本地搭建

```bash wordWrap
cd apps/opik-documentation/documentation

# Install dependencies - Only needs to be run once
npm install

# Optional - Install Python dependencies if updating Jupyter Cookbooks
pip install -r requirements.txt

# Run the documentation website locally
npm run dev


```

通过 `http://localhost:3000` 访问本地站点。改动会实时更新。

### 3. 进行改动

主要在以下位置更新内容：

* `fern/docs-v2/`：主要 Markdown 内容（如本页面）。
* `/docs/cookbook`：cookbook 示例的源 Jupyter Notebook。它们不会被自动转换——如果你修改了 notebook，请在同一个 PR 中同步更新对应的 `fern/docs-v2/**/*.mdx` 页面，以保持已发布页面一致。

关于整体结构与导航，请参考 `docs.yml` 文件。

### 4. 提交改动

对改动满意后，提交它们并向 `comet-ml/opik` 仓库的 `main` 分支发起一个 Pull Request。

#### 为 Python SDK 参考文档做贡献（Sphinx）

Python SDK 参考文档（源码位于 `apps/opik-documentation/python-sdk-docs`）使用 [Sphinx](https://www.sphinx-doc.org/en/master/) 从 Python 代码库中的 docstring 生成。

### 1. 安装前置依赖

确保已安装 Python 与 pip。强烈建议使用虚拟环境。

### 2. 本地搭建

```bash wordWrap
cd apps/opik-documentation/python-sdk-docs
# Install dependencies - Only needs to be run once
pip install -r requirements.txt
# Run the python sdk reference documentation locally
make dev
```

通过 `http://127.0.0.1:8000` 访问本地站点。当你修改 SDK（`sdks/python`）中的 docstring 并重新构建时，改动会实时更新。

### 3. Python SDK 文档的改动

对 SDK 参考文档的改进通常涉及直接更新 `sdks/python` 目录中 SDK 源文件里的 Python docstring。

### 4. 构建与预览

编辑 docstring 之后，在 `apps/opik-documentation/python-sdk-docs` 目录中运行 `make dev`（或一次性构建用 `make html`）以重新生成 HTML 并预览你的改动。

### 5. 提交改动

将改动提交到 Python SDK 源文件以及 `python-sdk-docs` 目录中任何必要的更新。向 `main` 分支发起一个 Pull Request。