> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 通过 MDM 部署 macOS 应用

macOS 应用是实现全面覆盖的推广路径：它会捕获机器上的每一位 Claude Code 用户，无论他们在 CLI 中工作，还是在 Claude 桌面应用的 Code 标签页中工作。开发者保持与之前完全一样的工作方式——无需更改基础 URL，无需环境变量，也无需在智能体中安装任何东西。应用仍然能看到流量。

## 工作原理

一切都发生在开发者机器上。应用以菜单栏应用的形式运行，并带有一个网络扩展，macOS 会把编码智能体的流量交给该扩展。该扩展充当本地 MITM（中间人）：它在设备上终止 TLS 以读取每次调用，然后以完整证书校验重新加密地转发给 Anthropic 或你的 LLM 网关，内容不变：

![macOS 应用数据流：MDM 将应用及其配置描述文件交付到受管理的 Mac，macOS 将 Claude Code 流量分流到应用网络扩展，调用在重新加密后转发到 Anthropic API 或配置的网关，仅含元数据的 Span 发送到 Opik](../../../_assets/images/740015a1fd24-macos-app-flow.svg)

落入 Opik 的数据与插件产生的相同。不同之处在于流量是如何被看到的：

|                       | 插件（代理）                     | macOS 应用（扩展）                                 |
| --------------------- | -------------------------------- | -------------------------------------------------- |
| 流量如何到达          | 智能体被指向本地端口             | 操作系统分流连接                                   |
| 捕获范围              | Claude Code CLI                  | CLI **以及** Claude 桌面应用的 Code 标签页         |
| 配置触及              | 智能体的设置                     | 仅证书信任，由应用设置                             |
| 交付方式              | MDM 或 Claude 托管设置           | MDM                                                |
| TLS                   | 不拦截                           | 本地终止                                           |
| 平台                  | macOS、Linux、Windows            | 仅 macOS                                           |

> **注意**
>
> **插件是我们推荐的路径。** 它更简单——没有系统扩展、没有证书、没有 TLS 拦截——并且可在 macOS、Linux 和 Windows 上运行。它的局限是覆盖范围：它捕获的是 Claude Code **CLI**，而不是 Claude 桌面应用。当你希望把 Cost Intelligence 推广给所有用户（包括在 Claude 桌面应用 Code 标签页中工作的人）时，请选择 macOS 应用。

### Claude 桌面应用中捕获什么

Claude 桌面应用有三个界面。macOS 应用捕获的是运行 Claude Code 的那个：

| 界面          | 是否捕获                  |
| ------------- | ------------------------- |
| **Code** 标签页 | 是，作为 Claude Code 用量 |
| **Chat**      | 否                        |
| **Cowork**    | 否                        |

Cost Intelligence 上报 Claude Code 用量，因此 Chat 和 Cowork 不在范围内，不会记录它们的任何内容。

> **注意**
>
> 只记录捕获开始后建立的连接。如果安装 macOS 应用时 Claude 桌面应用已经打开，请退出并重新打开它。

## 通过 MDM 部署

七个步骤，用你已经在运行的 MDM（Jamf、Kandji、Intune、JumpCloud）交付。顺序很重要：配置描述文件在应用之前下发，登录项描述文件在应用之后下发。

开始之前，请确认你已具备：

* 每台目标 Mac 上为 **macOS 15 或更高版本**。应用无法在更早的版本上运行。
* **Mac 已加入你的 MDM**，并拥有有效的 Apple 推送证书。下面的描述文件只有在由 MDM 推送时才被接受，若推送证书已过期，它们会一直排队，永远到不了 Mac。
* **访问组织中 Opik 的 AI Spend 工作区**的权限，以创建注册令牌。
* **每台 Mac 用户的工作邮箱。** 一台 Mac 以某个人的邮箱注册，其支出就记在该名下。

### 创建注册令牌

在 Opik 中打开你的 AI Spend 工作区，前往 **Enrollment tokens**，然后选择 **Create token**。立即复制该令牌：它以 `opik_cipx_et_` 开头，而该对话框是唯一一次完整显示它的地方。

