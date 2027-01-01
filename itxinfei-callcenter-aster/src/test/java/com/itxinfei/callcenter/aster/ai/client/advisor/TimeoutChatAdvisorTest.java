package com.itxinfei.callcenter.aster.ai.client.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * TimeoutChatAdvisor 单测（O-AI-01 / O-T17-02）：超时文案、放行口径、关闭开关。
 *
 * @author itxinfei（心飞为你飞）
 */
class TimeoutChatAdvisorTest {

    private final ChatClientRequest request = mock(ChatClientRequest.class);

    private final ChatClientResponse response = mock(ChatClientResponse.class);

    @Test
    void callReturnsModelResponseWhenFastEnough() {
        CallAdvisorChain chain = mock(CallAdvisorChain.class);
        when(chain.nextCall(any())).thenReturn(response);

        ChatClientResponse result = new TimeoutChatAdvisor(5_000L, 5_000L).adviseCall(request, chain);

        assertThat(result).isSameAs(response);
    }

    @Test
    void callTimesOutWithReadableMessage() {
        CallAdvisorChain chain = mock(CallAdvisorChain.class);
        when(chain.nextCall(any())).thenAnswer(invocation -> {
            Thread.sleep(2_000L);
            return response;
        });

        TimeoutChatAdvisor advisor = new TimeoutChatAdvisor(100L, 100L);
        assertThatThrownBy(() -> advisor.adviseCall(request, chain))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AI 模型调用超时");
    }

    @Test
    void callPassThroughWhenTimeoutDisabled() {
        CallAdvisorChain chain = mock(CallAdvisorChain.class);
        when(chain.nextCall(any())).thenReturn(response);

        ChatClientResponse result = new TimeoutChatAdvisor(0L, 0L).adviseCall(request, chain);

        assertThat(result).isSameAs(response);
    }

    @Test
    void streamPassesFirstChunk() {
        StreamAdvisorChain chain = mock(StreamAdvisorChain.class);
        when(chain.nextStream(any())).thenReturn(Flux.just(response));

        assertThat(new TimeoutChatAdvisor(5_000L, 5_000L).adviseStream(request, chain).collectList().block())
                .containsExactly(response);
    }

    @Test
    void streamTimesOutWhenNoFirstChunk() {
        StreamAdvisorChain chain = mock(StreamAdvisorChain.class);
        when(chain.nextStream(any())).thenReturn(Flux.never());

        TimeoutChatAdvisor advisor = new TimeoutChatAdvisor(5_000L, 100L);
        assertThatThrownBy(() -> advisor.adviseStream(request, chain).blockFirst())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AI 模型响应超时");
    }

}
