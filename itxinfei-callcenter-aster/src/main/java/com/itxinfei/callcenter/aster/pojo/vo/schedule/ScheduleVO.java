package com.itxinfei.callcenter.aster.pojo.vo.schedule;

import com.itxinfei.callcenter.aster.constants.ScheduleTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 日程出参（分页、启用列表共用）。
 *
 * <p>DEC-17：{@code /schedule/page}、{@code /schedule/list} 原来直接返回 {@code CallScheduleDO}，
 * 基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code type} 在实体里就是枚举且带 {@code @JsonValue}，这里照抄类型，对外仍是数字口径。
 * 日程只有名称与时间段等运营配置，没有凭据字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "日程")
public class ScheduleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "日程ID")
    private Long id;

    @Schema(description = "日程名称")
    private String name;

    @Schema(description = "优先级 0-10，越大越优先")
    private Integer level;

    @Schema(description = "类型 0:指定时间 1:相对时间")
    private ScheduleTypeEnum type;

    @Schema(description = "开始日期，指定时间类型使用，格式 yyyy-MM-dd")
    private String startDay;

    @Schema(description = "结束日期，指定时间类型使用，格式 yyyy-MM-dd")
    private String endDay;

    @Schema(description = "开始时间，格式 HH:mm 或 HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间，格式 HH:mm 或 HH:mm:ss")
    private String endTime;

    @Schema(description = "生效周期，周一至周日用 1-7 表示，逗号分隔，如 1,2,3,4,5")
    private String workCycle;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
