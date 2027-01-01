package com.itxinfei.callcenter.aster.handler.nodes;

import lombok.Builder;
import lombok.extern.jackson.Jacksonized;

/**
 * @author itxinfei（心飞为你飞）
 */
@Builder
@Jacksonized
public record NodeResult(String nextId, Object result) {

}
