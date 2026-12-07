/*
 * 本文件是范例应用新增的，不是 agentscope-java 上游代码（沿用自 Langfuse-PaaS/simulator/agent-chat）。
 */
package io.agentscope.examples.chat;

import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.tracing.OtelTracingMiddleware;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.exporter.internal.FailedExportException;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporterBuilder;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 追踪导出的装配：一个应用自己持有的 OpenTelemetry SDK，经 OTLP/HTTP 把 span 发到 Opik 的接收地址，
 * 请求头带服务账号的 Key、工作区名和项目名。
 *
 * <p>没有配置地址时不创建 SDK，也不挂任何追踪中间件，应用行为与上游示例一致。
 */
final class Telemetry implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(Telemetry.class);
    private final SdkTracerProvider tracerProvider;
    private final List<MiddlewareBase> middlewares;

    private Telemetry(SdkTracerProvider tracerProvider, List<MiddlewareBase> middlewares) {
        this.tracerProvider = tracerProvider;
        this.middlewares = middlewares;
    }

    /**
     * @param endpoint Opik 的 OTLP 接收地址（完整的 traces 地址），例如 {@code
     *     http://host/api/v1/private/otel/v1/traces}；为空表示不导出
     * @param apiKey 服务账号的 Key，原样放进 {@code Authorization} 请求头
     * @param workspace 工作区名，放进 {@code Comet-Workspace} 请求头
     * @param projectName 项目名，放进 {@code projectName} 请求头
     * @param serviceName 资源属性 {@code service.name}
     */
    static Telemetry create(
            String endpoint,
            String apiKey,
            String workspace,
            String projectName,
            String serviceName) {
        if (endpoint == null || endpoint.isBlank()) {
            LOG.info("未配置 Opik 的 OTLP 接收地址，不上报链路数据。");
            return new Telemetry(null, List.of());
        }
        LOG.info("链路数据上报到 {}（工作区 {}，项目 {}）。", endpoint, workspace, projectName);

        OtlpHttpSpanExporterBuilder exporter = OtlpHttpSpanExporter.builder().setEndpoint(endpoint);
        header(exporter, "Authorization", apiKey);
        header(exporter, "Comet-Workspace", workspace);
        header(exporter, "projectName", projectName);
        SdkTracerProvider provider =
                SdkTracerProvider.builder()
                        .setResource(
                                Resource.getDefault()
                                        .merge(
                                                Resource.create(
                                                        Attributes.of(
                                                                AttributeKey.stringKey(
                                                                        "service.name"),
                                                                serviceName))))
                        .addSpanProcessor(
                                BatchSpanProcessor.builder(
                                                new RefusalLogging(
                                                        exporter.build(), workspace, projectName))
                                        .setScheduleDelay(Duration.ofSeconds(1))
                                        .build())
                        .build();
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().setTracerProvider(provider).build();
        // 顺序无关紧要，内外层由各自的 order() 决定：SpanContentMiddleware 在内层。
        return new Telemetry(
                provider, List.of(new OtelTracingMiddleware(sdk), new SpanContentMiddleware()));
    }

    private static void header(OtlpHttpSpanExporterBuilder exporter, String name, String value) {
        if (value != null && !value.isBlank()) exporter.addHeader(name, value.trim());
    }

    /**
     * 上报结果写进应用日志：被 Opik 拒绝（401/403）或失败时记一条警告，说明状态码、工作区和项目，绝不带 Key。
     * 上报在后台批量进行，失败不影响对话。
     */
    private static final class RefusalLogging implements SpanExporter {
        private final SpanExporter delegate;
        private final String target;

        RefusalLogging(SpanExporter delegate, String workspace, String projectName) {
            this.delegate = delegate;
            this.target = "工作区 " + workspace + "，项目 " + projectName;
        }

        @Override
        public CompletableResultCode export(Collection<SpanData> spans) {
            CompletableResultCode result = delegate.export(spans);
            result.whenComplete(
                    () -> {
                        if (!result.isSuccess()) LOG.warn(describe(result.getFailureThrowable(), spans.size()));
                    });
            return result;
        }

        private String describe(Throwable failure, int count) {
            // HttpExportException 在 exporter 的 internal 包里，版本由 opentelemetry-bom 锁定。
            if (failure instanceof FailedExportException.HttpExportException http
                    && http.failedWithResponse()) {
                int status = http.getResponse().getStatusCode();
                String reason =
                        switch (status) {
                            case 401 -> "Key 无效或已删除";
                            case 403 -> "Key 没有向这个工作区上报的权限（只读服务账号、或 Key 不属于这个工作区）";
                            default -> "Opik 答复错误";
                        };
                String verdict = status == 401 || status == 403 ? "上报被拒" : "上报失败";
                return "Opik " + verdict + "：HTTP " + status + "，" + reason + "（" + target + "），"
                        + count + " 个 span 未写入；对话不受影响。";
            }
            String cause = failure == null ? "未知原因" : failure.getClass().getSimpleName();
            return "Opik 上报失败：" + cause + "（" + target + "），" + count + " 个 span 未写入；对话不受影响。";
        }

        @Override
        public CompletableResultCode flush() {
            return delegate.flush();
        }

        @Override
        public CompletableResultCode shutdown() {
            return delegate.shutdown();
        }
    }

    boolean enabled() {
        return tracerProvider != null;
    }

    List<MiddlewareBase> middlewares() {
        return middlewares;
    }

    /** 关闭时把还没导出的 span 发完。 */
    @Override
    public void close() {
        if (tracerProvider != null) tracerProvider.close();
    }
}
