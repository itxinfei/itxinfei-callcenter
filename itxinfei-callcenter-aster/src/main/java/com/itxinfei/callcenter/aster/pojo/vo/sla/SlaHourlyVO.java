package com.itxinfei.callcenter.aster.pojo.vo.sla;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * SLA 时段趋势桶，固定 0—47 个半小时槽位（slot = 小时 × 2 + 半点）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SlaHourlyVO {

    @Schema(description = "半小时槽位，0—47：slot = 小时 × 2 + 半点，按进队时间归属")
    private int slot;

    @Schema(description = "进队量")
    private long total;

    @Schema(description = "接通量")
    private long answered;

    @Schema(description = "放弃量")
    private long abandoned;

    @Schema(description = "20 秒内接通量，用于自行计算分时段服务水平")
    private long slaAnswered;

    public SlaHourlyVO() {
    }

    public SlaHourlyVO(int slot) {
        this.slot = slot;
    }
}
