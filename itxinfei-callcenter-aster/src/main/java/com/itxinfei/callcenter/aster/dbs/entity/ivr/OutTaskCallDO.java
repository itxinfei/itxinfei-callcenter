package com.itxinfei.callcenter.aster.dbs.entity.ivr;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.common.validated.InEnum;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;

import java.time.LocalDateTime;

/**
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "ivr_out_task_call")
@EqualsAndHashCode(callSuper = true)
public class OutTaskCallDO extends TenantEntity {

    /**
     * 记录唯一ID。
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "记录唯一ID")
    private Long id;

    /**
     * 任务ID。
     */
    @Schema(description = "任务ID")
    private Long taskId;

    /**
     * 被叫手机号码。
     */
    @Schema(description = "被叫手机号码")
    private String phone;

    /**
     * 外呼时传递的初始参数，JSON 格式，用于机器人场景。
     */
    @Schema(description = "外呼时传递的初始参数，JSON 格式")
    @Column(value = "params")
    private String callParams;

    /**
     * 实际拨打时间（成功发起呼叫的时间）。
     */
    @Schema(description = "实际拨打时间")
    private LocalDateTime callTime;

    /**
     * 拨打状态：0-未拨打，1-已拨打，2-拨打中。
     */
    @Schema(description = "拨打状态")
    @Dict(name = DictTypeConstants.OUT_CALLS_STATUS)
    @InEnum(OutCallStatusEnum.class)
    private Integer status;

    /**
     * 拨打结果
     */
    @Schema(description = "拨打结果")
    private CallHangStateEnum callResult;

    /**
     * 已拨打次数，用于重呼计数。
     */
    @Schema(description = "已拨打次数")
    private Integer count;

    /**
     * 通话链路ID，对应 Asterisk 中的 linkedId，用于关联 CDR 和日志。
     */
    @Schema(description = "通话链路ID")
    private String linkedId;

    /**
     * 是否命中禁呼名单被拦截：命中后不再发起呼叫，也不计入呼叫结果口径。
     */
    @Schema(description = "是否命中禁呼名单被拦截")
    private Boolean dncBlocked;

    /**
     * 被拦原因（M3）：DNC / QUIET_PERIOD / BUDGET_STOP / RATE_LIMIT；NULL 表示正常发起。
     */
    @Schema(description = "被拦原因 DNC/QUIET_PERIOD/BUDGET_STOP/RATE_LIMIT")
    private String interceptRule;

    /**
     * 本次发起实际使用的外呼线路端点标识（trunk_*），按线路统计接通率时以此为准。
     */
    @Schema(description = "本次发起使用的外呼线路端点标识")
    private String lineId;

    /**
     * 预约拨打时间。为空表示随时可拨；有值时必须到点才会被调度器取走。
     * <p>仅作为单条号码的额外门槛，不突破任务自身的拨打时间窗。</p>
     */
    @Schema(description = "预约拨打时间")
    private LocalDateTime nextCallTime;

}
