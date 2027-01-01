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
 * OSS 配置出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>不含凭据 {@code accessKey} / {@code secretKey}（列表接口外泄密钥属安全缺陷），
 * 也不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ResourceOssVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;
    @Schema(description = "OSS类型 字典：OSS_CATEGORY")
    private String category;
    @Schema(description = "名称")
    private String name;
    @Schema(description = "编码")
    private String code;
    @Schema(description = "是否内置数据")
    private Boolean isSystem;
    @Schema(description = "是否默认配置")
    private Boolean isDefault;
    @Schema(description = "内网地址")
    private String internalAddress;
    @Schema(description = "外网地址")
    private String externalAddress;
    @Schema(description = "空间名称")
    private String bucketName;
    @Schema(description = "区域")
    private String region;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
