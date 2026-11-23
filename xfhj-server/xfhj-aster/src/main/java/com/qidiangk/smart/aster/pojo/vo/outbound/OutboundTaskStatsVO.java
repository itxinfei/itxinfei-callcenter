package com.qidiangk.smart.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼任务号码量统计
 *
 * @author 心飞
 */
@Data
public class OutboundTaskStatsVO {

    private Long taskId;

    private Long total;

    @Schema(description = "待拨打")
    private Long wait;

    @Schema(description = "已拨打")
    private Long played;

    @Schema(description = "拨打中")
    private Long playing;
}
