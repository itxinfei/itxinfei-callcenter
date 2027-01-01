package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 禁呼名单查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class DncQueryVO {

    @Schema(description = "号码，模糊匹配")
    private String phone;

    @Schema(description = "来源 1:手动录入 2:通话标记拉黑 3:名单导入")
    private Integer source;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
