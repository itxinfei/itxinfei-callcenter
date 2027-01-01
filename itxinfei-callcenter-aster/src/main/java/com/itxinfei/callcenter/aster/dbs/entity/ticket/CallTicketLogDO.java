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

/**
 * 工单流转日志。
 *
 * <p>每一次建单、派单、处理、关闭都留一条，谁在什么时候把状态从什么改成了什么。
 * 客户再打来问进度时，不用靠人回忆。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_ticket_log")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallTicketLogDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "工单ID")
    private Long ticketId;

    @Schema(description = "动作：create/assign/handle/close/comment")
    private String action;

    @Schema(description = "变更前状态")
    private Integer fromStatus;

    @Schema(description = "变更后状态")
    private Integer toStatus;

    @Schema(description = "操作人")
    private Long operator;

    @Schema(description = "操作说明")
    private String remark;
}
