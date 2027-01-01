package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Webhook 投递记录出参。
 *
 * <p>DEC-17：原来直接返回 {@code WebhookLogDO}，基类内部字段随之外泄；本 VO 只保留排障页面
 * 需要的字段（报文与对端响应属排障必需，予以保留）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "Webhook 投递记录")
public class WebhookLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    @Schema(description = "对端响应摘要或错误信息")
    private String responseText;

    @Schema(description = "耗时毫秒")
    private Integer costMs;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;
}
