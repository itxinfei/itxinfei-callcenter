package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 号码池内的号码
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class NumberPoolRelVO {

    @Schema(description = "号码ID")
    private Long numberId;

    @Schema(description = "电话号码")
    private String phone;

    @Schema(description = "号码类型 1:主叫显号 2:被叫显号")
    private Integer type;

    @Schema(description = "归属地")
    private String area;

    @Schema(description = "权重")
    private Integer weight;

    @Schema(description = "号码是否启用")
    private Boolean enabled;
}
