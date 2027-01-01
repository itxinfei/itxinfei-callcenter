package com.itxinfei.callcenter.aster.pojo.vo.number;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 号码（主叫显号 / 被叫显号）出参（分页与详情共用）。
 *
 * <p>DEC-17：{@code GET /number/page}、{@code GET /number/{id}} 原来直接返回 {@code CallNumberDO}，
 * 基类内部字段一并外泄；本 VO 只保留页面要用的字段与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "号码")
public class NumberVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "号码ID")
    private Long id;

    @Schema(description = "电话号码")
    private String phone;

    @Schema(description = "号码类型 1:主叫显号 2:被叫显号")
    private NumberTypeEnum type;

    @Schema(description = "归属地")
    private String area;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
