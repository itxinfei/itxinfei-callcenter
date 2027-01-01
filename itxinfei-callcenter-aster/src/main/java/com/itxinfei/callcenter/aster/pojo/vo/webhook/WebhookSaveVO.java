package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * Webhook 订阅保存入参，新增与修改共用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class WebhookSaveVO {

    @Schema(description = "主键，修改时必填")
    private Long id;

    @Schema(description = "订阅名称")
    @NotEmpty(message = "订阅名称不能为空")
    private String name;

    @Schema(description = "推送地址，必须 http/https")
    @NotEmpty(message = "推送地址不能为空")
    private String url;

    @Schema(description = "签名密钥，留空则不签名")
    private String secret;

    @Schema(description = "订阅事件编码列表，留空为全部事件；含非法编码时保存直接报错")
    private List<String> events;

    @Schema(description = "是否启用：1 是，0 否")
    private Integer enabled;

    @Schema(description = "备注")
    private String remark;
}
