package com.itxinfei.callcenter.aster.dbs.entity.ticket;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.util.Date;

/**
 * 站内通知。
 *
 * <p>只解决一件事：工单派了、认领了、关了、快超时了，干活的人要收到信。
 * 不做邮件短信推送——那些通道等真有外部需求再接，现在表里留好内容就够前端红点和列表用。</p>
 *
 * <p>{@code uk_itxinfei-callcenter_notify_biz(tenant_code, biz_type, biz_id, user_id, type)} 是幂等键：
 * 同一张工单对同一个人同一类事件只留一条，定时催办反复扫也不会刷出一串。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_notify")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallNotifyDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "收件人用户ID")
    private Long userId;

    @Schema(description = "类型：1 派单 2 组内待认领 3 已被认领 4 工单关闭 5 SLA 催办")
    private Integer type;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "业务类型：ticket")
    private String bizType;

    @Schema(description = "业务主键（工单ID）")
    private Long bizId;

    @Schema(description = "阅读状态 0未读 1已读")
    private Integer readStatus;

    @Schema(description = "阅读时间")
    private Date readTime;
}
