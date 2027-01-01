package com.itxinfei.callcenter.aster.pojo.vo.task;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.common.validated.InEnum;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 */
@Data
public class PhoneListVO implements Serializable {

    private Map<String, Object> params = new HashMap<>();

    /**
     * 记录唯一ID。
     */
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
    private String callParams;

    /**
     * 实际拨打时间（成功发起呼叫的时间）。
     */
    @Schema(description = "实际拨打时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING,timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN,locale = "zh_CN")
    @JSONField(format= DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime callTime;

    /**
     * 预约拨打时间；为空表示随时可拨，有值时必须到点才会被取走。
     */
    @Schema(description = "预约拨打时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING,timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN,locale = "zh_CN")
    @JSONField(format= DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime nextCallTime;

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
    @Dict(name = DictTypeConstants.CALL_STATE)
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

    @Schema(description = "录音ID")
    private String fileId;

    @Schema(description = "CDR ID")
    private String cdrId;

    /**
     * 是否命中禁呼名单被拦截：命中后不再发起呼叫，也不计入呼叫结果口径。
     */
    @Schema(description = "是否命中禁呼名单被拦截")
    private Boolean dncBlocked;

    /**
     * 被拦原因：DNC / QUIET_PERIOD / BUDGET_STOP / RATE_LIMIT；NULL 表示正常发起。
     */
    @Schema(description = "被拦原因 DNC/QUIET_PERIOD/BUDGET_STOP/RATE_LIMIT")
    private String interceptRule;

}
