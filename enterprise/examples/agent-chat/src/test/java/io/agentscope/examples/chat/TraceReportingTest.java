/*
 * 本文件是范例应用新增的测试代码，不是 agentscope-java 上游代码。
 */
package io.agentscope.examples.chat;

import static io.agentscope.examples.chat.OtlpReceiver.attribute;
import static io.agentscope.examples.chat.OtlpReceiver.isRoot;
import static io.agentscope.examples.chat.OtlpReceiver.traceId;
import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.proto.trace.v1.Span;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 配好 Opik 的 OTLP 接收地址、Key、工作区和项目后，每轮对话作为一条 trace 上报（AC-1、AC-2）。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TraceReportingTest {
    static final String KEY = "opik_sa_fake-key-for-tests-0001";
    static final OtlpReceiver OPIK = start();

    @LocalServerPort int port;

    @DynamicPropertySource
    static void opik(DynamicPropertyRegistry registry) throws IOException {
        Path workspace = Files.createTempDirectory("agent-chat-test");
        registry.add("chat.workspace", workspace::toString);
        registry.add("chat.opik.otlp-endpoint", OPIK::endpoint);
        registry.add("chat.opik.api-key", () -> KEY);
        registry.add("chat.opik.workspace", () -> "rd-agent-platform");
        registry.add("chat.opik.project-name", () -> "agent-chat");
    }

    @BeforeEach
    void opikAccepts() {
        OPIK.answerWith(200);
    }

    @AfterAll
    static void stop() {
        OPIK.close();
    }

    @Test
    void aTurnReachesOpikAsATraceWithAModelCallSpan() throws Exception {
        String session = "s" + UUID.randomUUID().toString().substring(0, 8);

        String reply = new ChatClient(port).send(session, "退货政策是什么？");

        assertThat(reply).isNotBlank();
        List<Span> spans = OPIK.awaitSpans(all -> rootOf(all, session) != null && modelCallUnder(all, rootOf(all, session)) != null);
        Span root = rootOf(spans, session);
        assertThat(modelCallUnder(spans, root)).isNotNull();
        assertThat(OPIK.exports())
                .allSatisfy(
                        export -> {
                            assertThat(export.headers()).containsEntry("authorization", KEY);
                            assertThat(export.headers()).containsEntry("comet-workspace", "rd-agent-platform");
                            assertThat(export.headers()).containsEntry("projectname", "agent-chat");
                        });
    }

    /** 这一会话的根 span（Opik 用它建 trace）。 */
    static Span rootOf(List<Span> spans, String session) {
        return spans.stream()
                .filter(OtlpReceiver::isRoot)
                .filter(span -> attribute(span, "gen_ai.conversation.id").filter(session::equals).isPresent())
                .findFirst()
                .orElse(null);
    }

    /** 同一 trace 里带模型名的子 span，Opik 把它识别为 llm 类型的模型调用。 */
    static Span modelCallUnder(List<Span> spans, Span root) {
        if (root == null) return null;
        return spans.stream()
                .filter(span -> !isRoot(span) && traceId(span).equals(traceId(root)))
                .filter(span -> attribute(span, "gen_ai.request.model").isPresent())
                .findFirst()
                .orElse(null);
    }

    private static OtlpReceiver start() {
        try {
            return new OtlpReceiver();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
