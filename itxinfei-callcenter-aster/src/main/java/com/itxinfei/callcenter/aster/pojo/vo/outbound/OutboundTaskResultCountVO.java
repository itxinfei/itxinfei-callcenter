package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼任务单个结果码的号码量
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskResultCountVO {

    /**
     * 结果码；-1 表示已拨打但未回传结果（数据库为 NULL）
     */
    @Schema(description = "结果码；-1=未出结果")
    private Integer callResult;

    @Schema(description = "结果码中文名；未知码原样带括号展示")
    private String callResultName;

    @Schema(description = "该结果的号码量")
    private Long count;
}
