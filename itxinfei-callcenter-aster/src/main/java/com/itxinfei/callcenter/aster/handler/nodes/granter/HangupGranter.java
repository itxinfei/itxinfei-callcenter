package com.itxinfei.callcenter.aster.handler.nodes.granter;

import com.itxinfei.callcenter.aster.service.support.VoicePathResolver;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.handler.nodes.NodeContext;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranter;
import com.itxinfei.callcenter.aster.handler.nodes.NodeResult;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

/**
 * 挂断
 */
@Slf4j
@Component(HangupGranter.GRANT_TYPE)
@RequiredArgsConstructor
public class HangupGranter implements NodeGranter<UserIntent.Node.HangupNode> {

    public static final String GRANT_TYPE = "hangup";

    private final VoicePathResolver voicePathResolver;

    @SneakyThrows
    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.HangupNode node) {
        if (Fc.isNotBlank(node.getMessage())){
            nodeContext.getSupport().playback(voicePathResolver.resolve(node.getMessage()));
        }
        nodeContext.getSupport().hangup();
        // 挂断即终态：不再返回 nextNode，否则会按配置继续执行后续节点（实测 hangup 后仍 playback，D-T2-01）
        return NodeResult.builder().build();
    }
}
