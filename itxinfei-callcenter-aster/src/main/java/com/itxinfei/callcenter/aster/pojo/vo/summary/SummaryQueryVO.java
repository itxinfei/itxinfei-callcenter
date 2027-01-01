package com.itxinfei.callcenter.aster.pojo.vo.summary;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 通话摘要查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 通话摘要查询条件")
public class SummaryQueryVO {

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "客户号码（模糊）")
    private String phone;

    @Schema(description = "意向等级 A/B/C/N")
    private String intentLevel;
}
