/*
 * 本文件是范例应用新增的测试代码，不是 agentscope-java 上游代码。
 */
package io.agentscope.examples.chat;

import com.sun.net.httpserver.HttpServer;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceRequest;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.trace.v1.Span;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** 测试里充当 Opik 的 OTLP 接收地址：记下每次上报的请求头和 span，按设定的状态码答复。 */
final class OtlpReceiver implements AutoCloseable {
    static final String PATH = "/api/v1/private/otel/v1/traces";

    record Export(Map<String, String> headers, List<Span> spans) {}

    private final HttpServer server;
    private final List<Export> exports = new CopyOnWriteArrayList<>();
    private volatile int status = 200;

    OtlpReceiver() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/",
                exchange -> {
                    try (exchange) {
                        byte[] body = exchange.getRequestBody().readAllBytes();
                        if (!PATH.equals(exchange.getRequestURI().getPath())) {
                            exchange.sendResponseHeaders(404, -1);
                            return;
                        }
                        Map<String, String> headers = new LinkedHashMap<>();
                        exchange.getRequestHeaders()
                                .forEach((name, values) -> headers.put(name.toLowerCase(), values.get(0)));
                        List<Span> spans = new ArrayList<>();
                        ExportTraceServiceRequest.parseFrom(body)
                                .getResourceSpansList()
                                .forEach(
                                        resource ->
                                                resource.getScopeSpansList()
                                                        .forEach(scope -> spans.addAll(scope.getSpansList())));
                        exports.add(new Export(headers, spans));
                        exchange.sendResponseHeaders(status, -1);
                    } catch (IOException | RuntimeException | Error e) {
                        e.printStackTrace();
                        throw e;
                    }
                });
        server.start();
    }

    String endpoint() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + PATH;
    }

    void answerWith(int status) {
        this.status = status;
    }

    List<Export> exports() {
        return List.copyOf(exports);
    }

    List<Span> spans() {
        return exports.stream().flatMap(export -> export.spans().stream()).toList();
    }

    /** 等到收到的 span 满足条件，超时则失败。 */
    List<Span> awaitSpans(Predicate<List<Span>> done) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline) {
            List<Span> spans = spans();
            if (done.test(spans)) return spans;
            Thread.sleep(100);
        }
        throw new AssertionError("OTLP 接收地址在 20 秒内没有收到期望的 span，实际收到：" + describe(spans()));
    }

    static boolean isRoot(Span span) {
        return span.getParentSpanId().isEmpty();
    }

    static String traceId(Span span) {
        return HexFormat.of().formatHex(span.getTraceId().toByteArray());
    }

    static Optional<String> attribute(Span span, String key) {
        return span.getAttributesList().stream()
                .filter(kv -> kv.getKey().equals(key))
                .map(KeyValue::getValue)
                .map(value -> value.getStringValue())
                .findFirst();
    }

    static String describe(List<Span> spans) {
        StringBuilder out = new StringBuilder();
        for (Span span : spans) {
            out.append("\n  ").append(span.getName()).append(isRoot(span) ? " (root) " : " ");
            span.getAttributesList().forEach(kv -> out.append(kv.getKey()).append(' '));
        }
        return out.toString();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
