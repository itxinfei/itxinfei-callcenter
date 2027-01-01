package com.itxinfei.callcenter.aster.pojo.vo.number;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.NumberPoolTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 号码池出参（分页、列表与详情共用）。
 *
 * <p>DEC-17：{@code GET /number-pool/page}、{@code GET /number-pool/list}、
 * {@code GET /number-pool/{id}} 原来直接返回 {@code CallNumberPoolDO}，基类内部字段一并外泄；
 * 本 VO 只保留页面要用的字段与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "号码池")
public class NumberPoolVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "号码池ID")
    private Long id;

    @Schema(description = "号码池名称")
    private String name;

    @Schema(description = "取号策略 1:随机 2:轮询")
    private NumberPoolTypeEnum type;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
