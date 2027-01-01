package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 分级重呼策略中的一条规则：某种挂断结果最多再呼几次、隔多久再呼。
 *
 * <p>老任务只有「一个结果集合 + 统一次数 + 统一间隔」，忙线和空号被同等对待。
 * 这里把它拆成按结果分级的规则，存进 {@code ivr_out_task.re_call_policy}（JSON）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ReCallRule implements Serializable {

    @Schema(description = "触发重呼的挂断状态，取 CALL_STATE 的值")
    private Integer result;

    @Schema(description = "该结果的最大重呼次数，1-10")
    private Integer times;

    @Schema(description = "该结果的重呼间隔（分钟），1-1440")
    private Integer minutes;

    public ReCallRule() {
    }

    public ReCallRule(Integer result, Integer times, Integer minutes) {
        this.result = result;
        this.times = times;
        this.minutes = minutes;
    }
}
