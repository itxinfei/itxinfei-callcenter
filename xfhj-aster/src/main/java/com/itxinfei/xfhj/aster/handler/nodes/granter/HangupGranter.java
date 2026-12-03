package com.itxinfei.xfhj.aster.handler.nodes.granter;

import com.itxinfei.xfhj.aster.service.support.VoicePathResolver;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.aster.handler.nodes.NodeContext;
import com.itxinfei.xfhj.aster.handler.nodes.NodeGranter;
import com.itxinfei.xfhj.aster.handler.nodes.NodeResult;
import com.itxinfei.xfhj.aster.pojo.UserIntent;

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
        return NodeResult.builder().nextId(node.getNextNode()).build();
    }
}
