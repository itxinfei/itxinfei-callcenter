package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼任务号码查询
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundPhoneQueryVO {

    @Schema(description = "号码，模糊匹配")
    private String phone;

    @Schema(description = "拨打状态 0:未拨打 1:已拨打 2:拨打中")
    private Integer status;

    @Schema(description = "拨打结果，见 CALL_STATE 字典")
    private Integer callResult;
}
