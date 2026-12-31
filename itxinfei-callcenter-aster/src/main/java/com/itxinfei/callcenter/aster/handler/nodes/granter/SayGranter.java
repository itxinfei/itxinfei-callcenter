package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.util.ObjectUtil;
import com.itxinfei.callcenter.aster.service.support.VoicePathResolver;
import jakarta.validation.constraints.NotNull;
import jodd.util.StringPool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.IVR_LAST_MSG;

/**
 * 播放内容
 */
@Slf4j
@Component(SayGranter.GRANT_TYPE)
@RequiredArgsConstructor
public class SayGranter implements NodeGranter<UserIntent.Node.SayNode> {
    public static final String GRANT_TYPE = "say";
    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();
    private final VoicePathResolver voicePathResolver;

    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.SayNode node) {

        // 录音文件名（如 queue-busy）直接当值用：交给 SpEL 会被当成减法表达式求值成 null
        String say = AgiSupport.isSoundFile(node.getPlay())
                ? node.getPlay().trim()
                : parser.parseExpression(node.getPlay()).getValue(nodeContext.getContext(), String.class);
        String play = voicePathResolver.resolve(say);
        nodeContext.getSupport().playback(play);
        nodeContext.put(IVR_LAST_MSG, play);

        NodeResult.NodeResultBuilder builder = NodeResult.builder().nextId(node.getNextNode());
        if (Fc.isBlank(node.getResult())) {
            return builder.build();
        }
        return builder.result(ObjectUtil.defaultIfNull(parser.parseExpression(node.getResult()).getValue(nodeContext.getContext(), String.class), StringPool.EMPTY)).build();
    }

}
