package com.itxinfei.callcenter.aster.pojo.vo.schedule;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 日程查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ScheduleQueryVO {

    @Schema(description = "日程名称，模糊匹配")
    private String name;

    @Schema(description = "类型 0:指定时间 1:相对时间")
    private Integer type;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
