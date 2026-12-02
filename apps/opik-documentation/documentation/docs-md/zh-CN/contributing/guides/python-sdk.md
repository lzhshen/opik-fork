> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Python SDK

# 为 Opik Python SDK 贡献代码

Opik Python SDK 是我们平台的关键组件，让开发者能够将 Opik 无缝集成到 Python 应用中。SDK 源码位于主仓库 `comet-ml/opik` 的 `sdks/python` 目录。

> **提示**
>
> 开始之前，请先阅读我们的通用[贡献概览](../overview.md)以及[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 快速开始

### 1. 在本地搭建 Opik

要开发和测试 Python SDK 功能，你需要一个本地运行的 Opik 实例：

#### Linux/Mac

```bash wordWrap
# From the root of the repository
./opik.sh --port-mapping

# Configure the Python SDK to point to the local Opik deployment
opik configure --use_local
```

#### Windows

```powershell wordWrap
# From the root of the repository
.\opik.ps1 --port-mapping

# Configure the Python SDK to point to the local Opik deployment
opik configure --use_local
```

**注意：**`--port-mapping` 标志会暴露所有服务端口（包括 3306 上的 MySQL、8123 上的 ClickHouse、6379 上的 Redis），便于调试。Python SDK 会通过前端服务中的 API 网关（nginx）转发流量。

本地 Opik 服务器可通过 `http://localhost:5173` 访问。

> **Windows 用户**
>
> * 请确保 Python 的 `Scripts` 目录（例如 `C:\Users\<name>\AppData\Local\Programs\Python<version>\Scripts\`）已加入系统 PATH，这样安装后 `opik` CLI 命令才能使用。添加后请重启终端。
> * 强烈建议使用 Python 虚拟环境：
>   ```powershell wordWrap
>   # Create a virtual environment
>   py -m venv my-opik-env
>
>   # Activate it (example path)
>   cd my-opik-env\Scripts && .\activate.bat
>
>   # Install the SDK in editable mode (adjust path to sdks/python from your current location)
>   pip install -e ../../sdks/python 
>
>   # Configure the SDK to use your local Opik instance
>   opik configure --use_local
>   ```

### 2. 以开发模式安装 SDK

进入 `sdks/python` 目录（或使用虚拟环境搭建时的路径），以可编辑模式安装 SDK：

```bash wordWrap
pip install -e .
```

### 3. 阅读编码规范

了解 [Python SDK 的编码规范](https://github.com/comet-ml/opik/blob/main/sdks/python/README.md)。其中涵盖风格、约定及其他重要内容。

### 4. 实现你的改动

在 `sdks/python` 目录中进行所需的代码修改、新增或缺陷修复。

### 5. 测试你的改动

测试至关重要。对于大多数 SDK 贡献，你应当运行单元测试与端到端（e2e）测试：

```bash wordWrap
cd sdks/python # Ensure you are in this directory

# Install test-specific requirements
pip install -r tests/test_requirements.txt

# Install unit test requirements
pip install -r tests/unit/test_requirements.txt

# Install pre-commit for linting checks (optional but good practice)
pip install pre-commit

# Run unit tests
python3 -m pytest -vv tests/unit/

# Run e2e tests
python3 -m pytest -vv tests/e2e/
```

如果你对特定集成做了改动（例如 OpenAI、Anthropic）：

1. 安装该集成专属依赖：`pip install -r tests/integrations/openai/requirements.txt`（以 OpenAI 为例）。
2. 以环境变量或按测试设置的方式配置该集成所需的 API key。
3. 运行对应的集成测试：`python3 -m pytest tests/integrations/openai/`（以 OpenAI 为例）。

### 6. 运行 Linter

确保代码符合我们的 lint 标准：

```bash wordWrap
cd "$(git rev-parse --show-toplevel)"
make precommit
```

### 7. 更新文档（如适用）

如果你的改动影响面向外部的公开方法、参数或 docstring，请同时更新文档。有关如何更新 Python SDK 参考文档（Sphinx），请参阅[文档贡献指南](documentation.md)。

### 8. 提交 Pull Request

当所有测试与检查通过，且相关文档已更新后，提交你的改动并向 `comet-ml/opik` 仓库的 `main` 分支发起 Pull Request。请清晰描述你的改动，并链接相关 issue。