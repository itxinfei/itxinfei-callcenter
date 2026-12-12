package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

import java.util.List;

public interface IvrService {
    String executeNode(final AgiSupport support, List<? extends UserIntent.Node> nodes);
}
