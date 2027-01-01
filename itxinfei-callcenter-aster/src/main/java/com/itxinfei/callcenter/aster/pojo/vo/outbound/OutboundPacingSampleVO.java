package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import lombok.Data;

import java.io.Serializable;

/**
 * 预测拨号的样本统计：某任务最近一段已出结果的外呼，接通率与平均通话时长。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundPacingSampleVO implements Serializable {

    /** 参与统计的样本量（有挂断结果且能关联到通话记录） */
    private Integer sampleSize;

    /** 接通率 0~1；样本为空时为 null */
    private Double answerRate;

    /** 平均通话时长（秒）；没有有效时长时为 null */
    private Integer avgTalkSeconds;
}
