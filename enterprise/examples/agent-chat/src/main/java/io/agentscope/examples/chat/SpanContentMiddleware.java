/*
 * 本文件是范例应用新增的，不是 agentscope-java 上游代码（沿用自 Langfuse-PaaS/simulator/agent-chat）。
 */
package io.agentscope.examples.chat;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.ModelCallEndEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ThinkingBlockDeltaEvent;
import io.agentscope.core.event.ToolCallDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultDataDeltaEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ThinkingBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.AgentInput;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ModelCallInput;
import io.agentscope.core.util.JsonUtils;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Context;
import io.opentelemetry.instrumentation.reactor.v3_1.ContextPropagationOperator;
import io.opentelemetry.sdk.trace.ReadableSpan;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import reactor.core.publisher.Flux;
import reactor.util.context.ContextView;

/**
 * 把对话内容写进 {@code OtelTracingMiddleware} 已经创建的 span。
 *
 * <p>上游的 {@code OtelTracingMiddleware} 只记录三层 span 以及模型名、工具名、令牌用量，不记录内容。
 * 本中间件排在它的内层（{@link #order()} 更小），执行时当前 span 就是它刚创建的那一个，于是只需往上面补属性：
 *
 * <ul>
 *   <li>{@code invoke_agent} span（根 span）：本轮用户输入（{@code input}）、最终回复（{@code output}）、会话 ID、用户 ID
 *   <li>{@code chat} span：系统提示、发给模型的消息、模型的输出（文本、思考、工具调用）
 *   <li>{@code execute_tool} span：工具调用的参数和结果
 * </ul>
 *
 * <p>模型调用和工具调用的属性名和消息结构取自 OpenTelemetry GenAI 语义约定，Opik 的 OTLP 接收端按这一组识别 llm 和 tool span：
 * {@code gen_ai.system_instructions}、{@code gen_ai.input.messages}、{@code gen_ai.output.messages}、
 * {@code gen_ai.tool.call.arguments}、{@code gen_ai.tool.call.result}。
 *
 * <p>没有配置追踪时当前 span 不在记录状态，三个钩子都直接放行。
 */
public final class SpanContentMiddleware implements MiddlewareBase {

    @Override
    public Set<ExtensionPoint> activePoints() {
        return EnumSet.of(
                ExtensionPoint.ON_AGENT, ExtensionPoint.ON_MODEL_CALL, ExtensionPoint.ON_ACTING);
    }

    /** 比 OtelTracingMiddleware 的默认值 1 小，保证排在它的内层。 */
    @Override
    public int order() {
        return 0;
    }

    @Override
    public Flux<AgentEvent> onAgent(
            Agent agent,
            RuntimeContext ctx,
            AgentInput input,
            Function<AgentInput, Flux<AgentEvent>> next) {
        return Flux.deferContextual(
                view -> {
                    Span span = currentSpan(view, "invoke_agent ");
                    if (span == null) return next.apply(input);
                    identify(span, ctx);
                    // 改动（相对 Langfuse-PaaS 版本）：Opik 用根 span 的 input / output 作为 trace 的输入和输出；
                    // 不写 gen_ai.input.* / gen_ai.output.*，否则 Opik 会把这一层当成模型调用（llm）。
                    if (input.msgs() != null && !input.msgs().isEmpty())
                        span.setAttribute("input", text(input.msgs()));
                    return next.apply(input)
                            .doOnNext(
                                    event -> {
                                        if (event instanceof AgentResultEvent result
                                                && result.getResult() != null)
                                            span.setAttribute(
                                                    "output", result.getResult().getTextContent());
                                    });
                });
    }

    @Override
    public Flux<AgentEvent> onModelCall(
            Agent agent,
            RuntimeContext ctx,
            ModelCallInput input,
            Function<ModelCallInput, Flux<AgentEvent>> next) {
        return Flux.deferContextual(
                view -> {
                    Span span = currentSpan(view, "chat ");
                    if (span == null) return next.apply(input);
                    identify(span, ctx);

                    List<Map<String, Object>> system = new ArrayList<>();
                    List<Msg> conversation = new ArrayList<>();
                    for (Msg msg : input.messages()) {
                        if (msg.getRole() == MsgRole.SYSTEM)
                            system.add(part("text", "content", msg.getTextContent()));
                        else conversation.add(msg);
                    }
                    if (!system.isEmpty())
                        span.setAttribute("gen_ai.system_instructions", json(system));
                    span.setAttribute("gen_ai.input.messages", json(messages(conversation)));

                    ModelOutput output = new ModelOutput();
                    AtomicBoolean written = new AtomicBoolean();
                    Runnable write =
                            () -> {
                                if (written.compareAndSet(false, true) && !output.isEmpty())
                                    span.setAttribute(
                                            "gen_ai.output.messages",
                                            json(List.of(output.toMessage())));
                            };
                    return next.apply(input)
                            .doOnNext(
                                    event -> {
                                        output.accept(event);
                                        if (event instanceof ModelCallEndEvent) write.run();
                                    })
                            .doOnComplete(write)
                            .doOnError(e -> write.run());
                });
    }

