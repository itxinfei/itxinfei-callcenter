package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 通话记录列表/详情出参。
 *
 * <p>DEC-17：{@code /cdr/page} 原来直接返回 {@code CallInfoDO}，基类内部字段
 * （tenantCode/createOrg/createUser/updateUser/updateTime/params）一并进了浏览器。本 VO 只保留
 * 页面要用的业务字段与 {@code createTime}（审计展示用），字段类型与注解照抄 DO，保证序列化形态不变。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "通话记录")
public class CallInfoVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通话记录ID")
    private Long id;

    @Schema(description = "呼叫类型 （1：呼入 2：呼出 3：内部通话）")
    @Dict(name = "CALL_TYPE")
    private CallTypeEnum type;

    @Schema(description = "用户手机号、内部通话的主叫")
    private String phone;

    @Schema(description = "呼出类型 （10：机器人呼出 21：分机直拨呼出 22：网页拨号呼出）")
    private CallOutTypeEnum outType;

    @Schema(description = "当分机呼出时分机号、呼入分机时候的分机号、内部通话的被叫、转人工时的最后一个坐席")
    private String extension;

    @Schema(description = "智能体ID/IVR路由ID")
    private Long ivrId;

    @Schema(description = "是否转人工")
    private Boolean isTransfer;

    @Schema(description = "通道ID")
    private String linkedId;

    @Schema(description = "中继线路")
    private String channelLine;

    @Schema(description = "中继线路通道名称")
    private String channelName;

    @Schema(description = "运行的呼叫计划名称")
    private String context;

    @Schema(description = "当前状态")
    private CallStateEnum state;

    @Schema(description = "挂断状态")
    private CallHangStateEnum hangupState;

    @Schema(description = "挂断原因")
    private String hangupCause;

    @Schema(description = "主动挂断方 user=用户 robot=机器人  分机挂断存分机号 机器人转人工情况存最后一个挂断的分机号")
    private String hangupUser;

    @Schema(description = "拨打时间")
    private Date callTime;

    @Schema(description = "响铃时间")
    private Date ringTime;

    @Schema(description = "接听时间")
    private Date answerTime;

    @Schema(description = "挂断时间")
    private Date hangupTime;

    @Schema(description = "录音文件")
    private String fileId;

    @Schema(description = "AMD 检测结果：HUMAN/MACHINE/FAX，未检测为空")
    private String amdStatus;

    @Schema(description = "输入 token（模型侧上报，拿不到为 0）")
    private Integer promptTokens;

    @Schema(description = "输出 token（模型侧上报，拿不到为 0）")
    private Integer completionTokens;

    @Schema(description = "客户打断机器人次数")
    private Integer interruptCount;

    @Schema(description = "本通 token 成本（元），单价未配时为 0")
    private BigDecimal tokenCost;

    @Schema(description = "机器人重复话术次数（连续两轮几乎同话才计）")
    private Integer repeatCount;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
