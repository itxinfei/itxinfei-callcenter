package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通话分时段统计（按小时桶），24 条固定返回，没通话的小时补 0。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CdrHourlyStatVO {

    @Schema(description = "小时，0-23")
    private int hour;

    @Schema(description = "该小时通话总数")
    private long total;

    @Schema(description = "该小时已接听数")
    private long answered;

    @Schema(description = "该小时未接听数")
    private long missed;

    public CdrHourlyStatVO(int hour) {
        this(hour, 0, 0, 0);
    }
}