    @Override
    public Flux<AgentEvent> onActing(
            Agent agent,
            RuntimeContext ctx,
            ActingInput input,
            Function<ActingInput, Flux<AgentEvent>> next) {
        return Flux.deferContextual(
                view -> {
                    Span span = currentSpan(view, "execute_tool ");
                    List<ToolUseBlock> calls = input.toolCalls();
                    if (span == null || calls == null || calls.isEmpty()) return next.apply(input);
                    identify(span, ctx);

                    // 一个 span 通常只有一次工具调用，直接写它的参数；并行的多次调用写成数组。
                    boolean single = calls.size() == 1;
                    if (single) {
                        span.setAttribute(
                                "gen_ai.tool.call.arguments",
                                JsonUtils.resolveToolCallArgsJson(calls.get(0)));
                    } else {
                        List<Map<String, Object>> all = new ArrayList<>();
                        for (ToolUseBlock call : calls) all.add(toolCallPart(call));
                        span.setAttribute("gen_ai.tool.call.arguments", json(all));
                    }

                    Map<String, StringBuilder> results = new LinkedHashMap<>();
                    for (ToolUseBlock call : calls) results.put(call.getId(), new StringBuilder());
                    AtomicBoolean written = new AtomicBoolean();
                    Runnable write =
                            () -> {
                                if (!written.compareAndSet(false, true)) return;
                                synchronized (results) {
                                    if (single) {
                                        span.setAttribute(
                                                "gen_ai.tool.call.result",
                                                results.values().iterator().next().toString());
                                        return;
                                    }
                                    List<Map<String, Object>> all = new ArrayList<>();
                                    for (ToolUseBlock call : calls) {
                                        Map<String, Object> one = new LinkedHashMap<>();
                                        one.put("id", call.getId());
                                        one.put("name", call.getName());
                                        one.put("result", results.get(call.getId()).toString());
                                        all.add(one);
                                    }
                                    span.setAttribute("gen_ai.tool.call.result", json(all));
                                }
                            };
                    return next.apply(input)
                            .doOnNext(
                                    event -> {
                                        synchronized (results) {
                                            if (event instanceof ToolResultTextDeltaEvent text)
                                                append(results, text.getToolCallId(), text.getDelta());
                                            else if (event instanceof ToolResultDataDeltaEvent data)
                                                append(
                                                        results,
                                                        data.getToolCallId(),
                                                        "[" + blockType(data.getData()) + "]");
                                        }
                                    })
                            .doOnComplete(write)
                            .doOnError(e -> write.run());
                });
    }

    // ------------------------------------------------------------------
    // 当前 span
    // ------------------------------------------------------------------

    /**
     * 取出上游追踪中间件刚创建的 span。名字对不上（例如没挂追踪中间件，或顺序被改过）就返回 null，
     * 宁可不写，也不把内容写到不相干的 span 上。
     */
    private static Span currentSpan(ContextView view, String namePrefix) {
        Context context =
                ContextPropagationOperator.getOpenTelemetryContextFromContextView(
                        view, Context.current());
        Span span = Span.fromContext(context);
        if (!span.isRecording()) return null;
        if (span instanceof ReadableSpan readable && readable.getName().startsWith(namePrefix))
            return span;
        return null;
    }

    /**
     * 会话和用户写在每一层 span 上。Opik 从根 span 的 {@code gen_ai.conversation.id} 取 trace 的会话（thread），
     * {@code session.id} 在 Opik 里只对 claude_code 的 span 生效。
     */
    private static void identify(Span span, RuntimeContext ctx) {
        if (ctx == null) return;
        if (ctx.getSessionId() != null) {
            span.setAttribute("gen_ai.conversation.id", ctx.getSessionId());
            span.setAttribute("session.id", ctx.getSessionId());
        }
        if (ctx.getUserId() != null) span.setAttribute("user.id", ctx.getUserId());
    }

    // ------------------------------------------------------------------
    // 消息序列化：[{role, parts:[{type, ...}]}]
    // ------------------------------------------------------------------

    /** 本轮用户输入的纯文本，多条消息按行拼接。 */
    private static String text(List<Msg> msgs) {
        List<String> lines = new ArrayList<>();
        for (Msg msg : msgs) {
            String text = msg.getTextContent();
            if (text != null && !text.isBlank()) lines.add(text);
        }
        return String.join("\n", lines);
    }

