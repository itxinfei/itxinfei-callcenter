package com.itxinfei.callcenter.aster.handler.nodes.granter;

import cn.hutool.core.map.MapBuilder;
import com.itxinfei.callcenter.aster.handler.nodes.*;
import com.itxinfei.callcenter.aster.service.IProcessService;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.support.CallcenterSpelExpressionParser;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.handler.nodes.*;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.*;

/**
 * 子流程
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component(ChildGranter.GRANT_TYPE)
public class ChildGranter implements NodeGranter<UserIntent.Node.ChildNodes> {

    public static final String GRANT_TYPE = "childNodes";


    private final SpelExpressionParser parser = new CallcenterSpelExpressionParser();

    @Autowired
    private IProcessService processService;

    @Lazy
    @Autowired
    private NodeGranterFactory nodeGranterFactory;

    @Override
    public @NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, UserIntent.Node.ChildNodes node) {

        List<? extends UserIntent.Node> list = processService.findCompleteFlow(node.getIntentId());
        if (Fc.isNotEmpty(list)){
            Map<String, Object> context = MapBuilder.<String, Object>create()
                    .put(IVR_LAST_RESULT, lastResult)
                    .put(IVR_LAST_MSG, nodeContext.getParams().get(IVR_LAST_MSG))
                    .put(IVR_ISSUE, parser.parseExpression(node.getIssue()).getValue(nodeContext.getContext())).build();

            NodeState nodeState = new NodeState(list, nodeGranterFactory);
            Object result = nodeState.proceed(nodeContext.getSupport(), context);

            log.info("子流程返回结果===>>{}", result);

            return NodeResult
                    .builder()
                    .nextId(node.getNextNode())
                    .result(result)
                    .build();
        }

        return NodeResult.builder().nextId(node.getNextNode()).build();
    }
}
