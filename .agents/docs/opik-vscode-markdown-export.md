# Opik VSCode 本地 Markdown 导出检查

## 输出

- 目录：`apps/opik-documentation/documentation/docs-md/`
- 阅读入口：`apps/opik-documentation/documentation/docs-md/home.md`
- 原始目录：`apps/opik-documentation/documentation/fern/docs-v2/`，未修改。
- 来源：Opik 已发布文档站的逐页 Markdown 输出；当前环境无 Fern 登录凭据，因此未使用需要认证的 `fern docs export`。项目的 Fern CLI 版本和发布配置未修改。
- 规模：370 个 Markdown 页面、293 个唯一图片文件，总目录约 66 MiB。

## 内部链接检查

使用独立的 `markdown-it-py` CommonMark 解析器检查全部 370 个导出页面：

- 本地文档链接：1,251 个，全部指向存在的相对 `.md` 文件。
- 页内锚点链接：113 个，保持原样。
- 外部链接：709 个。
- 其他协议链接：13 个。
- 保留在线的 Opik 文档链接：75 个，均没有对应的 `docs-v2` MDX：
  - Python SDK Sphinx 页面 63 个；
  - Changelog 索引 5 个；
  - REST API 生成页面 5 个；
  - `llms.txt` 和 `llms-full.txt` 索引各 1 个。
- 3 个指向官网重定向地址、但实际存在本地文档的链接已改为相对路径。
- 缺失本地目标、逃逸导出目录、可本地化却仍指向官网的链接：0。

## 图片检查

- 图片引用：317 个，全部使用导出目录内的相对路径。
- 唯一图片：293 个，全部下载并验证。
- 格式：249 WebP、26 PNG、10 SVG、8 GIF；均为 VSCode Markdown 预览支持的格式。
- WebP/PNG/GIF 使用 Pillow 全量解码验证，SVG 检查 SVG 内容。
- Quickstart 的 1600×900 WebP 图片已额外进行实际读取和视觉检查。
- 远程图片引用、缺失图片、不可解码图片：0。

## VSCode 使用

1. 在 VSCode 中打开 `apps/opik-documentation/documentation/docs-md/home.md`。
2. 按 `Ctrl+Shift+V` 打开 Markdown 预览。
3. 在预览中点击相对文档链接即可继续浏览；图片从 `_assets/images/` 本地加载。

本次只导出 `docs-v2` 对应的文档，不包含由 OpenAPI 自动生成的 348 个 REST endpoint 页面，也不包含独立 Sphinx Python SDK Reference；这些链接保留为在线链接。