    private static List<Map<String, Object>> messages(List<Msg> msgs) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Msg msg : msgs) out.add(message(msg));
        return out;
    }

    private static Map<String, Object> message(Msg msg) {
        List<Map<String, Object>> parts = new ArrayList<>();
        if (msg.getContent() != null) {
            for (ContentBlock block : msg.getContent()) {
                if (block instanceof TextBlock text) {
                    parts.add(part("text", "content", text.getText()));
                } else if (block instanceof ThinkingBlock thinking) {
                    parts.add(part("reasoning", "content", thinking.getThinking()));
                } else if (block instanceof ToolUseBlock call) {
                    parts.add(toolCallPart(call));
                } else if (block instanceof ToolResultBlock result) {
                    Map<String, Object> part = new LinkedHashMap<>();
                    part.put("type", "tool_call_response");
                    part.put("id", result.getId());
                    part.put("response", toolResultText(result));
                    parts.add(part);
                } else {
                    parts.add(part(blockType(block), "content", ""));
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("role", msg.getRole() == null ? "user" : msg.getRole().name().toLowerCase());
        out.put("parts", parts);
        return out;
    }

    private static Map<String, Object> toolCallPart(ToolUseBlock call) {
        Map<String, Object> part = new LinkedHashMap<>();
        part.put("type", "tool_call");
        part.put("id", call.getId());
        part.put("name", call.getName());
        part.put("arguments", parseJsonObject(JsonUtils.resolveToolCallArgsJson(call)));
        return part;
    }

    private static String toolResultText(ToolResultBlock result) {
        StringBuilder text = new StringBuilder();
        if (result.getOutput() != null) {
            for (ContentBlock block : result.getOutput()) {
                if (block instanceof TextBlock tb) text.append(tb.getText());
                else text.append('[').append(blockType(block)).append(']');
            }
        }
        return text.toString();
    }

    private static Map<String, Object> part(String type, String key, String value) {
        Map<String, Object> part = new LinkedHashMap<>();
        part.put("type", type);
        part.put(key, value == null ? "" : value);
        return part;
    }

    private static String blockType(ContentBlock block) {
        return block == null ? "unknown" : block.getClass().getSimpleName();
    }

    private static void append(Map<String, StringBuilder> results, String id, String text) {
        if (id == null || text == null) return;
        results.computeIfAbsent(id, key -> new StringBuilder()).append(text);
    }

    @SuppressWarnings("unchecked")
    private static Object parseJsonObject(String raw) {
        if (raw == null || raw.isEmpty()) return Map.of();
        try {
            return JsonUtils.getJsonCodec().fromJson(raw, Map.class);
        } catch (RuntimeException e) {
            return raw;
        }
    }

    private static String json(Object value) {
        return JsonUtils.getJsonCodec().toJson(value);
    }

    // ------------------------------------------------------------------
    // 模型输出：事件流里只有增量，按出现顺序拼回一条 assistant 消息
    // ------------------------------------------------------------------

    private static final class ModelOutput {
        private record Piece(String type, String id, String name, StringBuilder text) {}

        private final Map<String, Piece> pieces = new LinkedHashMap<>();

        synchronized void accept(AgentEvent event) {
            if (event instanceof TextBlockDeltaEvent e) {
                piece("text", e.getBlockId(), null).text().append(e.getDelta());
            } else if (event instanceof ThinkingBlockDeltaEvent e) {
                piece("reasoning", e.getBlockId(), null).text().append(e.getDelta());
            } else if (event instanceof ToolCallStartEvent e) {
                piece("tool_call", e.getToolCallId(), e.getToolCallName());
            } else if (event instanceof ToolCallDeltaEvent e) {
                piece("tool_call", e.getToolCallId(), e.getToolCallName())
                        .text()
                        .append(e.getDelta());
            }
        }

        private Piece piece(String type, String id, String name) {
            return pieces.computeIfAbsent(
                    type + ":" + id, key -> new Piece(type, id, name, new StringBuilder()));
        }

        synchronized boolean isEmpty() {
            return pieces.isEmpty();
        }

        synchronized Map<String, Object> toMessage() {
            List<Map<String, Object>> parts = new ArrayList<>();
            for (Piece piece : pieces.values()) {
                if (piece.type().equals("tool_call")) {
                    Map<String, Object> part = new LinkedHashMap<>();
                    part.put("type", "tool_call");
                    part.put("id", piece.id());
                    part.put("name", piece.name());
                    part.put("arguments", parseJsonObject(piece.text().toString()));
                    parts.add(part);
                } else {
                    parts.add(part(piece.type(), "content", piece.text().toString()));
                }
            }
            Map<String, Object> message = new LinkedHashMap<>();
            message.put("role", "assistant");
            message.put("parts", parts);
            return message;
        }
    }
}
