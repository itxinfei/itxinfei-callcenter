package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 站内通知查询条件。分页参数由框架从请求上下文取，不在这里声明。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class NotifyQueryVO {

    @Schema(description = "收件人用户ID（服务端从登录态填充，不接受前端传入）")
    private Long userId;

    @Schema(description = "阅读状态：0 未读 1 已读，留空查全部")
    private Integer readStatus;
}
