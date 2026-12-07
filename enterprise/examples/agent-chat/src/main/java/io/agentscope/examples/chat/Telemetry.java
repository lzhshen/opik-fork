/*
 * 本文件是范例应用新增的，不是 agentscope-java 上游代码（沿用自 Langfuse-PaaS/simulator/agent-chat）。
 */
package io.agentscope.examples.chat;

import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.tracing.OtelTracingMiddleware;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporterBuilder;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProviderBuilder;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import java.time.Duration;
import java.util.List;

/**
 * 追踪导出的装配：一个应用自己持有的 OpenTelemetry SDK，经 OTLP/HTTP 把 span 发到指定地址。
 *
 * <p>没有配置地址时不创建 SDK，也不挂任何追踪中间件，应用行为与上游示例一致。
 */
final class Telemetry implements AutoCloseable {
    private final SdkTracerProvider tracerProvider;
    private final List<MiddlewareBase> middlewares;

    private Telemetry(SdkTracerProvider tracerProvider, List<MiddlewareBase> middlewares) {
        this.tracerProvider = tracerProvider;
        this.middlewares = middlewares;
    }

    /**
     * @param endpoint 完整的 traces 地址，例如 {@code http://host/api/public/otel/v1/traces}；为空表示不导出
     * @param headers 请求头，格式同 {@code OTEL_EXPORTER_OTLP_HEADERS}：{@code k1=v1,k2=v2}
     * @param serviceName 资源属性 {@code service.name}
     */
    static Telemetry create(
            String endpoint,
            String headers,
            String serviceName) {
        if (endpoint == null || endpoint.isBlank()) return new Telemetry(null, List.of());

        SdkTracerProviderBuilder builder =
                SdkTracerProvider.builder()
                        .setResource(
                                Resource.getDefault()
                                        .merge(
                                                Resource.create(
                                                        Attributes.of(
                                                                AttributeKey.stringKey(
                                                                        "service.name"),
                                                                serviceName))))
                        .addSpanProcessor(batch(endpoint, headers));
        SdkTracerProvider provider = builder.build();
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().setTracerProvider(provider).build();
        // 顺序无关紧要，内外层由各自的 order() 决定：SpanContentMiddleware 在内层。
        return new Telemetry(
                provider, List.of(new OtelTracingMiddleware(sdk), new SpanContentMiddleware()));
    }

    private static BatchSpanProcessor batch(String endpoint, String headers) {
        OtlpHttpSpanExporterBuilder exporter = OtlpHttpSpanExporter.builder().setEndpoint(endpoint);
        if (headers != null) {
            for (String header : headers.split(",")) {
                int eq = header.indexOf('=');
                if (eq > 0)
                    exporter.addHeader(
                            header.substring(0, eq).trim(), header.substring(eq + 1).trim());
            }
        }
        return BatchSpanProcessor.builder(exporter.build())
                .setScheduleDelay(Duration.ofSeconds(1))
                .build();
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
