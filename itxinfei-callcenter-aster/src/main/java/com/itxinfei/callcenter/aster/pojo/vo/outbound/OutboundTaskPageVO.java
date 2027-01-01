package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 外呼任务列表行
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskPageVO {

    private Long id;

    private String name;

    private Integer priorities;

    private Integer restSeconds;

    @Schema(description = "启动方式 1:手动 2:定时")
    private Integer startWay;

    private LocalDate startDate;

    private List<String> times;

    private List<Integer> weeks;

    private Boolean isWeekend;

    private List<String> weekendTimes;

    private Integer robotNum;

    private Long agentRouteId;

    private String routeName;

    @Schema(description = "首选线路端点标识")
    private String lineId;

    @Schema(description = "线路池端点标识列表（含首选线路，按轮换顺序）")
    private List<String> lineIds;

    @Schema(description = "各线路并发上限，key=lineId；不在其中的线路不限")
    private java.util.Map<String, Integer> lineConcurrency;

    @Schema(description = "首选线路主叫号码")
    private String lineNumber;

    private Boolean isReCall;

    private List<Integer> reCallStatus;

    private Integer reCallNum;

    private Integer reCallMinutes;

    @Schema(description = "分级重呼策略；为空表示沿用统一阈值")
    private List<ReCallRule> reCallPolicy;

    private Boolean isDuplicates;

    @Schema(description = "任务状态 0:未开始 1:进行中 2:已结束")
    private Integer status;

    private Long totalCallNum;

    private Long waitCallNum;

    private Long playedCallNum;

    private Long playingCallNum;

    private LocalDateTime createTime;
}
