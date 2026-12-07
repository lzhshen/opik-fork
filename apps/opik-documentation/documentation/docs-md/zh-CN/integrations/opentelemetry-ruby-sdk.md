> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenTelemetry Ruby SDK

## 与 Opik 集成

截至目前，`Opik` 并未提供 Ruby SDK。不过，你可以使用 Opik 的 OpenTelemetry 集成将遥测数据发送到 Opik。

## Opik 配置

你可以通过配置以下依赖项，让应用使用 OpenTelemetry SDK：

```ruby wordWrap
# gemfile
# ... other gems

gem 'opentelemetry-sdk'
gem 'opentelemetry-exporter-otlp'
gem 'opentelemetry-instrumentation-all'
```

接下来，你需要配置 OpenTelemetry SDK，并将其设置为使用 Opik 作为 trace 后端。

```ruby wordWrap
# opentelemetry_config.rb
require 'opentelemetry/sdk'
require 'opentelemetry/exporter/otlp'
require 'opentelemetry/instrumentation/all'

module OpenTelemetryConfig
  def self.configure

    # This is the url for the Opik API endpoint for Otel traces
    opik_endpoint = ENV.fetch('OPIK_OTEL_TRACES_ENDPOINT', 'https://www.comet.com/opik/api/v1/private/otel/v1/traces')
    # Here you can set the Opik API key, project name and workspace name
    # Set any default values but make sure to set them correctly in your environment variables
    opik_api_key = ENV.fetch('OPIK_API_KEY', '<any-api-key-value>')
    opik_project_name = ENV.fetch('OPIK_PROJECT_NAME', '<any-project-name-value>')
    opik_workspace_name = ENV.fetch('OPIK_COMET_WORKSPACE', '<default-workspace>')

    # This is very important, you need to set the headers for the Opik API calls to be able to authenticate against Opik
    otlp_headers = {
      'Authorization' => opik_api_key,
      'projectName' => opik_project_name,
      'Comet-Workspace' => opik_workspace_name
    }

    # Configure the exporter to use the Opik API endpoint and headers
    ENV['OTEL_EXPORTER_OTLP_PROTOCOL'] = 'http/protobuf' # Use the OTLP HTTP/Protobuf protocol
    ENV['OTEL_EXPORTER_OTLP_TRACES_ENDPOINT'] = opik_endpoint
    ENV['OTEL_EXPORTER_OTLP_TRACES_HEADERS'] = otlp_headers.map { |k, v| "#{k}=#{v}" }.join(',')

    OpenTelemetry::SDK.configure do |c|
      c.service_name = opik_project_name
      c.use_all # Enable automatic instrumentation for common libraries
    end
  end
end

OpenTelemetryConfig.configure
```

## 使用

配置完成后，你就可以在应用中使用 OpenTelemetry SDK 了。下面的示例演示如何创建一个简单的 trace 和 Span：

```ruby wordWrap
# app.rb
require_relative './opentelemetry_config'

require 'net/http'
require 'uri'
require 'json'

TRACER = OpenTelemetry.tracer_provider.tracer('opik-tracer', '1.0.0')

uri = URI("https://jsonplaceholder.typicode.com/posts/1")

# Create a trace and spans via OpenTelemetry instrumentation
TRACER.in_span('JSONPlaceholder API Call', kind: :client, attributes: {
  'http.url' => uri.to_s,
  'http.method' => 'GET',
}) do |span|
  # Your application logic ...

  # For example, making an HTTP request to JSONPlaceholder
  http = Net::HTTP.new(uri.host, uri.port)
  http.use_ssl = true

  request = Net::HTTP::Get.new(uri)
  request["Content-Type"] = "application/json"

  response = http.request(request)
  span.set_attribute('http.status_code', response.code.to_i)

  puts "Response from JSONPlaceholder: #{response.body}"

  span.set_attribute('output', response.body)
end
```

需要注意的是，OpenTelemetry（otel）的自动埋点不会自动与 Opik 的 schema 对齐，因此你可能需要手动设置某些属性，例如上面示例中的 `output` 属性。

Opik 支持将以下库的属性映射到 Opik Trace：

* `python/OpenInference`
* `python/Pydantic`
* `python/GenAI`

未来我们可能会为 Opik 增加更多集成。如果你对还可以集成哪些内容有任何建议，请告诉我们！

> **提示**
>
> 如果你的应用是短生命周期进程，可能需要在应用结束时调用 `OpenTelemetry.tracer_provider.force_flush(timeout: <timeout>)` 或类似方法，以确保所有遥测数据在退出前完成刷新。

## 结论

本指南概述了如何在 Ruby 中通过 OpenTelemetry SDK 集成 Opik。按照上述步骤操作，你可以轻松地让应用将遥测数据发送到 Opik，以便监控和分析。

如果集成过程中有任何问题或疑问，欢迎通过 [GitHub 仓库](https://github.com/comet-ml/opik/issues) 联系我们，或加入我们的 [Slack](https://chat.comet.com) 频道。