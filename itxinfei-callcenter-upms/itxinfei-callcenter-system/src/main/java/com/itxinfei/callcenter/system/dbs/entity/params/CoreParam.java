package com.itxinfei.callcenter.system.dbs.entity.params;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;

/**
 * 系统参数
 * 
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table("tb_core_param")
@EqualsAndHashCode(callSuper = true)
public class CoreParam extends BaseEntity {

    @Schema(description = "主键")
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
	@NotNull(message = "id不能为空", groups = {Validation.Update.class})
    private Long id;
    @Schema(description = "参数编码")
	@NotBlank(message = "参数编码不能为空", groups = {Validation.Create.class})
    private String code;
    @Schema(description = "参数名称")
	@NotBlank(message = "参数名称不能为空", groups = {Validation.Create.class})
    private String name;
    @Schema(description = "参数值")
	@NotBlank(message = "参数值不能为空", groups = {Validation.Create.class})
    private String value;
    @Schema(description = "备注")
    private String note;
}
