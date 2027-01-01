package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 通话记录详情，附带对话内容与转接链路。
 *
 * <p>DEC-17：原实现 {@code extends CallInfoDO}，基类内部字段全部外泄；现改为继承
 * 纯 POJO 的 {@link CallInfoVO}，明细列表也换成 VO（{@link CdrMessageVO}/{@link TransferVO}）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "通话记录详情")
public class CdrDetailVO extends CallInfoVO {

    @Schema(description = "对话明细，按时间正序")
    private List<CdrMessageVO> messages;

    @Schema(description = "转接链路，按开始时间正序")
    private List<TransferVO> transfers;

    // ── AI 通话技术指标：都由既有数据拼出来，不额外采集 ──

    @Schema(description = "智能体名称")
    private String agentName;

    @Schema(description = "模型名称")
    private String modelName;

    @Schema(description = "接入协议，如 openai-realtime / volc-realtime / cascaded")
    private String modelProtocol;

    @Schema(description = "音色标识")
    private String voice;

    @Schema(description = "对话条数")
    private Integer messageCount;

    @Schema(description = "客户发言条数")
    private Integer userMessageCount;

    @Schema(description = "机器人发言条数")
    private Integer botMessageCount;

    @Schema(description = "额度统计自然日，yyyy-MM-dd")
    private String usageDate;

    @Schema(description = "该智能体当日已用秒数")
    private Long usageSecondsToday;

    @Schema(description = "该智能体当日通话数")
    private Long usageCallCountToday;

    @Schema(description = "该智能体当日累计 token 成本（元）")
    private BigDecimal usageCostToday;
}
