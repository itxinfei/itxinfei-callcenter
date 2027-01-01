package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import com.itxinfei.callcenter.aster.constants.TaskStartWayEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 外呼任务详情出参。
 *
 * <p>DEC-17：{@code GET /outbound/{id}} 原来直接返回 {@code OutTaskDO}，基类内部字段
 * （租户、创建组织、创建人、更新人、删除时间、扩展参数）一并外泄；本 VO 只保留任务自身的业务字段，
 * 外加列表页已在用的 {@code createTime}。</p>
 *
 * <p>{@code startWay}/{@code status} 在实体里就是带 {@code @JsonValue} 的枚举，这里照抄类型，
 * 对外仍是数字口径；线路端点标识、重呼策略、并发上限都是运营配置数据，不做掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "外呼任务详情")
public class OutTaskVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "任务名称")
    private String name;

    @Schema(description = "优先级 1-100，数字越小越先拨")
    private Integer priorities;

    @Schema(description = "两次拨打之间的休息间隔（秒）")
    private Integer restSeconds;

    @Schema(description = "启动方式 1:手动启动 2:定时启动")
    private TaskStartWayEnum startWay;

    @Schema(description = "定时启动的开始日期")
    private LocalDate startDate;

    @Schema(description = "拨打时间段，格式 HH:mm~HH:mm，最多 6 段")
    private List<String> times;

    @Schema(description = "拨打星期，1-7")
    private List<Integer> weeks;

    @Schema(description = "是否启用周末单独时段")
    private Boolean isWeekend;

    @Schema(description = "周末拨打时间段")
    private List<String> weekendTimes;

    @Schema(description = "并发机器人数 1-50")
    private Integer robotNum;

    @Schema(description = "预测拨号任务级开关：null=跟随全局配置")
    private Boolean pacingEnabled;

    @Schema(description = "呼出模板ID")
    private Long agentRouteId;

    @Schema(description = "首选线路端点标识")
    private String lineId;

    @Schema(description = "是否开启重呼")
    private Boolean isReCall;

    @Schema(description = "触发重呼的拨打结果")
    private List<Integer> reCallStatus;

    @Schema(description = "统一口径重呼次数（未配分级策略时生效）")
    private Integer reCallNum;

    @Schema(description = "统一口径重呼间隔（分钟）")
    private Integer reCallMinutes;

    @Schema(description = "分级重呼策略 JSON；为空表示沿用统一阈值")
    private String reCallPolicy;

    @Schema(description = "是否对导入号码去重")
    private Boolean isDuplicates;

    @Schema(description = "任务状态 0:未开启 1:开启 2:结束")
    private TaskStatusEnum status;

    @Schema(description = "启动后是否已被定时任务自动拉起过")
    private Boolean autoStarted;

    @Schema(description = "线路池端点标识列表（含首选线路，按轮换顺序）")
    private List<String> lineIds;

    @Schema(description = "各线路并发上限，key=lineId；不在其中的线路不限")
    private Map<String, Integer> lineConcurrency;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
