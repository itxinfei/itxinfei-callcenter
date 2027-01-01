package com.itxinfei.callcenter.aster.dbs.entity.schedule;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.ScheduleTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 日程（路由与技能组按时段生效）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_schedule")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallScheduleDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "日程ID")
    private Long id;

    @Schema(description = "日程名称")
    @NotBlank(message = "日程名称不能为空")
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
