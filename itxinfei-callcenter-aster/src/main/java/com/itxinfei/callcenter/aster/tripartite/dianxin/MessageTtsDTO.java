package com.itxinfei.callcenter.aster.tripartite.dianxin;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MessageTtsDTO(
        Integer status,
        String statusMsg,
        String sid,
        Result result
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Result(
            String audio,
            Integer audioLen,
            Boolean isEnd
    ) {}

}