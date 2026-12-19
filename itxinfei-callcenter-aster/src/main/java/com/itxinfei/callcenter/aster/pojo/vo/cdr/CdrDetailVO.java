package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 通话记录详情，附带对话内容与转接链路
 *
 * @author itxinfei
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CdrDetailVO extends CallInfoDO {

    @Schema(description = "对话明细，按时间正序")
    private List<CallInfoDetailDO> messages;

    @Schema(description = "转接链路，按开始时间正序")
    private List<CallTransferInfoDO> transfers;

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

    @Schema(description = "输入 token（模型侧上报，0 表示未采到）")
    private Integer promptTokens;

    @Schema(description = "输出 token（模型侧上报，0 表示未采到）")
    private Integer completionTokens;

    @Schema(description = "客户打断机器人次数")
    private Integer interruptCount;

    @Schema(description = "本通 token 成本（元），单价未配时为 0")
    private java.math.BigDecimal tokenCost;

    @Schema(description = "该智能体当日累计 token 成本（元）")
    private java.math.BigDecimal usageCostToday;

    @Schema(description = "机器人重复话术次数（连续两轮几乎同话才计）")
    private Integer repeatCount;
}