一个令牌服务于整个设备群。每台 Mac 使用它注册一次，然后获得自己的凭据，保存在 Keychain 中并由其自行续期。

> **注意**
>
> 请在 Mac 将要发送数据的那个 Opik 部署中，并从 AI Spend 工作区创建令牌。来自其他部署的令牌不会被识别，它注册的 Mac 会上报到创建它的那个工作区。

### 推送配置描述文件

将配置描述文件以设备级别推送到每台目标 Mac。它完成三项工作：

* 它预批准系统扩展，因此激活是**静默的**。
* 它安装代理配置，因此不会询问用户是否允许。
* 它强制应用设置，因此用户无法在应用中更改它们。

下面的示例是一个包含全部三个负载的文件。有些 MDM 可以直接接受它，有些则要求你在单独的表单中输入各负载；[高级](#高级)中的按 MDM 表格说明了是哪种。无论哪种方式，这三者都保持在设备级别。

在安装应用之前推送它。在没有描述文件的情况下启动的应用会向用户显示两个批准提示。

#### 查看示例配置描述文件

**`opik-cipx-app.mobileconfig`**

```xml title="opik-cipx-app.mobileconfig" wordWrap
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>PayloadDisplayName</key>
  <string>Opik Cost Intelligence</string>
  <key>PayloadIdentifier</key>
  <string>com.comet.opik-cipx-app.managed</string>
  <key>PayloadType</key>
  <string>Configuration</string>
  <key>PayloadScope</key>
  <string>System</string>
  <key>PayloadUUID</key>
  <string>8A7B0C64-1D2E-4F35-9B86-3C5A7D9E0F12</string>
  <key>PayloadVersion</key>
  <integer>1</integer>
  <key>PayloadContent</key>
  <array>
    <!-- Job 1: pre-approve the system extension (silent activation) -->
    <dict>
      <key>PayloadType</key>
      <string>com.apple.system-extension-policy</string>
      <key>PayloadIdentifier</key>
      <string>com.comet.opik-cipx-app.managed.sysext</string>
      <key>PayloadUUID</key>
      <string>2F4E6A18-9C3B-4D07-8E51-B6A0D2C48F93</string>
      <key>PayloadVersion</key>
      <integer>1</integer>
      <key>AllowedSystemExtensions</key>
      <dict>
        <!-- Comet's Apple developer team ID -->
        <key>XXXXXXXXXX</key>
        <array>
          <string>com.comet.opik-cipx-app.neprovider</string>
        </array>
      </dict>
    </dict>
    <!-- Job 2: install the proxy configuration (no "Add Proxy Configurations" prompt) -->
    <dict>
      <key>PayloadType</key>
      <string>com.apple.vpn.managed</string>
      <key>PayloadIdentifier</key>
      <string>com.comet.opik-cipx-app.managed.proxyconfig</string>
      <key>PayloadUUID</key>
      <string>EEAE409B-D3E5-4EA9-BD31-C187E64558AE</string>
      <key>PayloadVersion</key>
      <integer>1</integer>
      <key>UserDefinedName</key>
      <string>opik-cipx cost interceptor</string>
      <key>VPNType</key>
      <string>TransparentProxy</string>
      <key>VPNSubType</key>
      <string>com.comet.opik-cipx-app</string>
      <key>TransparentProxy</key>
      <dict>
        <key>AuthenticationMethod</key>
        <string>Password</string>
        <key>ProviderType</key>
        <string>app-proxy</string>
        <key>ProviderBundleIdentifier</key>
        <string>com.comet.opik-cipx-app.neprovider</string>
        <!-- The extension's designated requirement; XXXXXXXXXX is the same team ID -->
        <key>ProviderDesignatedRequirement</key>
        <string>anchor apple generic and identifier "com.comet.opik-cipx-app.neprovider" and (certificate leaf[field.1.2.840.113635.100.6.1.9] /* exists */ or certificate 1[field.1.2.840.113635.100.6.2.6] /* exists */ and certificate leaf[field.1.2.840.113635.100.6.1.13] /* exists */ and certificate leaf[subject.OU] = XXXXXXXXXX)</string>
        <key>RemoteAddress</key>
        <string>opik-cipx</string>
      </dict>
    </dict>
    <!-- Job 3: force the app's settings -->
    <dict>
      <key>PayloadType</key>
      <string>com.apple.ManagedClient.preferences</string>
      <key>PayloadIdentifier</key>
      <string>com.comet.opik-cipx-app.managed.settings</string>
      <key>PayloadUUID</key>
      <string>5D1C8B72-0A94-4E6F-B3D8-7E29C4A61F05</string>
      <key>PayloadVersion</key>
      <integer>1</integer>
      <key>PayloadContent</key>
      <dict>
        <key>com.comet.opik-cipx-app</key>
        <dict>
          <key>Forced</key>
          <array>
            <dict>
              <key>mcx_preference_settings</key>
              <dict>
                <key>Cipx.isEnabled</key>
                <true/>
                <key>Settings.startAtLogin</key>
                <true/>
                <key>Settings.allowExtensionUninstall</key>
                <false/>
                <key>Settings.enableViewer</key>
                <false/>
                <key>Settings.enableAdmin</key>
                <false/>
                <key>Settings.enabledHarnesses</key>
                <array>
                  <string>com.anthropic.claude-code</string>
                </array>
              </dict>
            </dict>
          </array>
        </dict>
      </dict>
    </dict>
  </array>
</dict>
</plist>
```

团队 ID、扩展标识符和指定要求必须与发布的应用程序相匹配。你可以从下一步下载的应用中读取它们：

```bash wordWrap
codesign -dv "Opik CIPX.app" 2>&1 | grep TeamIdentifier
codesign -dr - "Opik CIPX.app/Contents/Library/SystemExtensions/com.comet.opik-cipx-app.neprovider.systemextension"
```

或者发送邮件至 [sales@comet.com](mailto:sales@comet.com) 获取已填写、可直接推送的描述文件。

每个负载、描述文件校验以及按 MDM 的上传路径都在下面的[高级](#高级)中。

### 安装应用

从[发布页面](https://github.com/comet-ml/cost-intelligence-proxy/releases)下载 `opik-cipx-v<version>.zip`。其中包含已公证的 `Opik CIPX.app`，它内嵌了扩展和捕获引擎，因此无需安装其他任何东西。

使用你 MDM 的应用部署功能，或以 root 运行的脚本，将应用交付到 `/Applications`。发布物是 zip 归档而不是安装包，因此如果你的 MDM 只接受安装包，请先将应用包装成安装包。下方[高级](#高级)中有一个示例脚本。

应用不会自行更新。要将设备群迁移到更新的版本，请以同样的方式交付新的应用包。

### 为每台 Mac 进行配置

为每位用户在 `~/.opik-cipx-mac/config.toml` 交付一个文件。它携带 Mac 注册所需的两个值：令牌和用户邮箱：

```toml wordWrap
[opik]
base_url         = "https://www.comet.com/opik/api"
enrollment_token = "<enrollment token>"
user_email       = "<this user's work email>"

[capture]
capture_content = false
```

令牌在每台 Mac 上都相同，而邮箱在每台 Mac 上都不同。如果你的 MDM 能将每用户变量替换到描述文件中，你可以通过第二个用户级描述文件交付邮箱，并从文件中省略 `user_email`。参见[高级](#高级)中的*设置每台 Mac 的邮箱*。

该文件落在用户主目录中。以 root 运行的 MDM 脚本必须找到已登录用户，并以该用户身份写入文件，文件权限为 `0600`，目录权限为 `0700`。不要以 root 写入后再更改所有者：以 root 写入用户控制的目录会跟随放置在那里的符号链接。

> **警告**
>
> 在应用首次启动之前写入该文件。捕获引擎只在启动时读取它，因此之后到达或更改的文件会在引擎下次启动时生效。要立即应用更改，请重启引擎：
> `sudo launchctl kickstart -k gui/<uid>/com.comet.opik-cipx.engine`，其中 `<uid>` 是该用户的数字 ID。

### 启动应用一次

应用必须在已登录用户的会话中运行一次。任何打开方式都可以，包括用户自己打开。要在不打扰用户的情况下完成，可以让安装应用的脚本替他们打开：

```bash wordWrap
launchctl asuser "$(id -u <username>)" open "/Applications/Opik CIPX.app"
```

此后应用会自行处理一切：它激活扩展、启动捕获、注册 Mac，并注册一个登录项，使捕获在重启后仍然有效。在描述文件就位的情况下，扩展和代理配置会无提示地激活。用户可能会被要求一次信任应用证书；参见[高级](#高级)中的*证书信任*。

### 锁定捕获为开启

配置描述文件固定了应用内的捕获设置，但用户仍可在 *System Settings → General → Login Items & Extensions* 中关闭应用的后台项，从而停止捕获引擎。请推送第二个独立的描述文件来管理应用的登录项。它会使该开关变灰，并堵住停止捕获的最后一条途径。

请在安装应用**之后**推送这个描述文件。如果该描述文件先到达 Mac，开关就不会被锁定。

#### 查看示例登录项描述文件

**`opik-cipx-login-items.mobileconfig`**

```xml title="opik-cipx-login-items.mobileconfig" wordWrap
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>PayloadDisplayName</key>
  <string>Opik Cost Intelligence - Login Items</string>
  <key>PayloadIdentifier</key>
  <string>com.comet.opik-cipx-app.loginitems</string>
  <key>PayloadType</key>
  <string>Configuration</string>
  <key>PayloadScope</key>
  <string>System</string>
  <key>PayloadUUID</key>
  <string>3F2A1B0C-9D8E-4756-8493-2C1D0E9F8A7B</string>
  <key>PayloadVersion</key>
  <integer>1</integer>
  <key>PayloadContent</key>
  <array>
    <dict>
      <key>PayloadType</key>
      <string>com.apple.servicemanagement</string>
      <key>PayloadIdentifier</key>
      <string>com.comet.opik-cipx-app.loginitems.servicemanagement</string>
      <key>PayloadUUID</key>
      <string>7C6B5A49-3827-4160-9E5D-4A3B2C1D0E9F</string>
      <key>PayloadVersion</key>
      <integer>1</integer>
      <key>Rules</key>
      <array>
        <dict>
          <key>RuleType</key>
          <string>TeamIdentifier</string>
          <!-- Comet's Apple developer team ID, as in the first profile -->
          <key>RuleValue</key>
          <string>XXXXXXXXXX</string>
          <key>Comment</key>
          <string>Lock Opik Cost Intelligence background items on</string>
        </dict>
      </array>
    </dict>
  </array>
</dict>
</plist>
```

### 验证

在 Opik 中，打开你的 AI Spend 工作区中的 **Devices**。它列出每台已注册的 Mac，以及其用户、状态和最近一次发送数据的时间：

* 列表中出现的 Mac 表示已完成注册。
* **Last ingested** 下显示较近的时间，表示该 Mac 的用量正在到达。自注册以来无人使用过的 Mac 还没有可发送的内容，因此请先让其用户运行一个提示词。

这才是关键的检查。应用有意设计为故障开放（fail-open），因此缺少令牌或邮箱的 Mac 对用户来说看起来完全健康，却什么都不捕获。

#### 如果某台 Mac 不在列表中

在该 Mac 上，依次检查每个步骤：

```bash wordWrap
ls "/Library/Managed Preferences/com.comet.opik-cipx-app.plist"   # profile arrived
systemextensionsctl list | grep opik-cipx                         # extension activated
ls -l ~/.opik-cipx-mac/config.toml                                # token and email were delivered
```

应用还会在 *Settings → Account → This Device* 下显示其注册状态。

## 高级

### 配置描述文件详解

该描述文件携带三个承担不同任务的负载。三者都是设备级别。系统扩展和代理负载没有每用户形式，因此不得移入用户级描述文件。

**预批准系统扩展。** `com.apple.system-extension-policy` 负载将捕获扩展加入允许列表，使其静默激活：开发者永远不会看到 *System Settings → General → Login Items & Extensions → Network Extensions* 批准关卡。此负载**仅在描述文件由设备已加入的 MDM 推送时**才被接受。手动安装该描述文件会导致整个描述文件失败，因此强制设置也不会落地。在没有 MDM 的测试机器上，移除此负载和代理负载，安装其余部分，并手动批准扩展。

**安装代理配置。** 批准扩展是一道同意关卡，保存代理配置是第二道：如果没有辅助，每位用户在首次启用捕获时都会看到 *"Opik CIPX" Would Like to Add Proxy Configurations*。`com.apple.vpn.managed` 类型的 `TransparentProxy` 负载让 MDM 代为安装该配置，应用会采用它。`AuthenticationMethod` 必须存在：没有它，macOS 会拒绝整个描述文件。

**强制应用设置。** 托管偏好负载会写入应用的偏好域 `com.comet.opik-cipx-app`。强制值优先于用户设置的任何内容，并且应用设置窗口中相应的控件会被禁用，并带有「Managed by your organization」说明。

| 键                                 | 类型       | 推荐值                          | 原因                                                                                                                            |
| ---------------------------------- | ---------- | ------------------------------- | ------------------------------------------------------------------------------------------------------------------------------ |
| `Cipx.isEnabled`                   | Boolean    | `true`                          | 主捕获开关；也驱动自动激活                                                                                                      |
| `Settings.enableViewer`            | Boolean    | `false`                         | 本地调试仪表盘；在设备群中没有位置                                                                                              |
| `Settings.enableAdmin`             | Boolean    | `false`                         | 本地控制端点                                                                                                                    |
| `Settings.startAtLogin`            | Boolean    | `true`                          | 捕获在注销和重启后仍然有效                                                                                                      |
| `Settings.allowExtensionUninstall` | Boolean    | `false`                         | 对用户隐藏卸载操作                                                                                                              |
| `Settings.enabledHarnesses`        | Array      | `["com.anthropic.claude-code"]` | 要捕获哪些客户端，按代码签名 ID                                                                                                 |
| `Settings.engineEnvironment`       | Dictionary | 可选                            | 捕获引擎的额外设置，值为字符串。参见下方的*设置每台 Mac 的邮箱*和*注册与凭据*                                                     |

推送前先校验描述文件，因为格式错误的负载会被某些 MDM 静默忽略：

```bash wordWrap
plutil -lint opik-cipx-app.mobileconfig    # must print "OK"
```

在 Mac 上，从托管层读取强制值。读取应用自己的域会显示用户的值，使有效的描述文件看起来被忽略了：

```bash wordWrap
defaults read "/Library/Managed Preferences/com.comet.opik-cipx-app"
```

在每个 MDM 中的位置：

| MDM           | 路径                                                                                                                                                                                                                          |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Jamf Pro**  | 两个计算机级描述文件。设置：Configuration Profile → Application & Custom Settings → External Applications；域 `com.comet.opik-cipx-app`。系统扩展和代理负载：第二个计算机级描述文件。 |
| **Kandji**    | Library → Custom Profile → 上传 `.mobileconfig`                                                                                                                                                                              |
| **Intune**    | Devices → macOS → Configuration profile → Preference file；域 `com.comet.opik-cipx-app`                                                                                                                                      |
| **JumpCloud** | Custom macOS MDM Profile (Policy) → 粘贴 `.mobileconfig`。将策略绑定到设备组。                                                                                                                                                |

### 注册与凭据

应用不使用共享 API 密钥。你分发一个**注册令牌**，每台 Mac 将其连同其用户邮箱一起换取属于自己的凭据。该凭据保存在 Mac 的 Keychain 中，由应用续期，并且只能读取该 Mac 记录的内容。

运行设备群的几个后果：

* **轮换就是换新令牌。** 创建令牌不会使更早的令牌失效，因此仍在等待新值的 Mac 会继续注册。一旦新令牌已全面部署，就在 **Enrollment tokens** 页面停用旧令牌。
* **已注册的 Mac 不受轮换影响。** Mac 只读取一次注册令牌。此后它使用并续期自己的凭据。
* **移除 Mac。** **Devices** 页面列出每台已注册的 Mac，并允许你撤销其中一台。

令牌以两种方式之一到达引擎：

* **每用户文件** `~/.opik-cipx-mac/config.toml`，如上面的步骤所述。该文件仅其用户可读，这也是它成为推荐途径的原因。
* **配置描述文件**，作为 `Settings.engineEnvironment` 中的 `OPIK_CIPX_ENROLLMENT_TOKEN`。这不需要脚本，但描述文件不是密钥存储：它落在 `/Library/Managed Preferences/`，每位本地用户都可读。描述文件中的值优先于文件。

Opik 地址的工作方式相同：文件中的 `base_url`，或 `Settings.engineEnvironment` 中的 `OPIK_CIPX_BASE_URL`。

### 设置每台 Mac 的邮箱

注册需要 Mac 使用者的邮箱。这是此设置中唯一因 Mac 而异的值，而配置描述文件是静态文件：macOS 在安装时不会替换任何内容。请选择你的 MDM 支持的途径：

* **你的 MDM 会替换每用户变量**（Jamf Pro `$EMAIL`、Kandji `$EMAIL`、Intune `{{mail}}`）。保持主描述文件不变，在第二个小描述文件中交付邮箱。其针对 `com.comet.opik-cipx-app` 的托管偏好负载强制设置这一个键：

  ```xml wordWrap
  <key>Settings.engineEnvironment</key>
  <dict>
    <key>OPIK_CIPX_USER_EMAIL</key>
    <string>$EMAIL</string>
  </dict>
  ```

  分配此描述文件，使变量解析为 Mac 的用户。在 Jamf Pro 中，这意味着将描述文件的级别设为 User。为它指定自己的 `PayloadIdentifier` 和 `PayloadUUID`。

  macOS 会逐键合并两个描述文件，而 `Settings.engineEnvironment` 是一个键。如果你在某个描述文件中设置了其他引擎值，例如 `OPIK_CIPX_BASE_URL`，请将它们放在同一个字典中，而不是主描述文件中。

  推广前先检查一台 Mac：应用的 *Settings → Account* 会显示它收到的地址。如果变量未被替换，Mac 会把变量名当作文本接收，应用会将其视为无效地址而拒绝，该 Mac 就不会注册。

* **你的 MDM 只交付设备级描述文件**（JumpCloud）。在配置脚本中将 `user_email` 写入每台 Mac 的 `config.toml`。脚本需要一种方式知道它运行在谁的 Mac 上，例如从 MDM 的设备 ID 到用户邮箱的查找表。

不要将单一字面地址放入分发给多台 Mac 的描述文件中。否则每台 Mac 都会以那一个人的身份注册。

应用在注册前会检查地址。若地址缺失或格式错误，Mac 不会注册，且 *Settings → Account → This Device* 会将其报告为未配置。

### 示例安装脚本

适用于以 root 运行脚本的 MDM 的脚本。它会等待配置描述文件、在应用缺失时安装它、在每用户文件缺失时写入它，并为已登录用户打开应用。它可以安全地重复运行。请将注册令牌排除在保存的脚本之外。存储不含真实值的脚本，让 MDM 在运行时提供它们，并且不要在脚本输出中打印它们。任何持有该令牌的人都可以将设备注册到你的工作区，因此仓库或工单中一份填写完整的副本就是泄露的凭据。

值的到达方式取决于 MDM：

* **MDM 将变量替换到脚本文本中**（JumpCloud 命令变量）。将变量放在占位符所在的位置。
* **MDM 以参数形式传入参数**（Jamf Pro，第一个空闲参数是 `$4`）。不会向脚本文本替换任何内容，因此将占位符行替换为 `TOKEN="${4:-}"`。脚本参数对策略覆盖的每台 Mac 都相同，因此请设置 `EMAIL=""`，并通过*设置每台 Mac 的邮箱*中的用户级描述文件交付邮箱。

**`install-opik-cipx.sh`**

```bash title="install-opik-cipx.sh" wordWrap
#!/bin/bash
# Run as root. Installs Opik CIPX for the user logged in at the console.
set -u
export LC_ALL=C
VERSION="<release version, for example 0.0.91>"
# Supplied by your MDM when the script runs. Never save real values here.
TOKEN="<enrollment token variable>"
# This Mac's user. Leave empty when a profile delivers the email instead.
EMAIL="<user email variable>"
APP="/Applications/Opik CIPX.app"

# Accept only a plain token and a plain address. This stops a placeholder the MDM
# did not fill in, and any value that would break out of the TOML strings below.
case "$TOKEN" in opik_cipx_et_?*) ;; *) echo "enrollment token missing or not substituted"; exit 1;; esac
case "$TOKEN" in *[!A-Za-z0-9_-]*) echo "unexpected character in the enrollment token"; exit 1;; esac
if [ -n "$EMAIL" ]; then
  case "$EMAIL" in *[!A-Za-z0-9._%+@-]*|*@*@*) echo "unexpected character in the email"; exit 1;; esac
  case "$EMAIL" in ?*@?*.?*) ;; *) echo "email not substituted, or not an address"; exit 1;; esac
fi

CONSOLE_USER="$(/usr/bin/stat -f%Su /dev/console)"
case "$CONSOLE_USER" in root|_mbsetupuser|"") echo "no user logged in"; exit 0;; esac
USER_ID="$(/usr/bin/id -u "$CONSOLE_USER")"
USER_HOME="$(/usr/bin/dscl . -read "/Users/$CONSOLE_USER" NFSHomeDirectory | /usr/bin/awk '{print $2}')"

# Without the profile, the first launch would prompt the user.
[ -f "/Library/Managed Preferences/com.comet.opik-cipx-app.plist" ] || { echo "profile not installed yet"; exit 0; }

CHANGED=no

# Install the app, unless something else already delivered it.
if [ ! -d "$APP" ]; then
  WORK="$(/usr/bin/mktemp -d)"; trap '/bin/rm -rf "$WORK"' EXIT
  /usr/bin/curl -fsSL --retry 3 -o "$WORK/app.zip" \
    "https://github.com/comet-ml/cost-intelligence-proxy/releases/download/v${VERSION}/opik-cipx-v${VERSION}.zip" || exit 1
  /usr/bin/ditto -x -k "$WORK/app.zip" "$WORK/app"
  /usr/sbin/spctl -a -t exec "$WORK/app/Opik CIPX.app" || { echo "notarization check failed"; exit 1; }

  /usr/bin/ditto "$WORK/app/Opik CIPX.app" "$APP"
  /usr/sbin/chown -R root:wheel "$APP"
  /usr/bin/xattr -dr com.apple.quarantine "$APP" 2>/dev/null || true
  CHANGED=yes
fi

# Provision this user, also when the app was already there. The file is written
# as the user and never as root: a root write into a directory the user controls
# would follow a symlink placed there.
CONFIG_DIR="$USER_HOME/.opik-cipx-mac"
if [ ! -f "$CONFIG_DIR/config.toml" ]; then
  {
    echo '[opik]'
    echo 'base_url         = "https://www.comet.com/opik/api"'
    echo "enrollment_token = \"$TOKEN\""
    [ -n "$EMAIL" ] && echo "user_email       = \"$EMAIL\""
    echo
    echo '[capture]'
    echo 'capture_content = false'
  } | /usr/bin/sudo -u "$CONSOLE_USER" /bin/sh -c \
      'umask 077; /bin/mkdir -p "$1" && /bin/cat > "$1/config.toml"' sh "$CONFIG_DIR" \
    || { echo "could not write config.toml"; exit 1; }
  CHANGED=yes
fi

[ "$CHANGED" = yes ] || { echo "nothing to do"; exit 0; }

# The engine reads the file only when it starts, so restart it if it is running.
/bin/launchctl kickstart -k "gui/$USER_ID/com.comet.opik-cipx.engine" 2>/dev/null || true
/bin/launchctl asuser "$USER_ID" /usr/bin/open "$APP"
```

请按计划或在签到（check-in）时运行它，而不是只运行一次：离线、无人登录或尚未收到描述文件的 Mac 会在之后的运行中被补上。在已安装应用的 Mac 上登录的第二个人，以及你的 MDM 以其他方式安装了应用的 Mac，也会被覆盖。

要更新已安装的 Mac，请退出应用，以同样的方式替换应用包，重启引擎并再次打开应用。

### 激活与首次启动

首次启动时，应用会激活系统扩展、启动捕获引擎、启用代理配置，并注册一个登录项，使捕获在每次重启后恢复。引擎还会自动将你组织的[成本策略](../roll-out-cost-policies.md)应用到该机器。

激活是故障安全的：链条中的任何错误都会将捕获重新关闭，而不是留下一个半配置的代理。

触发首次启动的方式，按优先顺序：

1. 安装包 postinstall 脚本，在已登录用户的会话中打开应用。
2. 随应用一起交付的 LaunchAgent。这也能覆盖安装时未登录的用户。
3. MDM 的「以当前用户运行」脚本。

### 数据路径详解

图中四个编号步骤的完整说明：

1. **开发者照常工作。** 他们从 CLI 或 Claude 桌面应用的 Code 标签页向 Claude Code 发送提示词。两者都没有被配置、没有被指向代理，也不知道应用的存在。
2. **macOS 将智能体的 API 调用分流到应用。** 系统扩展在设备上终止 TLS，使应用能读取每次调用并归属其成本——该拦截只在设备上进行，从不离开机器。
3. **调用原样转发。** 应用打开自己的 TLS 连接——默认连接 Anthropic API，或配置了 LLM 网关时连接你的网关——并进行完整证书校验，原封不动地传递请求和响应。
4. **元数据在一旁发送到 Opik。** 计数、成本和结构——[绝不包含内容](../data-privacy-security.md)——异步发送到你的 Opik 工作区。这条旁路从不位于开发者和模型之间：即使其中任何环节失败，智能体仍可继续工作。

### 证书信任

要分类流量而不只是统计字节数，扩展在本地终止 TLS，这意味着客户端必须信任拦截证书。

默认情况下，证书颁发机构**按设备**生成，其私钥由硬件支持且不可导出。这是有意为之：不存在设备群范围的共享拦截密钥，因此攻陷一台设备不会危及整个设备群。信任在生成它的设备上建立，用户用登录密码或 Touch ID 确认一次。

对于完全无提示的推广，应用也可以在你组织拥有的证书链下签名：一个根证书，你生成一次并通过 MDM 的证书负载推送到每台 Mac；以及由它签发、随应用一起交付的签名证书。同时拥有两者的 Mac 会使用你的证书链；不拥有的 Mac 会回退到自己的每设备证书颁发机构，因此在设置过程中不会有任何东西被阻塞。发送邮件至 [sales@comet.com](mailto:sales@comet.com) 进行设置。

在两种情况下，证书颁发机构都带有约束，将其限制在特定的模型提供商主机名上，因此即使是完全受信任的颁发机构也无法为任何其他域背书。这值得在安全评审早期提出，因为正是这一属性使本地终止站得住脚。

### 卸载

```bash wordWrap
# Remove both profiles (settings and login items) via your MDM, or:
sudo profiles remove -identifier com.comet.opik-cipx-app.managed

# Tear down cleanly, then remove the app
open -a "/Applications/Opik CIPX.app" --args disable
sudo rm -rf "/Applications/Opik CIPX.app"

# Local state, including the per-device certificate
rm -rf ~/.opik-cipx-mac ~/Library/Application\ Support/opik-cipx
```

不先禁用就移除应用会留下孤立的系统扩展注册，因此请优先执行 `disable` 步骤。

然后在你 AI Spend 工作区的 **Devices** 页面撤销该 Mac，使其凭据不再可用。

## 后续步骤

[降低编码智能体支出](../reduce-agent-spend.md)

把数据转化为更低的账单。

[安装概览](overview.md)

比较各推广路径并查看数据清单。