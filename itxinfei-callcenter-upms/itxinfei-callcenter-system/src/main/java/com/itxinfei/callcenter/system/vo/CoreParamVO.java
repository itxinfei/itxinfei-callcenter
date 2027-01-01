package com.itxinfei.callcenter.system.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统参数出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CoreParamVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "参数编码")
    private String code;
    @Schema(description = "参数名称")
    private String name;
    @Schema(description = "参数值")
    private String value;
    @Schema(description = "备注")
    private String note;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
