package com.itxinfei.callcenter.maxkb.client.po.client;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 聊天回复消息
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class MessageDO {

    @Schema(description = "消息内容")
    private String content;
}
