package com.itxinfei.callcenter.aster.pojo.vo.seat;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import cn.hutool.core.date.DatePattern;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 坐席排班列表行：排班记录本身 + 坐席与班次的展示字段。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatSchedulePageVO implements Serializable {

    @Schema(description = "排班ID")
    private Long id;

    @Schema(description = "排班日期")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATE_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATE_PATTERN)
    private LocalDate workDate;

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "坐席姓名")
    private String seatName;

    @Schema(description = "坐席工号")
    private String seatNo;

    @Schema(description = "坐席分机")
    private String extension;

    @Schema(description = "班次ID")
    private Long shiftId;

    @Schema(description = "班次名称")
    private String shiftName;

    @Schema(description = "班次开始时间")
    private String startTime;

    @Schema(description = "班次结束时间")
    private String endTime;

    @Schema(description = "备注")
    private String remark;
}
