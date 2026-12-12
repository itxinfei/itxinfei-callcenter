package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Lookup;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.handler.nodes.NodeGranterFactory;
import com.itxinfei.callcenter.aster.handler.nodes.NodeState;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import com.itxinfei.callcenter.aster.service.IvrService;
import com.itxinfei.callcenter.aster.utils.StrNumber;

import java.util.List;

@Service
@RequiredArgsConstructor
public abstract class IvrServiceImpl implements IvrService {

    private final NodeGranterFactory nodeGranterFactory;
    @Lookup
    protected abstract NodeState createNodeState(List<? extends UserIntent.Node> nodes, NodeGranterFactory nodeGranterFactory);

    @Override
    public String executeNode(final AgiSupport support, List<? extends UserIntent.Node> nodes) {
        NodeState nodeState = createNodeState(nodes, nodeGranterFactory);
        return StrNumber.coverChinese(StrUtil.removeAny(StrUtil.cleanBlank(Fc.toStr(nodeState.proceed(support))), "*", "-","/","\\"), Boolean.TRUE);
    }

}
