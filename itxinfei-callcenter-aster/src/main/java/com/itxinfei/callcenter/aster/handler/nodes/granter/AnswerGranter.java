package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.util.ObjectUtil;
import jakarta.validation.constraints.NotNull;
import jodd.util.StringPool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.dto.AsrIdle;
import com.itxinfei.callcenter.aster.internal.dto.AsrNoInterrupt;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.IVR_LAST_MSG;

/**
 * 收取录音
 */
@Slf4j
@Component(AnswerGranter.GRANT_TYPE)
public class AnswerGranter implements NodeGranter<UserIntent.Node.AnswerNode> {
    public static final String GRANT_TYPE = "answer";
    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();

    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.AnswerNode node) {
        String audio = "";
        if (Fc.isNotBlank(node.getJqrask())) {
            // 录音文件名（如 ivr-welcome）直接当值用：交给 SpEL 会被当成减法表达式求值成 null
            audio = AgiSupport.isSoundFile(node.getJqrask())
                    ? node.getJqrask().trim()
                    : parser.parseExpression(node.getJqrask()).getValue(nodeContext.getContext(), String.class);
            nodeContext.put(IVR_LAST_MSG, audio);
        }

        AsrIdle asrIdle = null;
        if (node.getSilencePrompt()) {
            asrIdle = new AsrIdle(Duration.ofSeconds(node.getSilenceDuration()), node.getSilenceSay());
        }

        List<AsrNoInterrupt> asrNoInterrupt = new ArrayList<>();
        if (Fc.isNotEmpty(node.getNoInterrupt())) {
            node.getNoInterrupt().forEach(noInterrupt -> {
                noInterrupt.getWord().forEach(word -> {
                    asrNoInterrupt.add(new AsrNoInterrupt(word, noInterrupt.getPrecise()));
                });
            });
        }

        String result = nodeContext.getSupport().radio(audio, asrIdle, asrNoInterrupt);
        return NodeResult.builder()
                .nextId(node.getNextNode())
                .result(ObjectUtil.defaultIfNull(result, StringPool.EMPTY))
                .build();
    }

}
