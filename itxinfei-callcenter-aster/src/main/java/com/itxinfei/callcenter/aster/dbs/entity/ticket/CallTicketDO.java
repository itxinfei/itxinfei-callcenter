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
import jakarta.validation.constraints.NotBlank;

import java.util.Date;

/**
 * 轻量工单。
 *
 * <p>只解决一件事：一通电话里答应了客户要做的事，必须有人认领、有人处理、有结果记录。
 * 不引入流程引擎、不接审批链，状态就三个：待派、处理中、已关闭。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_ticket")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallTicketDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "工单号")
    private String ticketNo;

    @Schema(description = "标题")
    @NotBlank(message = "工单标题不能为空")
    private String title;

    @Schema(description = "问题描述")
    private String content;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "关联通话 UniqueID")
    private String callId;

    @Schema(description = "客户档案ID，建单时按号码自动匹配")
    private Long customerId;

    @Schema(description = "来源：1 来电弹屏 2 手动 3 通话记录")
    private Integer source;

    @Schema(description = "工单分类")
    private String category;

    @Schema(description = "优先级：1 低 2 中 3 高")
    private Integer priority;

    @Schema(description = "状态：1 待派 2 处理中 3 已关闭")
    private Integer status;

    @Schema(description = "处理人")
    private Long assignee;

    @Schema(description = "处理组（技能组ID），与处理人二选一；派给组的单子组内谁都能认领")
    private Long assigneeGroup;

    @Schema(description = "创建人")
    private Long creator;

    @Schema(description = "SLA 截止时间")
    private Date deadline;

    @Schema(description = "关闭时间")
    private Date closeTime;

    @Schema(description = "关闭说明")
    private String closeRemark;
}
