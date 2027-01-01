package com.itxinfei.callcenter.aster.pojo.vo.intercept;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 外呼拦截记录出参（分页）。
 *
 * <p>DEC-17：{@code GET /intercept/page} 原来直接返回 {@code CallInterceptLogDO}，
 * 基类内部字段一并外泄；本 VO 只保留页面要用的字段与 {@code createTime}。</p>
 *
 * <p>号码保持入库时的掩码值（口径同 CDR 导出），不做二次脱敏。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "外呼拦截记录")
public class InterceptLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "记录ID")
    private Long id;

    @Schema(description = "被叫号码（掩码后）")
    private String phone;

    @Schema(description = "场景 manual:坐席手动外呼 predictive:预测外呼")
    private String scene;

    @Schema(description = "规则类型")
    private InterceptRuleEnum ruleType;

    @Schema(description = "命中层级 GLOBAL/TENANT/OVERRIDE")
    private String ruleLevel;

    @Schema(description = "判定结果 0:拦截 1:放行")
    private Boolean allowed;

    @Schema(description = "判定说明")
    private String reason;

    @Schema(description = "操作人（手动=坐席ID，预测=任务创建人）")
    private Long operator;

    @Schema(description = "预测外呼任务ID")
    private Long taskId;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
