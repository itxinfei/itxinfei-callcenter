package com.itxinfei.callcenter.system.vo;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.system.dbs.entity.tenant.CoreTenant;

import java.util.Set;

/**
 * 租户新增信息
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class TenantCreateVO extends CoreTenant {

	@NotEmpty(message = "功能CODE不能为空", groups = Validation.Create.class)
	private Set<String> functionCode;

}
