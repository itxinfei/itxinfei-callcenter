package com.itxinfei.callcenter.aster.realtime.cascaded;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.util.Fc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI Chat Completions 兼容客户端（级联模式的"大脑"）
 * <br/>
 * 只依赖 HTTP + JSON，不绑定任何厂商 SDK：DeepSeek、火山方舟、智谱、Kimi、百川、阶跃、零一万物、
 * MiniMax、混元、千帆、百炼 compatible-mode 等提供 OpenAI 兼容接口的端点都能直接接入，
 * 换厂商只改后台模型的 url / model / apiKey，无需改代码。
 * <br/>
 * 地址规则：后台填到版本号即可（如 {@code https://api.deepseek.com/v1}、
 * {@code https://dashscope.aliyuncs.com/compatible-mode/v1}），本类自动补 {@code /chat/completions}；
 * 若填的是完整路径则原样使用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class OpenAiChatClient {

    /** 单次对话请求超时（秒）：电话场景宁可快失败也不要长时间静默 */
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final HttpClient http;
    private final ObjectMapper objectMapper;

    public OpenAiChatClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * 一轮对话补全的结果
     *
     * @param text             模型回复文本（已 trim）
     * @param promptTokens     输入 token，服务端未上报时为 0
     * @param completionTokens 输出 token，服务端未上报时为 0
     */
    public record ChatResult(String text, long promptTokens, long completionTokens) {
    }

    /**
     * 一轮对话补全（只要文本，历史调用方保持原样）
     *
     * @param baseUrl      OpenAI 兼容端点基地址
     * @param apiKey       密钥
     * @param model        模型标识
     * @param messages     消息列表（role/content）
     * @param temperature  温度，null 走接口默认
     * @return 模型回复文本，异常情况抛 RuntimeException
     */
    public String chat(String baseUrl, String apiKey, String model,
                       List<Map<String, Object>> messages, Double temperature) {
        return chatWithUsage(baseUrl, apiKey, model, messages, temperature).text();
    }

    /**
     * 一轮对话补全，并带回服务端 usage（通话成本统计用）
     *
     * @param baseUrl      OpenAI 兼容端点基地址
     * @param apiKey       密钥
     * @param model        模型标识
     * @param messages     消息列表（role/content）
     * @param temperature  温度，null 走接口默认
     * @return 回复文本 + token 用量，异常情况抛 RuntimeException
     */
    public ChatResult chatWithUsage(String baseUrl, String apiKey, String model,
                                    List<Map<String, Object>> messages, Double temperature) {
        if (Fc.isBlank(baseUrl)) {
            throw new IllegalArgumentException("级联模式未配置模型地址（需填写 OpenAI 兼容接口基地址）");
        }
        if (Fc.isBlank(model)) {
            throw new IllegalArgumentException("级联模式未配置模型标识");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        if (Fc.notNull(temperature)) {
            body.put("temperature", temperature);
        }
        // 非流式：电话场景每条回复都不长，整段拿完再 TTS，避免增量文本切碎语音
        body.put("stream", false);
        // 只取文本内容，不要调用方拿到多余结构
        body.put("max_tokens", 512);

        String payload;
        try {
            payload = objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException("级联模式请求体序列化失败: " + e.getMessage(), e);
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(endpoint(baseUrl)))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload));
        if (Fc.isNotBlank(apiKey)) {
            builder.header("Authorization", "Bearer " + apiKey);
        }

        try {
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("对话接口返回 HTTP " + response.statusCode()
                        + "：" + abbreviate(response.body()));
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new IllegalStateException("对话接口未返回 choices：" + abbreviate(response.body()));
            }
            String content = choices.get(0).path("message").path("content").asText("");
            if (Fc.isBlank(content)) {
                throw new IllegalStateException("对话接口返回空内容：" + abbreviate(response.body()));
            }
            // usage 是可选字段：部分兼容实现不返回，不报错，按 0 记录
            JsonNode usage = root.path("usage");
            long promptTokens = usage.path("prompt_tokens").asLong(usage.path("input_tokens").asLong(0L));
            long completionTokens = usage.path("completion_tokens").asLong(usage.path("output_tokens").asLong(0L));
            return new ChatResult(content.trim(), promptTokens, completionTokens);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("对话请求被中断", e);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("对话请求失败: " + e.getMessage(), e);
        }
    }

    /** 补齐 chat/completions 路径，已填完整路径则原样使用 */
    static String endpoint(String baseUrl) {
        String url = baseUrl.trim();
        if (url.endsWith("/chat/completions")) {
            return url;
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url + "/chat/completions";
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }
}
