/*
 * 本文件是范例应用新增的测试代码，不是 agentscope-java 上游代码。
 */
package io.agentscope.examples.chat;

import io.agentscope.core.util.JsonUtils;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 像聊天页面一样调用范例应用：提交一轮对话，等这一轮结束，取回模型的回答。 */
final class ChatClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;

    ChatClient(int port) {
        base = "http://127.0.0.1:" + port;
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** 发送一轮对话并返回模型的回答；聊天接口出错或 30 秒内没答完则失败。 */
    @SuppressWarnings("unchecked")
    String send(String session, String message) throws Exception {
        String body =
                JsonUtils.getJsonCodec()
                        .toJson(Map.of("request_id", "r" + UUID.randomUUID().toString().substring(0, 8), "message", message));
        HttpResponse<String> submitted =
                http.send(
                        HttpRequest.newBuilder(URI.create(base + "/api/sessions/" + session + "/turns"))
                                .header("Content-Type", "application/json")
                                .POST(HttpRequest.BodyPublishers.ofString(body))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        if (submitted.statusCode() != 200)
            throw new AssertionError("聊天接口返回 " + submitted.statusCode() + "：" + submitted.body());
        String turnId = (String) JsonUtils.getJsonCodec().fromJson(submitted.body(), Map.class).get("turnId");

        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            HttpResponse<String> snapshot = get("/api/sessions/" + session);
            if (snapshot.statusCode() != 200)
                throw new AssertionError("会话接口返回 " + snapshot.statusCode() + "：" + snapshot.body());
            Map<String, Object> view = JsonUtils.getJsonCodec().fromJson(snapshot.body(), Map.class);
            List<Map<String, Object>> turns = (List<Map<String, Object>>) view.get("turns");
            boolean completed =
                    turns.stream().anyMatch(t -> turnId.equals(t.get("turnId")) && "completed".equals(t.get("status")));
            if (completed) return lastAssistantText((List<Map<String, Object>>) view.get("messages"));
            Thread.sleep(100);
        }
        throw new AssertionError("30 秒内这一轮对话没有完成");
    }

    @SuppressWarnings("unchecked")
    private static String lastAssistantText(List<Map<String, Object>> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Map<String, Object> message = messages.get(i);
            if (!"ASSISTANT".equalsIgnoreCase(String.valueOf(message.get("role")))) continue;
            StringBuilder text = new StringBuilder();
            for (Map<String, Object> block : (List<Map<String, Object>>) message.get("content"))
                if ("text".equals(block.get("type"))) text.append(block.get("text"));
            if (!text.isEmpty()) return text.toString();
        }
        throw new AssertionError("会话里没有模型的回答");
    }
}
