package com.itxinfei.callcenter.aster.tripartite.volcengine.realtime;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.itxinfei.callcenter.aster.realtime.function.FunctionCallRequest;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.util.Fc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 火山引擎豆包端到端实时语音（Seeduplex 全双工）会话
 *
 * <p>
 * 协议要点（火山官方文档《端到端实时语音(Seeduplex)》）：
 * </p>
 * <ul>
 *   <li>连接：wss://openspeech.bytedance.com/api/v3/duplex/realtime/dialogue，头 {@code X-Api-Key}</li>
 *   <li>上行：纯 JSON 文本帧，{@code session.create} 建会话，{@code input_audio_buffer.append} 送 base64 PCM，
 *       {@code speech_text_buffer.commit} 指定文本合成（打招呼/干预回复），{@code response.cancel} 打断</li>
 *   <li>下行：{@code session.created}、{@code ...transcription.completed}、{@code response.output_text.*}、
 *       {@code response.output_audio.*}、{@code response.done}、{@code error}</li>
 *   <li>音频：输入仅 16kHz；输出 24kHz，取 {@code pcm_s16le} 免解码</li>
 * </ul>
 * <p>
 * 电话链路给的是 8kHz PCM，这里沿用 Omni 适配器的 2 倍线性插值升采样。
 * 火山没有“指令驱动生成一轮播报”的能力，静默引导类调用退化为原文朗读，并在日志里说明。
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 * @see VolcRealtimeAdapter
 */
@Slf4j
public class VolcRealtimeSession implements RealtimeModelSession {

    /** 默认模型（全双工版本固定值） */
    private static final String DEFAULT_MODEL = "1.2.6.1";

    /** 默认音色（官方示例音色，后台可用 agent.voice 覆盖） */
    private static final String DEFAULT_VOICE = "zh_female_vv_jupiter_bigtts";

    /** 等待 session.created 的上限，避免建连异常时把整通电话卡住 */
    private static final long READY_TIMEOUT_MS = 2000L;

    private final RealtimeSessionConfig config;
    private final RealtimeSessionListener listener;
    private final ObjectMapper mapper = JsonMapper.builder().build();

    /** session.created 到达前的待发文本（开场白等） */
    private final Queue<String> pendingSpeak = new ArrayDeque<>(4);
    private final CountDownLatch readyLatch = new CountDownLatch(1);

    private volatile WebSocket ws;
    private volatile boolean ready = false;
    private volatile boolean closed = false;
    /** 服务端是否有活跃响应（用于打断抑制） */
    private volatile boolean responseActive = false;
    /** 本轮是否已回调 onResponseCreated，避免 text/audio 双向重复通知 */
    private volatile boolean responseNotified = false;
    private final StringBuilder frameBuffer = new StringBuilder();
    /** 用户语音转写的逐字增量，completed 事件未带全文时用它兜底 */
    private final StringBuilder asrDelta = new StringBuilder();

