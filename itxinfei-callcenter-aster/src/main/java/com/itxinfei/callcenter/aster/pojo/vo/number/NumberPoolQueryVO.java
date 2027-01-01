package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 号码池查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class NumberPoolQueryVO {

    @Schema(description = "号码池名称，模糊匹配")
    private String name;

    @Schema(description = "取号策略 1:随机 2:轮询")
    private Integer type;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
