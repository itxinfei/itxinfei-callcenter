package com.itxinfei.callcenter.aster.pojo.vo.intercept;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼拦截记录查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class InterceptLogQueryVO {

    @Schema(description = "号码，模糊匹配（库里是掩码后的号码）")
    private String phone;

    @Schema(description = "场景 manual:坐席手动外呼 predictive:预测外呼")
    private String scene;

    @Schema(description = "规则 DNC/QUIET_PERIOD/BUDGET_STOP/RATE_LIMIT")
    private String ruleType;

    @Schema(description = "命中层级 GLOBAL/TENANT/OVERRIDE")
    private String ruleLevel;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "开始时间 yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束时间 yyyy-MM-dd HH:mm:ss")
    private String endTime;
}
