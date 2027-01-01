package com.itxinfei.callcenter.aster.ai.client;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.DefaultChatClient;
import org.springframework.ai.chat.client.advisor.observation.AdvisorObservationConvention;
import org.springframework.ai.chat.client.observation.ChatClientObservationConvention;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.lang.Nullable;
import org.springframework.util.Assert;
import com.itxinfei.callcenter.aster.ai.client.advisor.TimeoutChatAdvisor;

/**
 * 自定义 ChatClient 实现
 * <p>
 * 继承 DefaultChatClient，覆写 prompt() 方法以使用 {@link CallcenterChatClientRequestSpec}
 * 替代默认的 DefaultChatClientRequestSpec，实现自定义的请求处理逻辑。
 *
 * @author itxinfei（心飞为你飞）
 */
public class CallcenterChatClient extends DefaultChatClient {

    private final ChatModel chatModel;
    private final ObservationRegistry observationRegistry;
    @Nullable
    private final ChatClientObservationConvention chatClientObservationConvention;
    @Nullable
    private final AdvisorObservationConvention advisorObservationConvention;
    private final ChatClientRequestBuilder chatClientRequestBuilder;

    /**
     * 统一超时顾问（O-AI-01 / O-T17-02），透传给请求 spec
     */
    @Nullable
    private final TimeoutChatAdvisor timeoutAdvisor;

    public CallcenterChatClient(DefaultChatClientRequestSpec defaultChatClientRequest,
                            ChatModel chatModel,
                            ChatClientRequestBuilder chatClientRequestBuilder,
                            ObservationRegistry observationRegistry,
                            @Nullable ChatClientObservationConvention chatClientObservationConvention,
                            @Nullable AdvisorObservationConvention advisorObservationConvention,
                            @Nullable TimeoutChatAdvisor timeoutAdvisor) {
        super(defaultChatClientRequest);
        this.chatModel = chatModel;
        this.observationRegistry = observationRegistry;
        this.chatClientObservationConvention = chatClientObservationConvention;
        this.advisorObservationConvention = advisorObservationConvention;
        this.chatClientRequestBuilder = chatClientRequestBuilder;
        this.timeoutAdvisor = timeoutAdvisor;
    }

    @Override
    public ChatClient.ChatClientRequestSpec prompt() {
        // 通过 super.prompt() 获取带有 Builder 配置默认值的 DefaultChatClientRequestSpec 副本
        DefaultChatClientRequestSpec defaultSpec = (DefaultChatClientRequestSpec) super.prompt();
        return toCallcenterSpec(defaultSpec);
    }

    @Override
    public ChatClient.ChatClientRequestSpec prompt(String content) {
        Assert.hasText(content, "content cannot be null or empty");
        return prompt(new Prompt(content));
    }

    @Override
    public ChatClient.ChatClientRequestSpec prompt(Prompt prompt) {
        Assert.notNull(prompt, "prompt cannot be null");
        // 通过 super.prompt(prompt) 获取已应用 Prompt 内容的 DefaultChatClientRequestSpec
        DefaultChatClientRequestSpec defaultSpec = (DefaultChatClientRequestSpec) super.prompt(prompt);
        return toCallcenterSpec(defaultSpec);
    }

    /**
     * 将 DefaultChatClientRequestSpec 转换为 CallcenterChatClientRequestSpec
     * <p>
     * spring-ai 2.x 起父类 Spec 不再暴露 toolNames 与 ChatOptions，
     * 工具名与选项由 CallcenterChatClientRequestSpec 通过自身 options()/toolNames() 记录。
     */
    private CallcenterChatClientRequestSpec toCallcenterSpec(DefaultChatClientRequestSpec spec) {
        return new CallcenterChatClientRequestSpec(
                chatModel,
                spec.getUserText(),
                spec.getUserParams(),
                spec.getUserMetadata(),
                spec.getSystemText(),
                spec.getSystemParams(),
                spec.getSystemMetadata(),
                spec.getToolCallbacks(),
                spec.getToolCallbackProviders(),
                spec.getMessages(),
                spec.getMedia(),
                spec.getAdvisors(),
                spec.getAdvisorParams(),
                observationRegistry,
                chatClientObservationConvention,
                spec.getToolContext(),
                spec.getTemplateRenderer(),
                advisorObservationConvention,
                chatClientRequestBuilder,
                timeoutAdvisor
        );
    }
}
