package com.itxinfei.callcenter.aster.handler.nodes;

import lombok.Builder;
import lombok.extern.jackson.Jacksonized;

/**
 * @author itxinfei
 */
@Builder
@Jacksonized
public record NodeResult(String nextId, Object result) {

}
