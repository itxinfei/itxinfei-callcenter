package com.itxinfei.callcenter.aster.dbs.entity.queue;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 队列进出事件流水。
 *
 * <p>数据来自 AMI 的 QueueCallerJoin / QueueCallerAbandon / QueueCallerLeave，
 * 是排队时长、放弃率、服务水平这些指标的原始数据。之前这些指标只能靠通话结束后
 * 猜，现在每一次进出都留痕。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_queue_event")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallQueueEventDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "整通电话的 LinkedID，同一通电话的各段事件共用")
    private String callId;

    @Schema(description = "Asterisk 物理队列名")
    private String queueName;

    @Schema(description = "事件类型：join 进入队列 / answer 被接听 / leave 离队 / abandon 放弃")
    private String eventType;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "进入或离开时的队列排位")
    private Integer position;

    @Schema(description = "已等待秒数，abandon 事件才有时长")
    private Integer waitSeconds;
}
