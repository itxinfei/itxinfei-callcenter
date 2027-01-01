package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 与人工服务占比：以已接听通话为分母，拆成 AI 独立完成、转人工、其他人工处理三桶。
 * <p>口径与 {@link CdrStatsVO} 的 aiRate/transferRate 对齐，只是把分母固定成已接听并补上剩余桶。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class AiShareVO {

    @Schema(description = "开始日期 yyyy-MM-dd")
    private String begin;

    @Schema(description = "结束日期 yyyy-MM-dd")
    private String end;

    @Schema(description = "通话总数")
    private long totalCalls;

    @Schema(description = "已接听数（占比分母）")
    private long answeredCalls;

    @Schema(description = "AI 独立完成数（呼入、未转人工且已接听）")
    private long aiCalls;

    @Schema(description = "转人工数")
    private long transferCalls;

    @Schema(description = "其他人工处理数（已接听 - AI 独立完成 - 转人工，下限 0）")
    private long otherCalls;

    @Schema(description = "AI 完成率，百分比，保留两位")
    private double aiRate;

    @Schema(description = "转人工占比，百分比，保留两位")
    private double transferRate;

    @Schema(description = "其他人工处理占比，百分比，保留两位")
    private double otherRate;
}
