package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼任务号码量聚合行
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskCountVO {

    private Long taskId;

    private Long total;

    private Long waitCount;

    private Long playedCount;

    private Long playingCount;
}
