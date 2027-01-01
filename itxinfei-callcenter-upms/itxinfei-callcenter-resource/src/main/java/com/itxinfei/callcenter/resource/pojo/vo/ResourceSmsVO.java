package com.itxinfei.callcenter.resource.pojo.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 短信配置出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>不含凭据 {@code accessKey} / {@code secretKey}（列表接口外泄密钥属安全缺陷），
 * 也不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ResourceSmsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;
    @Schema(description = "名称")
    private String name;
    @Schema(description = "分类 字典：SMS_CATEGORY")
    private String category;
    @Schema(description = "编号")
    private String code;
    @Schema(description = "模板ID")
    private String template;
    @Schema(description = "短信签名")
    private String sign;
    @Schema(description = "区域ID")
    private String regionId;
    @Schema(description = "发送参数")
    private String parameters;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
