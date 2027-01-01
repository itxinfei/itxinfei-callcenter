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
 * 主管监听鉴权票据。
 *
 * <p>监听/耳语/强插是敏感动作：先申请票据（记录谁、对哪通通话、什么模式），
 * 再拿票使用——一次一密、5 分钟失效，防止接口被拿去无限监听，也留下审计线索。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_monitor_ticket")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallMonitorTicketDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "票据码")
    private String code;

    @Schema(description = "目标通话ID")
    private String callId;

    @Schema(description = "listen/whisper/barge")
    private String mode;

    @Schema(description = "主管坐席ID")
    private Long supervisorSeat;

    @Schema(description = "申请人用户ID")
    private Long holder;

    @Schema(description = "状态：0待使用 1已使用 2已过期")
    private Integer status;

    @Schema(description = "使用时间")
    private Date useTime;

    @Schema(description = "过期时间")
    private Date expireTime;
}
