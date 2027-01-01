package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 坐席班次出参（分页、启用列表共用）。
 *
 * <p>DEC-17：{@code /seat-shift/page}、{@code /seat-shift/list} 原来直接返回 {@code CallShiftDO}，
 * 基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>班次只有名称与时间段等运营配置，没有凭据字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "坐席班次")
public class ShiftVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "班次ID")
    private Long id;

    @Schema(description = "班次名称")
    private String name;

    @Schema(description = "开始时间，格式 HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间，格式 HH:mm:ss；小于开始时间表示次日结束")
    private String endTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
