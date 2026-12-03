package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.xfhj.aster.pojo.UserIntent;

import java.util.List;

public interface IvrService {
    String executeNode(final AgiSupport support, List<? extends UserIntent.Node> nodes);
}
