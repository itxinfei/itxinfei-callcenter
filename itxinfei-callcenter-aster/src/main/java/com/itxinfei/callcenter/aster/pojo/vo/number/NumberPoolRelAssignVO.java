package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 号码池分配入参
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class NumberPoolRelAssignVO {

    @Schema(description = "号码ID")
    @NotNull(message = "号码ID不能为空")
    private Long numberId;

    @Schema(description = "权重，随机策略下生效")
    private Integer weight;
}
