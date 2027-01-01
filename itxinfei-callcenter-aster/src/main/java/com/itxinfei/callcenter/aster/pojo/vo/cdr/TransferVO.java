package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 通话转接链路出参。
 *
 * <p>DEC-17：原 {@code TransferVO} 是「继承 DO」的坏范式（{@code extends CallTransferInfoDO}），
 * 且从未被引用；现重写为纯 POJO，只带页面字段，基类内部字段不再外泄。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "转接链路")
public class TransferVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通话转接记录ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callInfoId;

    @Schema(description = "转接分机号")
    private String extension;

    @Schema(description = "队列名称")
    private String queue;

    @Schema(description = "转接线路ID")
    private String uniqueId;

    @Schema(description = "当前状态")
    private CallStateEnum state;

    @Schema(description = "挂断状态")
    private CallHangStateEnum hangupState;

    @Schema(description = "挂断原因")
    private String hangupCause;

    @Schema(description = "是否分机主动挂断")
    private Boolean hangupExt;

    @Schema(description = "准备转接时间")
    private Date readyTime;

    @Schema(description = "响铃时间")
    private Date ringTime;

    @Schema(description = "接听时间")
    private Date answerTime;

    @Schema(description = "挂断时间")
    private Date hangupTime;

    @Schema(description = "录音文件")
    private String fileId;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
