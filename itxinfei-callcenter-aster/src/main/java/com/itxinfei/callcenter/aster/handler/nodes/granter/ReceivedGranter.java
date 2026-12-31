package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.util.ObjectUtil;
import jakarta.validation.constraints.NotNull;
import jodd.util.StringPool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

/**
 * 收号
 * <p>
 * 客户不按键时不能一直干等：每次等按键有上限，超时就重播提示音，重播次数用完按"没收到"走下一节点。
 * 没有这层兜底时，客户不说话也不挂断会一直占着线路，流程永远出不来。
 */
@Slf4j
@Component(ReceivedGranter.GRANT_TYPE)
public class ReceivedGranter implements NodeGranter<UserIntent.Node.ReceivedNode> {
    public static final String GRANT_TYPE = "received";

    /** 未配置时默认重播次数（首播 + 2 次重播，共 3 轮） */
    private static final int DEFAULT_RETRY_TIMES = 2;

    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();

    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.ReceivedNode node) {

        // 录音文件名（如 ivr-keypad-prompt）直接当值用：交给 SpEL 会被当成减法表达式求值成 null，整个流程异常挂断
        final String audio = AgiSupport.isSoundFile(node.getJqrask())
                ? node.getJqrask().trim()
                : parser.parseExpression(node.getJqrask()).getValue(nodeContext.getContext(), String.class);

        AgiSupport support = nodeContext.getSupport();
        int retries = node.getRetryTimes() == null || node.getRetryTimes() < 0 ? DEFAULT_RETRY_TIMES : node.getRetryTimes();
        long timeoutMs = node.getTimeout() == null || node.getTimeout() <= 0
                ? AgiSupport.RECEIVED_DEFAULT_TIMEOUT
                : node.getTimeout() * 1000L;

        String result = null;
        for (int attempt = 0; attempt <= retries; attempt++) {
            result = support.received(audio, node.getEnd(), timeoutMs);
            // null=按了结束符/客户挂断，非空=收到按键，空串=超时没等到
            if (support.isHangup() || result == null || !result.isEmpty()) {
                break;
            }
            if (attempt < retries) {
                log.info("收号第 {} 次没等到按键，重播提示音：{}", attempt + 1, audio);
            }
        }

        if (result != null && result.isEmpty()) {
            // 重播用尽仍没按键：当成没收到，交给流程配置的下一节点决定挂机还是继续
            log.info("收号 {} 轮都没等到按键，按未收到处理：{}", retries + 1, audio);
            result = null;
        }

        return NodeResult.builder().nextId(node.getNextNode()).result(ObjectUtil.defaultIfNull(result, StringPool.EMPTY)).build();
    }

}
