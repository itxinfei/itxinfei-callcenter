package com.itxinfei.callcenter.aster.dbs.entity.dnc;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.aster.constants.DncScopeEnum;
import com.itxinfei.callcenter.aster.constants.DncSourceEnum;

/**
 * 禁呼名单（DNC）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_dnc")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallDncDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "名单ID")
    private Long id;

    @Schema(description = "被禁呼号码，统一为纯数字")
    @NotBlank(message = "号码不能为空")
    private String phone;

    @Schema(description = "层级 1:全局 2:租户；全局行 tenant_code=GLOBAL")
    private DncScopeEnum scope;

    @Schema(description = "来源 1:手动录入 2:通话标记拉黑 3:名单导入")
    private DncSourceEnum source;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
