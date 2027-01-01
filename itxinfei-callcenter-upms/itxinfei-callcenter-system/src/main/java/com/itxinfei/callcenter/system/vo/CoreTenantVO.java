package com.itxinfei.callcenter.system.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 租户出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>不含实体里 hidden 的 {@code tenantCode} / {@code licenseKey}、{@code config} 设置内容，
 * 也不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）；
 * 授权码与配置另有超管专用的 config 端点。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CoreTenantVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "租户名称")
    private String tenantName;
    @Schema(description = "域名地址")
    private String domain;
    @Schema(description = "联系人")
    private String contactName;
    @Schema(description = "联系电话")
    private String contactPhone;
    @Schema(description = "联系地址")
    private String address;
    @Schema(description = "账号额度")
    private Integer accountNumber;
    @Schema(description = "过期时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private Date expireTime;
    @Schema(description = "是否启用：1 启用，0 停用")
    private Integer enabled;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
