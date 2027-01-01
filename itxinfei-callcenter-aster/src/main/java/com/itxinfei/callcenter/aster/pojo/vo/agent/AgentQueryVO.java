package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 智能体查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class AgentQueryVO {

    @Schema(description = "名称，模糊匹配")
    private String name;

    @Schema(description = "厂商")
    private String provider;

    @Schema(description = "状态 0:停用 1:启用")
    private Boolean status;
}
