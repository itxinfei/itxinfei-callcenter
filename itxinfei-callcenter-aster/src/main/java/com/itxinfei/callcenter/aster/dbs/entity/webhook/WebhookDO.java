package com.itxinfei.callcenter.aster.dbs.entity.webhook;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * Webhook 订阅：把呼叫事件推给业务系统的 HTTP 地址。
 *
 * <p>一个订阅只推自己关心的事件（events 逗号分隔，留空表示全部）；签名密钥可选，
 * 配了就在请求头带 {@code X-ITXINFEI-Signature: sha256=<HmacSHA256(body, secret)>}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_webhook")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class WebhookDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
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
}
