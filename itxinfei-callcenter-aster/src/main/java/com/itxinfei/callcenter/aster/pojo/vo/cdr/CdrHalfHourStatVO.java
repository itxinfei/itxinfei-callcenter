package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通话分时段统计（按半小时桶），固定 48 条，没通话的半小时补 0。
 *
 * <p>整点粒度会把早高峰压平，排班与突发定位需要半小时；桶顺序从 00:00 到 23:30。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CdrHalfHourStatVO {

    @Schema(description = "半小时序号，0-47；0 表示 00:00-00:30")
    private int slot;

    @Schema(description = "该半小时通话总数")
    private long total;

    @Schema(description = "该半小时已接听数")
    private long answered;

    @Schema(description = "该半小时未接听数")
    private long missed;

    public CdrHalfHourStatVO(int slot) {
        this(slot, 0, 0, 0);
    }
}
