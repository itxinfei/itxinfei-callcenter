package com.itxinfei.callcenter.aster.ai.client;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.DefaultChatClient;
import org.springframework.ai.chat.client.advisor.ChatModelCallAdvisor;
import org.springframework.ai.chat.client.advisor.ChatModelStreamAdvisor;
import org.springframework.ai.chat.client.advisor.DefaultAroundAdvisorChain;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisorChain;
import org.springframework.ai.chat.client.advisor.observation.AdvisorObservationConvention;
import org.springframework.ai.chat.client.observation.ChatClientObservationConvention;
import org.springframework.ai.chat.client.observation.DefaultChatClientObservationConvention;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.content.Media;
import org.springframework.ai.template.TemplateRenderer;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.lang.Nullable;
import com.itxinfei.callcenter.aster.ai.client.advisor.TimeoutChatAdvisor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * chatclient request spec
 * <p>
 * spring-ai 2.x 变化适配：
 * <ul>
 *   <li>Spec 构造器不再接收 toolNames 与 ChatOptions 实例（改传 ChatOptions.Builder 与 ToolCallingAdvisor.Builder）</li>
 *   <li>工具名不再进入 ChatOptions，由本类持有并在请求构建期经 ToolCallbackResolver 解析</li>
 *   <li>options() 重载兼容 1.x 直接传 ChatOptions 实例的用法</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
public class CallcenterChatClientRequestSpec extends DefaultChatClient.DefaultChatClientRequestSpec {

    private static final ChatClientObservationConvention DEFAULT_CHAT_CLIENT_OBSERVATION_CONVENTION = new DefaultChatClientObservationConvention();

    private final ObservationRegistry observationRegistry;

    private final ChatClientObservationConvention chatClientObservationConvention;

    @Nullable
    private final AdvisorObservationConvention advisorObservationConvention;

    private final ChatModel chatModel;

    private final ChatClientRequestBuilder chatClientRequestBuilder;

    /**
     * 统一超时顾问（O-AI-01 / O-T17-02）：置于 advisor 链最外层，覆盖模型调用与全部内置/自定义 advisor
     */
    @Nullable
    private final TimeoutChatAdvisor timeoutAdvisor;

    private final List<Advisor> advisors = new ArrayList<>();

    /**
     * 工具名列表，请求构建期经 ToolCallbackResolver 解析为 ToolCallback
     */
    private final List<String> toolNames = new ArrayList<>();

    /**
     * 通过 {@link #options(ChatOptions)} 直接设置的选项实例（1.x 用法）
     */
    @Nullable
    private ChatOptions chatOptions;

    /**
     * 通过 {@link #options(ChatOptions.Builder)} 设置的选项构建器（2.x 用法）
     */
    @Nullable
    private ChatOptions.Builder<?> optionsBuilder;

    /**
     * 获取当前请求关联的 ChatModel
     */
    public ChatModel getChatModel() {
        return chatModel;
    }

    /**
     * 获取当前请求的工具名列表
     */
    public List<String> getToolNames() {
        return toolNames;
    }

    /**
     * 获取当前请求的选项（优先取直接设置的实例，其次取构建器产物）
     */
    @Nullable
    public ChatOptions getChatOptions() {
        if (chatOptions != null) {
            return chatOptions;
        }
        return optionsBuilder != null ? optionsBuilder.build() : null;
    }

    /**
     * 追加工具名（1.x API 兼容）
     */
    public ChatClient.ChatClientRequestSpec toolNames(String... names) {
        this.toolNames.addAll(List.of(names));
        return this;
    }

    /**
     * 1.x 兼容：直接传 ChatOptions 实例
     */
    public ChatClient.ChatClientRequestSpec options(@Nullable ChatOptions chatOptions) {
        this.chatOptions = chatOptions;
        return this;
    }

    /**
     * 2.x 形式：接收 ChatOptions.Builder，记录到本地供请求构建期读取
     */
    @Override
    public <B extends ChatOptions.Builder<?>> ChatClient.ChatClientRequestSpec options(B customizer) {
        this.optionsBuilder = customizer;
        return this;
    }

    public CallcenterChatClientRequestSpec(ChatModel chatModel, @Nullable String userText, Map<String, Object> userParams, Map<String, Object> userMetadata, @Nullable String systemText, Map<String, Object> systemParams, Map<String, Object> systemMetadata, List<ToolCallback> toolCallbacks, List<ToolCallbackProvider> toolCallbackProviders, List<org.springframework.ai.chat.messages.Message> messages, List<Media> media, List<Advisor> advisors, Map<String, Object> advisorParams, ObservationRegistry observationRegistry, @Nullable ChatClientObservationConvention chatClientObservationConvention, Map<String, Object> toolContext, @Nullable TemplateRenderer templateRenderer, @Nullable AdvisorObservationConvention advisorObservationConvention, ChatClientRequestBuilder chatClientRequestBuilder, @Nullable TimeoutChatAdvisor timeoutAdvisor) {
        // spring-ai 2.x 构造器：toolNames 移除、ChatOptions 改为 Builder、末尾新增 ToolCallingAdvisor.Builder
        super(chatModel, userText, userParams, userMetadata, systemText, systemParams, systemMetadata, toolCallbacks, toolCallbackProviders, messages, media, null, advisors, advisorParams, observationRegistry, chatClientObservationConvention, toolContext, templateRenderer, advisorObservationConvention, ToolCallingAdvisor.builder());
        this.observationRegistry = observationRegistry;
        this.advisorObservationConvention = advisorObservationConvention;
        this.advisors.addAll(advisors);
        this.chatModel = chatModel;
        this.chatClientObservationConvention = chatClientObservationConvention != null ? chatClientObservationConvention : DEFAULT_CHAT_CLIENT_OBSERVATION_CONVENTION;
        this.chatClientRequestBuilder = chatClientRequestBuilder;
        this.timeoutAdvisor = timeoutAdvisor;
    }

    @Override
    public ChatClient.CallResponseSpec call() {
        BaseAdvisorChain advisorChain = buildAdvisorChain();
        return new DefaultChatClient.DefaultCallResponseSpec(chatClientRequestBuilder.builder(this), advisorChain,
                this.observationRegistry, this.chatClientObservationConvention);
    }

    @Override
    public ChatClient.StreamResponseSpec stream() {
        BaseAdvisorChain advisorChain = buildAdvisorChain();
        return new DefaultChatClient.DefaultStreamResponseSpec(chatClientRequestBuilder.builder(this), advisorChain,
                this.observationRegistry, this.chatClientObservationConvention);
    }

    private BaseAdvisorChain buildAdvisorChain() {
        // At the stack bottom add the model call advisors.
        // They play the role of the last advisors in the advisor chain.
        // 复制成局部链：同一 spec 多次 call()/stream() 不会重复追加 model advisor。
        List<Advisor> chain = new ArrayList<>(this.advisors);
        // 超时顾问放链首（O-AI-01 / O-T17-02）：预算覆盖检索、记忆、工具调用等全部前置 advisor
        if (timeoutAdvisor != null) {
            chain.add(0, timeoutAdvisor);
        }
        chain.add(ChatModelCallAdvisor.builder().chatModel(this.chatModel).build());
        chain.add(ChatModelStreamAdvisor.builder().chatModel(this.chatModel).build());

        return DefaultAroundAdvisorChain.builder(this.observationRegistry)
                .observationConvention(this.advisorObservationConvention)
                .pushAll(chain)
                .build();
    }

}