    public VolcRealtimeSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        this.config = config;
        this.listener = listener;
    }

    // ─────────────────────────── 生命周期 ───────────────────────────

    @Override
    public void connect() throws Exception {
        String url = Fc.isNotBlank(config.getUrl()) ? config.getUrl() : VolcRealtimeAdapter.DEFAULT_URL;
        if (Fc.isBlank(config.getApiKey())) {
            throw new IllegalStateException("火山实时语音缺少 X-Api-Key，请在后台模型配置里填写 API Key");
        }
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        try {
            this.ws = client.newWebSocketBuilder()
                    .header("X-Api-Key", config.getApiKey())
                    .header("X-Api-Connect-Id", UUID.randomUUID().toString())
                    .buildAsync(URI.create(url), new WsListener())
                    .get(15, TimeUnit.SECONDS);
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof WebSocketHandshakeException handshake) {
                throw new IllegalStateException("火山实时语音握手失败（HTTP " + handshake.getResponse().statusCode()
                        + "），请检查 X-Api-Key 与账号权限", cause);
            }
            throw new IllegalStateException("火山实时语音建连失败: " + cause.getMessage(), cause);
        }
        sendEvent(sessionCreate());
        log.info("[Volc-Realtime] 已连接 {} , model={}, voice={}, tools={}",
                url, modelId(), voiceId(), config.hasTools() ? config.getTools().size() : 0);
        if (!readyLatch.await(READY_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            log.warn("[Volc-Realtime] {}ms 内未收到 session.created, 继续按事件驱动运行", READY_TIMEOUT_MS);
        }
    }

    @Override
    public void appendAudio(byte[] pcm) {
        if (closed || Fc.isNull(pcm) || pcm.length == 0) {
            return;
        }
        if (!ready) {
            // 首帧语音前一般已有开场白，这里丢弃属于极短窗口，避免把半截音频塞给服务端
            return;
        }
        try {
            byte[] up = upsample2x(pcm);
            ObjectNode event = mapper.createObjectNode();
            event.put("type", "input_audio_buffer.append");
            event.put("audio", Base64.getEncoder().encodeToString(up));
            sendEvent(event);
        } catch (Exception e) {
            log.debug("[Volc-Realtime] 上行音频发送忽略异常: {}", e.getMessage());
        }
    }

    @Override
    public void cancelResponse() {
        if (closed || !responseActive) {
            return;
        }
        try {
            ObjectNode event = mapper.createObjectNode();
            event.put("type", "response.cancel");
            sendEvent(event);
            log.debug("[Volc-Realtime] 已发送 response.cancel 打断当前回复");
        } catch (Exception e) {
            log.debug("[Volc-Realtime] 取消响应忽略异常: {}", e.getMessage());
        }
    }

    /**
     * 原文朗读：走 speech_text_buffer.commit（火山用于打招呼与“不需要模型闲聊、直接合成指定文本”的场景）。
     */
    @Override
    public void speakText(String text) {
        if (closed || Fc.isBlank(text)) {
            return;
        }
        if (!ready) {
            if (pendingSpeak.size() < 4) {
                pendingSpeak.offer(text);
            }
            log.debug("[Volc-Realtime] 会话未就绪, 文本暂存待发: {}", text);
            return;
        }
        try {
            ObjectNode event = mapper.createObjectNode();
            event.put("type", "speech_text_buffer.commit");
            event.put("text", text);
            sendEvent(event);
            log.info("[Volc-Realtime] 已推送文本合成, text={}", text);
        } catch (Exception e) {
            log.error("[Volc-Realtime] 推送文本合成失败, text={}==>>{}", text, e.getMessage());
        }
    }

    /**
     * 火山全双工没有“指令注入后生成一轮”的接口，静默引导这类调用退化为原文朗读，
     * 由调用方保证传入的是可直接念出的文案（如“还在吗？您可以继续说”）。
     */
    @Override
    public void speakInstruction(String instruction) {
        if (Fc.isBlank(instruction)) {
            return;
        }
        log.info("[Volc-Realtime] 火山不支持指令驱动生成, 按原文朗读处理");
        speakText(instruction);
    }

    @Override
    public void startConversation() {
        speakText("您好，这里是心飞呼叫，请问有什么可以帮您？");
    }

    @Override
    public void submitFunctionResult(String callId, String outputJson, boolean triggerResponse) {
        if (closed || Fc.isBlank(callId)) {
            return;
        }
        try {
            ObjectNode event = mapper.createObjectNode();
            event.put("type", "conversation.item.create");
            ObjectNode item = mapper.createObjectNode();
            item.put("type", "message");
            item.put("role", "tool");
            item.put("call_id", callId);
            ObjectNode content = mapper.createObjectNode();
            content.put("type", "input_text");
            content.put("text", Fc.isBlank(outputJson) ? "" : outputJson);
            ArrayNode contents = mapper.createArrayNode();
            contents.add(content);
            item.set("content", contents);
            ArrayNode items = mapper.createArrayNode();
            items.add(item);
            event.set("items", items);
            sendEvent(event);
            log.info("[Volc-Realtime] 工具结果已回传, callId={}, 触发续答={}", callId, triggerResponse);
        } catch (Exception e) {
            log.error("[Volc-Realtime] 工具结果回传失败, callId={}==>>{}", callId, e.getMessage());
        }
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        WebSocket socket = ws;
        if (socket == null) {
            return;
        }
        try {
            ObjectNode event = mapper.createObjectNode();
            event.put("type", "session.close");
            socket.sendText(event.toString(), true).get(1, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("[Volc-Realtime] 发送 session.close 忽略异常: {}", e.getMessage());
        }
        try {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(1, TimeUnit.SECONDS);
        } catch (Exception e) {
            socket.abort();
        }
        log.info("[Volc-Realtime] 会话已关闭, model={}", modelId());
    }

    // ─────────────────────────── 报文构建 ───────────────────────────

    private ObjectNode sessionCreate() {
        ObjectNode root = mapper.createObjectNode();
        root.put("type", "session.create");

        ObjectNode session = mapper.createObjectNode();
        session.put("model", modelId());
        if (Fc.isNotBlank(config.getInstructions())) {
            session.put("instructions", config.getInstructions());
        }

        ObjectNode audio = mapper.createObjectNode();
        ObjectNode input = mapper.createObjectNode();
        ObjectNode inFormat = mapper.createObjectNode();
        inFormat.put("type", "pcm");
        inFormat.put("rate", VolcRealtimeAdapter.INPUT_RATE);
        input.set("format", inFormat);
        audio.set("input", input);

        ObjectNode output = mapper.createObjectNode();
        ObjectNode outFormat = mapper.createObjectNode();
        outFormat.put("type", "pcm_s16le");
        outFormat.put("rate", VolcRealtimeAdapter.OUTPUT_RATE);
        output.set("format", outFormat);
        output.put("voice", voiceId());
        output.put("speed", paramInt("speed", 0));
        output.put("loudness", paramInt("loudness", 0));
        audio.set("output", output);
        session.set("audio", audio);

        if (config.hasTools()) {
            ArrayNode tools = convertTools();
            if (tools.size() > 0) {
                session.set("tools", tools);
            }
        }
        root.set("session", session);

        ObjectNode extension = mapper.createObjectNode();
        extension.set("asr", mapper.createObjectNode());
        extension.set("tts", mapper.createObjectNode());
        extension.set("dialog", mapper.createObjectNode());
        root.set("extension", extension);
        return root;
    }

    /** OpenAI Realtime 的 tools 结构摊平成火山要求的 {type,name,description,parameters} */
    private ArrayNode convertTools() {
        ArrayNode array = mapper.createArrayNode();
        for (Map<String, Object> tool : config.getTools()) {
            if (tool == null) {
                continue;
            }
            Object function = tool.get("function");
            if (function instanceof Map<?, ?> fn) {
                ObjectNode node = mapper.createObjectNode();
                node.put("type", "function");
                node.put("name", Fc.toStr(fn.get("name")));
                node.put("description", Fc.toStr(fn.get("description")));
                Object parameters = fn.get("parameters");
                node.set("parameters", parameters == null
                        ? mapper.createObjectNode().put("type", "object")
                        : mapper.valueToTree(parameters));
                array.add(node);
            } else {
                array.add(mapper.valueToTree(tool));
            }
        }
        return array;
    }

    // ─────────────────────────── 事件分发 ───────────────────────────

    private void handleFrame(String raw) {
        if (Fc.isBlank(raw) || closed) {
            return;
        }
        JsonNode node;
        try {
            node = mapper.readTree(raw);
        } catch (Exception e) {
            log.warn("[Volc-Realtime] 无法解析下行帧: {}", raw);
            return;
        }
        String type = node.path("type").asText("");
        if (type.isEmpty()) {
            return;
        }
        switch (type) {
            case "session.created": {
                ready = true;
                readyLatch.countDown();
                listener.onSessionConfigured(VolcRealtimeAdapter.OUTPUT_RATE);
                log.info("[Volc-Realtime] 会话已建立 sessionId={}", node.path("session").path("id").asText(""));
                flushPendingSpeak();
                break;
            }
            case "session.closed":
                closed = true;
                listener.onClosed(1000, "session.closed");
                break;
            case "input_audio_buffer.committed":
                listener.onUserSpeechStopped();
                break;
            case "conversation.item.input_audio_transcription.started":
                asrDelta.setLength(0);
                listener.onUserSpeechStarted();
                break;
            case "conversation.item.input_audio_transcription.delta": {
                // 逐字预览：累积起来，completed 事件若不带全文就用它兜底
                String piece = firstText(node, "delta", "text", "transcript");
                if (Fc.isNotBlank(piece)) {
                    asrDelta.append(piece);
                }
                break;
            }
            case "conversation.item.input_audio_transcription.completed": {
                String transcript = firstText(node, "transcript", "text", "delta");
                if (Fc.isBlank(transcript)) {
                    transcript = asrDelta.toString();
                }
                asrDelta.setLength(0);
                if (Fc.isNotBlank(transcript)) {
                    log.info("[Volc-Realtime] 用户说: {}", transcript);
                    listener.onUserTranscript(transcript);
                }
                break;
            }
            case "conversation.item.input_audio_transcription.failed":
                log.warn("[Volc-Realtime] 识别失败: {}", raw);
                break;
            case "response.output_text.delta":
                markResponseStarted();
                break;
            case "response.output_text.done": {
                markResponseStarted();
                String text = firstText(node, "text", "delta");
                if (Fc.isNotBlank(text)) {
                    log.info("[Volc-Realtime] 模型说: {}", text);
                    listener.onBotTranscript(text);
                }
                break;
            }
            case "response.output_audio.started":
                markResponseStarted();
                break;
            case "response.output_audio.delta": {
                markResponseStarted();
                String delta = firstText(node, "delta", "audio");
                if (Fc.isNotBlank(delta)) {
                    try {
                        listener.onBotAudio(Base64.getDecoder().decode(delta));
                    } catch (IllegalArgumentException e) {
                        log.warn("[Volc-Realtime] 音频块 base64 解码失败: {}", e.getMessage());
                    }
                }
                break;
            }
            case "response.output_audio.done":
                listener.onBotAudioDone();
                break;
            case "response.function_call_arguments.done": {
                // 文档里函数调用项放在 items[0]；也兼容直接平铺在事件顶层
                JsonNode item = node.path("items").path(0);
                if (!item.isObject()) {
                    item = node;
                }
                FunctionCallRequest request = new FunctionCallRequest()
                        .setCallId(item.path("call_id").asText(""))
                        .setName(item.path("name").asText(""))
                        .setArguments(item.path("arguments").asText(""));
                log.info("[Volc-Realtime] 模型请求调用工具: name={}, callId={}", request.getName(), request.getCallId());
                listener.onFunctionCall(request);
                break;
            }
            case "response.canceled":
                responseActive = false;
                responseNotified = false;
                log.info("[Volc-Realtime] 服务端已确认打断");
                break;
            case "response.done":
                responseActive = false;
                responseNotified = false;
                reportUsage(node);
                listener.onResponseDone(false);
                break;
            case "error":
                log.error("[Volc-Realtime] 服务端错误: {}", raw);
                listener.onError(raw);
                break;
            default:
                log.debug("[Volc-Realtime] 忽略事件: {}", type);
                break;
        }
    }

    /**
     * 上报 token 用量。
     * <p>火山 duplex 协议的 usage 事件位置不统一：可能平铺在事件顶层，也可能在 {@code response.usage} 下；
     * 字段名两套都有（input_tokens / prompt_tokens），都兼容。取不到就静默跳过，绝不估算。
     */
    private void reportUsage(JsonNode node) {
        JsonNode usage = node.path("usage");
        if (!usage.isObject()) {
            usage = node.path("response").path("usage");
        }
        if (!usage.isObject()) {
            return;
        }
        long input = firstLong(usage, "input_tokens", "prompt_tokens");
        long output = firstLong(usage, "output_tokens", "completion_tokens");
        if (input <= 0 && output <= 0) {
            long total = firstLong(usage, "total_tokens");
            if (total <= 0) {
                return;
            }
            input = total;
        }
        listener.onUsage(input, output);
    }

    private static long firstLong(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.path(key);
            if (value.isNumber()) {
                return value.asLong();
            }
        }
        return 0L;
    }

    private void markResponseStarted() {        responseActive = true;
        if (!responseNotified) {
            responseNotified = true;
            listener.onResponseCreated();
        }
    }

    private void flushPendingSpeak() {
        while (!pendingSpeak.isEmpty() && !closed) {
            String text = pendingSpeak.poll();
            speakText(text);
        }
    }

    // ─────────────────────────── 传输与工具 ───────────────────────────

    private void sendEvent(ObjectNode event) {
        WebSocket socket = ws;
        if (socket == null || closed) {
            return;
        }
        try {
            socket.sendText(event.toString(), true).get(3, TimeUnit.SECONDS);
            log.debug("[Volc-Realtime] 上行事件: {}", event.path("type").asText());
        } catch (Exception e) {
            log.warn("[Volc-Realtime] 上行事件发送失败 type={}==>>{}", event.path("type").asText(), e.getMessage());
        }
    }

    private String modelId() {
        String model = Fc.isNotBlank(config.getModel()) ? config.getModel().trim() : DEFAULT_MODEL;
        // 后台可能把百炼模型名填进来，火山只认 1.2.6.1 这类版本号，做一次兜底
        return model.startsWith("1.") ? model : DEFAULT_MODEL;
    }

    private String voiceId() {
        Object param = config.getModelParams() == null ? null : config.getModelParams().get("volcVoice");
        String candidate = param != null && Fc.isNotBlank(Fc.toStr(param)) ? Fc.toStr(param).trim() : null;
        if (candidate == null && Fc.isNotBlank(config.getVoice())) {
            candidate = config.getVoice().trim();
        }
        if (candidate == null) {
            return DEFAULT_VOICE;
        }
        if (looksLikeVolcVoice(candidate)) {
            return candidate;
        }
        // 智能体的 voice 可能是百炼音色（如 Cherry / longanqian），火山不认，回落默认避免整场合成失败
        log.warn("[Volc-Realtime] 音色[{}]不是火山音色格式, 已回落默认音色[{}]; 可在智能体 modelParams.volcVoice 指定火山音色",
                candidate, DEFAULT_VOICE);
        return DEFAULT_VOICE;
    }

    /**
     * 火山音色 ID 的常见形态（见控制台「音色库」）
     * <ul>
     *   <li>官方预置：zh_female_xxx_bigtts、en_male_xxx_bigtts</li>
     *   <li>流式标贝系：xxx_streaming、BV700_streaming</li>
     *   <li>音色设计 / 复刻 2.0：ICL_uranus_female_zh_xxx_tob_v3 —— 老版本这里只认前两类，
     *       会把 ICL 音色当成"百炼音色"回落默认，直接把后台选的音色作废</li>
     * </ul>
     */
    private static boolean looksLikeVolcVoice(String voice) {
        String lower = voice.toLowerCase();
        return lower.contains("_bigtts") || lower.contains("_streaming")
                || lower.startsWith("icl_") || lower.contains("_tob_v")
                || lower.startsWith("bv") || lower.startsWith("zh_") || lower.startsWith("en_");
    }

    private int paramInt(String key, int defaultValue) {
        if (config.getModelParams() == null) {
            return defaultValue;
        }
        Object value = config.getModelParams().get(key);
        if (value == null || Fc.isBlank(Fc.toStr(value))) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(Fc.toStr(value).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static String firstText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && value.isValueNode() && Fc.isNotBlank(value.asText())) {
                return value.asText();
            }
        }
        return null;
    }

    /** 16bit 单声道 PCM 2 倍线性插值升采样（8kHz→16kHz） */
    private static byte[] upsample2x(byte[] pcm) {
        int sampleCount = pcm.length / 2;
        if (sampleCount == 0) {
            return pcm;
        }
        // 必须是 little-endian：火山输入要求 int16 小端，ByteBuffer 默认是大端会得到乱码音频
        ByteBuffer buffer = ByteBuffer.wrap(new byte[sampleCount * 4]).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < sampleCount; i++) {
            short cur = readSample(pcm, i);
            buffer.putShort(cur);
            short next = i + 1 < sampleCount ? readSample(pcm, i + 1) : cur;
            buffer.putShort((short) ((cur + next) / 2));
        }
        return buffer.array();
    }

    private static short readSample(byte[] pcm, int index) {
        int off = index * 2;
        return (short) ((pcm[off] & 0xFF) | (pcm[off + 1] << 8));
    }

    // ─────────────────────────── WebSocket 监听 ───────────────────────────

    private class WsListener implements WebSocket.Listener {

        @Override
        public void onOpen(WebSocket webSocket) {
            log.debug("[Volc-Realtime] WebSocket 握手完成");
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            synchronized (frameBuffer) {
                frameBuffer.append(data);
                if (last) {
                    String payload = frameBuffer.toString();
                    frameBuffer.setLength(0);
                    try {
                        handleFrame(payload);
                    } catch (Exception e) {
                        log.error("[Volc-Realtime] 事件处理异常==>>{}", e.getMessage(), e);
                    }
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (!closed) {
                closed = true;
                log.info("[Volc-Realtime] 连接关闭: code={}, reason={}", statusCode, reason);
                listener.onClosed(statusCode, reason);
            }
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            log.error("[Volc-Realtime] WebSocket 异常: {}", error.getMessage());
            if (!closed) {
                closed = true;
                listener.onError("火山实时语音连接异常: " + error.getMessage());
            }
        }
    }
}
