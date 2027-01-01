package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Webhook 订阅出参（分页与详情共用）。
 *
 * <p>DEC-17：原来直接返回 {@code WebhookDO}，基类内部字段（tenantCode / createOrg /
 * createUser / updateUser / updateTime / params）一并出网；本 VO 只保留页面字段。</p>
 *
 * <p>{@code secret} 沿用写侧-only 口径：编辑表单不回显明文，留空表示不改原密钥。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "Webhook 订阅")
public class WebhookVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "订阅名称")
    private String name;

    @Schema(description = "推送地址，http/https")
    private String url;

    @Schema(description = "签名密钥，留空则不签名", accessMode = Schema.AccessMode.WRITE_ONLY)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String secret;

    @Schema(description = "订阅事件，逗号分隔，如 queue.join,call.hangup；留空为全部事件")
    private String events;

    @Schema(description = "是否启用：1 是，0 否")
    private Integer enabled;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;
}
