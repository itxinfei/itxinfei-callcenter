package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.text.StrPool;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.ai.client.ChatClients;
import com.itxinfei.callcenter.aster.ai.client.CallcenterChatOptions;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;


/**
 * 信息提取
 */
@Slf4j
@Component(ExtractGranter.GRANT_TYPE)
@RequiredArgsConstructor
public class ExtractGranter implements NodeGranter<UserIntent.Node.ExtractNode> {

    public static final String GRANT_TYPE = "extract";

    /**
     * 系统提示词
     */
    private static final String SYSTEM_PROMPT = "EXTRACT_SYSTEM_PROMPT";

    /**
     * 提示词模板
     */
    private static final String PROMPT_TEMPLATE = "EXTRACT_USER_PROMPT";

    private final ThreadPoolTaskExecutor taskExecutor;

    /** 大模型客户端惰性获取：未配置 API Key 时 Bean 不存在，槽位提取返回空对象 */
    private final ObjectProvider<ChatClients> chatClientsProvider;
    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();

    @Override
    public NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.ExtractNode node) {

        String text = parser.parseExpression(node.getText()).getValue(nodeContext.getContext(), String.class);

        // 如果原始文本是空的则直接返回空
        if (Fc.isBlank(text)) {
            return NodeResult.builder()
                    .nextId(node.getNextNode())
                    .result(new JSONObject())
                    .build();
        }

        CompletableFuture<JSONObject> future = CompletableFuture.supplyAsync(()-> {
            ChatClients chatClients = chatClientsProvider.getIfAvailable();
            if (chatClients == null) {
                log.warn("未配置大模型（缺少 API Key），槽位提取返回空, 原始文本={}", text);
                return new JSONObject();
            }
            String varInfo = chatClients.client()
                    .prompt()
                    .options(CallcenterChatOptions.builder()
                            .temperature(0.5)
                            .maxTokens(1000)
                            .jsonMode()
                            )
                    .system(SYSTEM_PROMPT)
                    .user(u -> u.text(PROMPT_TEMPLATE)
                            .param("text", text)
                            .param("keys", node.getKeys().entrySet().stream()
                                    .map(entry -> " - " + entry.getKey() + "：" + entry.getValue())
                                    .collect(Collectors.joining(StrPool.LF)))
                    )
                    .call()
                    .content();

            log.info("大模型返回得信息====>>{}", varInfo);
            if (JSONUtil.isTypeJSONObject(varInfo)){
                return JSON.parseObject(varInfo);
            } else {
                log.error("信息提取失败[原始文本={}], 提取结果==>>{}；提取信息=>{}", text, varInfo, node.getKeys());
                return new JSONObject();
            }
        }, taskExecutor);

        try {
            return NodeResult.builder()
                    .nextId(node.getNextNode())
                    .result(node.getAsync()?future:future.get(1, TimeUnit.MINUTES))
                    .build();
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            log.warn("信息提取失败[原始文本={}], 异常==>>{}", text, e.getMessage());
            return NodeResult.builder()
                    .nextId(node.getNextNode())
                    .result(new JSONObject())
                    .build();
        }
    }

}
