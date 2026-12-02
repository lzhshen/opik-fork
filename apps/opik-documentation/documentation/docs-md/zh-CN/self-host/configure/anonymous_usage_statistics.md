> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 匿名使用统计

Opik 包含一个系统，可选择性地发送关于 Opik 平台使用情况的匿名、非敏感、不含个人身份信息的报告。这些信息用于帮助我们了解 Opik 平台的使用方式，并识别可改进之处。

匿名使用统计上报默认开启。你可以将 `OPIK_USAGE_REPORT_ENABLED` 环境变量设置为 `false` 来关闭。

## 收集哪些数据？

开启使用统计上报后，报告由一个由 Opik 团队运行和维护的服务器收集。每个运行中的 Opik 服务器每天发送一次报告。

使用统计包含以下信息：

* 关于 Opik 服务器版本的信息：
  * 一个随机生成的、对 Opik 服务器实例唯一的 ID，例如 `bdc47d37-2256-4604-a31e-18a34567cad1`
  * Opik 服务器版本，例如 `0.1.7`
* 关于 Opik 用户的信息：这与自托管部署无关，因为自托管没有用户管理功能。
  * 用户总数
  * 每日用户数
* 关于 Opik 客户端的信息：
  * 已连接到 Opik 服务器的不同 SDK 客户端数量
  * 已打开 Opik UI 的不同浏览器数量
* 关于 Opik 使用情况的每日上报信息：
  * 创建的 Trace 数量
  * 创建的实验数量
  * 创建的数据集数量

不会收集任何个人身份信息，也不会向 Opik 团队发送任何用户数据。发送给 Opik 团队的事件负载遵循以下格式：

```json wordWrap
{
  "anonymous_id": "bdc47d37-2256-4604-a31e-18a34567cad1",
  "event_type": "opik_os_statistics_be",
  "event_properties": {
    "opik_app_version": "0.1.7",
    "total_users": "1",
    "daily_users": "1",
    "daily_traces": "123",
    "daily_experiments": "123",
    "daily_datasets": "123",
    "total_sdk_clients": "12",
    "total_ui_clients": "4"
  }
}
```