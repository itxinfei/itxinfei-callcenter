package com.itxinfei.callcenter.aster.handler.nodes;


import jakarta.validation.constraints.NotNull;
import com.itxinfei.callcenter.aster.pojo.UserIntent;

public interface NodeGranter<T extends UserIntent.Node> {

	@NotNull NodeResult grant(NodeContext nodeContext, Object lastResult, T node) ;

}
