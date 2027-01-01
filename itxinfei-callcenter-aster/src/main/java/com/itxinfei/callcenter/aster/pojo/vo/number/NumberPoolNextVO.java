package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 取号结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class NumberPoolNextVO {

    @Schema(description = "号码ID")
    private Long numberId;

    @Schema(description = "电话号码，外呼时作为主叫显号")
    private String phone;

    @Schema(description = "归属地")
    private String area;

    @Schema(description = "号码池ID")
    private Long poolId;

    @Schema(description = "取号策略 1:随机 2:轮询")
    private Integer poolType;
}
