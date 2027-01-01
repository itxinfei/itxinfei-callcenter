package com.itxinfei.callcenter.aster.dbs.entity.webhook;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * Webhook 投递记录。
 *
 * <p>每次真实推送都留一条，成功与否、耗时、对端返回码都在这里，便于业务方对账与排障。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_webhook_log")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class WebhookLogDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "订阅ID")
    private Long webhookId;

    @Schema(description = "事件类型，如 call.hangup")
    private String eventType;

    @Schema(description = "本次投递的唯一标识，对应请求头 X-ITXINFEI-Delivery")
    private String deliveryId;

    @Schema(description = "推送报文 JSON")
    private String payload;

    @Schema(description = "HTTP 状态码，未发出或网络异常时为空")
    private Integer statusCode;

    @Schema(description = "是否成功：1 是，0 否")
    private Boolean success;

    @Schema(description = "对端响应摘要或错误信息，最长 1000 字")
    private String responseText;

    @Schema(description = "耗时毫秒")
    private Integer costMs;
}
