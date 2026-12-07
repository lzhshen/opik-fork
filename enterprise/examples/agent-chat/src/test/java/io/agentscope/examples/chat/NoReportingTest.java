/*
 * 本文件是范例应用新增的测试代码，不是 agentscope-java 上游代码。
 */
package io.agentscope.examples.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 没有配置 Opik 的 OTLP 接收地址时，对话照常进行，不发起任何上报（AC-4）。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class NoReportingTest {
    static final OtlpReceiver OPIK = TraceReportingTest.start();

    @LocalServerPort int port;

    /** Key、工作区和项目都配了，唯独没有接收地址。 */
    @DynamicPropertySource
    static void noEndpoint(DynamicPropertyRegistry registry) throws IOException {
        Path workspace = Files.createTempDirectory("agent-chat-test");
        registry.add("chat.workspace", workspace::toString);
        registry.add("chat.opik.otlp-endpoint", () -> "");
        registry.add("chat.opik.api-key", () -> TraceReportingTest.KEY);
        registry.add("chat.opik.workspace", () -> "rd-agent-platform");
        registry.add("chat.opik.project-name", () -> "agent-chat");
    }

    @AfterAll
    static void stop() {
        OPIK.close();
    }

    @Test
    void withoutAnEndpointTheChatAnswersAndNothingIsReported(CapturedOutput log) throws Exception {
        String session = "s" + UUID.randomUUID().toString().substring(0, 8);

        String reply = new ChatClient(port).send(session, "退货政策是什么？");
        Thread.sleep(2_000); // 比批量上报的间隔（1 秒）长，确认确实没有上报

        assertThat(reply).contains("退货");
        assertThat(OPIK.exports()).isEmpty();
        assertThat(log.getAll()).contains("未配置 Opik 的 OTLP 接收地址，不上报链路数据");
        assertThat(log.getAll()).doesNotContain("上报被拒").doesNotContain("上报失败").doesNotContain(TraceReportingTest.KEY);
    }
}
