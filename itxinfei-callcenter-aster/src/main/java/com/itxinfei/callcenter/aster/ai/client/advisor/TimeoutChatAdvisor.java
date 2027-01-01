package com.itxinfei.callcenter.aster.ai.client.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.core.Ordered;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

/**
 * AI 模型调用统一超时顾问（O-AI-01 / O-T17-02）。
 * <p>
 * 背景：Spring AI 各 starter 均不提供可用的连接/读取超时配置（DeepSeek starter 的
 * spring-configuration-metadata 中没有任何 timeout 键；DashScope starter 虽声明了
 * read-timeout 属性但自动装配从未使用），模型侧不响应时 ChatClient 调用会无限阻塞，
 * 把实时通话线程一起拖死。本类在 advisor 链最外层加一道可配的应用层超时，
 * 覆盖容器内全部 ChatModel（dashscope/deepseek/openai/...）。
 * <p>
 * 口径：
 * <ul>
 *   <li>同步调用（call）：整体超时，切到 {@link Schedulers#boundedElastic()} 后计时；
 *       超时只保证上层不再等待，底层 HTTP 调用不保证被真正取消。</li>
 *   <li>流式调用（stream）：首个响应块超时（含整体空闲），避免「连上了但永远不出 token」。</li>
 *   <li>超时值 &lt;= 0 视为不限，直接放行（用于排查问题时临时关闭）。</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
public class TimeoutChatAdvisor implements CallAdvisor, StreamAdvisor {

    private static final String NAME = "itxinfei-ai-timeout";

    private final long callTimeoutMillis;

    private final long streamFirstChunkTimeoutMillis;

    public TimeoutChatAdvisor(long callTimeoutMillis, long streamFirstChunkTimeoutMillis) {
        this.callTimeoutMillis = callTimeoutMillis;
        this.streamFirstChunkTimeoutMillis = streamFirstChunkTimeoutMillis;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        if (callTimeoutMillis <= 0) {
            return chain.nextCall(request);
        }
        // 同步调用是阻塞语义，必须切线程才能计时；超时后抛业务侧可读文案，交由各调用点既有 catch 兜底
        return Mono.fromCallable(() -> chain.nextCall(request))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(Duration.ofMillis(callTimeoutMillis),
                        Mono.error(() -> new IllegalStateException(
                                "AI 模型调用超时（" + callTimeoutMillis + "ms），已放弃等待")))
                .block();
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        if (streamFirstChunkTimeoutMillis <= 0) {
            return chain.nextStream(request);
        }
        return chain.nextStream(request)
                .timeout(Duration.ofMillis(streamFirstChunkTimeoutMillis),
                        Flux.error(() -> new IllegalStateException(
                                "AI 模型响应超时（" + streamFirstChunkTimeoutMillis + "ms 内无首个响应块）")));
    }

    @Override
    public String getName() {
        return NAME;
    }

    /**
     * 置于链首：超时预算要覆盖整条 advisor 链（含检索、记忆、工具调用），而不仅仅是模型调用本身。
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

}
