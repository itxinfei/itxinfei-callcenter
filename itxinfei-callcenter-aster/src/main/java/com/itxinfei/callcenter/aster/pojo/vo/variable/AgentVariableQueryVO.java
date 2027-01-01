package com.itxinfei.callcenter.aster.pojo.vo.variable;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 智能体变量查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体变量查询条件")
public class AgentVariableQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "变量名称，模糊匹配")
    private String name;

    @Schema(description = "启用状态；库里是 0/1，用 Boolean 传 true/false")
    private Boolean status;
}
