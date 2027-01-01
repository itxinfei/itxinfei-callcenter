package com.itxinfei.callcenter.aster.dbs.entity.customer;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.common.validated.group.Validation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 客户档案。
 *
 * <p>只回答一个问题：这个号码是谁。造册的时机是坐席接完电话顺手登记，
 * 不强求营销系统那一套完整客户模型——字段多了没人填，反而全空。</p>
 *
 * <p>号码是库里唯一的真身，接口一律返回脱敏值，全号不出服务端。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_customer")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallCustomerDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    @NotNull(groups = Validation.Update.class, message = "客户ID不能为空")
    private Long id;

    @Schema(description = "客户号码（全号）")
    @NotBlank(groups = Validation.Create.class, message = "客户号码不能为空")
    private String phone;

    @Schema(description = "客户姓名")
    private String name;

    @Schema(description = "所属公司")
    private String company;

    @Schema(description = "标签，逗号分隔")
    private String tags;

    @Schema(description = "等级：1 普通 2 重点 3 VIP")
    private Integer level;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "来源：1 手动建档")
    private Integer source;
}
