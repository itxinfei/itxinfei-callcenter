package com.qidiangk.xfhj.aster.pojo.vo.sla;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * SLA 小时趋势桶，固定 0—23 点。
 *
 * @author 心飞
 */
@Data
public class SlaHourlyVO {

    @Schema(description = "小时，0—23，按进队时间归属")
    private int hour;

    @Schema(description = "进队量")
    private long total;

    @Schema(description = "接通量")
    private long answered;

    @Schema(description = "放弃量")
    private long abandoned;

    @Schema(description = "20 秒内接通量，用于自行计算分小时服务水平")
    private long slaAnswered;

    public SlaHourlyVO() {
    }

    public SlaHourlyVO(int hour) {
        this.hour = hour;
    }
}
