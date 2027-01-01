package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 外呼任务新增/编辑入参。枚举用整数接收，避免前端受枚举名约束。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskSaveVO {

    @Schema(description = "任务ID，编辑必填")
    @NotNull(groups = Validation.Update.class, message = "任务ID不能为空")
    private Long id;

    @NotBlank(message = "任务名称不能为空", groups = {Validation.Create.class, Validation.Update.class})
    @Size(max = 100, message = "任务名称不能超过 100 个字符", groups = {Validation.Create.class, Validation.Update.class})
    private String name;

    private Integer priorities;

    @Schema(description = "两次呼叫之间的休息秒数")
    private Integer restSeconds;

    @Schema(description = "启动方式 1:手动 2:定时")
    private Integer startWay;

    @Schema(description = "定时启动日期 yyyy-MM-dd")
    private String startDate;

    @Schema(description = "拨打时间段，HH:mm-HH:mm 或 HH:mm~HH:mm")
    private List<String> times;

    @Schema(description = "周几 1-7")
    private List<Integer> weeks;

    @Schema(description = "周末是否单独设置时间")
    private Boolean isWeekend;

    private List<String> weekendTimes;

    @Schema(description = "并发机器人数")
    private Integer robotNum;

    @Schema(description = "预测拨号开关：不填=跟随全局配置，true=本任务开启，false=本任务关闭")
    private Boolean pacingEnabled;

    @Schema(description = "呼出模板ID，ivr_call_route")
    private Long agentRouteId;

    @Schema(description = "首选线路端点标识，如 trunk_123；发起时按顺序轮换，此条为第一顺位")
    private String lineId;

    @Schema(description = "附加外呼线路端点标识，与首选线路一起构成线路池；留空则只用首选线路")
    private List<String> extraLineIds;

    @Schema(description = "各线路并发上限，key=lineId，value=最大并发路数（1-1000）；不配的线路不限")
    private java.util.Map<String, Integer> lineConcurrency;

    private Boolean isReCall;

    @Schema(description = "触发重呼的挂断状态（未传 reCallPolicy 时按这套统一阈值生效）")
    private List<Integer> reCallStatus;

    private Integer reCallNum;

    private Integer reCallMinutes;

    @Schema(description = "分级重呼策略：不同结果配不同次数与间隔，例如 [{\"result\":1001,\"times\":3,\"minutes\":15}]；留空则用上面的统一阈值")
    private List<ReCallRule> reCallPolicy;

    @Schema(description = "是否自动去重")
    private Boolean isDuplicates;
}
