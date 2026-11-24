package com.qidiangk.xfhj.aster.dbs.entity.model;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.xfhj.aster.constants.DictTypeConstants;
import com.qidiangk.xfhj.aster.support.crypto.ApiKeyTypeHandler;
import com.qidiangk.xfhj.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.dictbind.annotation.Dict;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 模型
 *
 * @author mr.g
 */
@Data
@Table(value = "call_model")
@EqualsAndHashCode(callSuper = true)
public class ModelDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "模型ID 不能为空")
    @Schema(description = "模型ID")
    private Long id;
    /**
     * 模型名称
     */
    @Schema(description = "模型名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型名称 不能为空")
    private String name;
    /**
     * 厂商 字典：MODEL_PROVIDER
     */
    @Schema(description = "厂商")
    @Dict(name = DictTypeConstants.MODEL_PROVIDER)
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "厂商 不能为空")
    private String provider;
    /**
     * 模型类型 字典：MODEL_TYPE
     */
    @Schema(description = "模型类型")
    @Dict(name = DictTypeConstants.MODEL_TYPE)
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "模型类型 不能为空")
    private Integer type;
    /**
     * 模型名
     */
    @Schema(description = "模型名")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型名 不能为空")
    private String model;
    /**
     * 模型地址
     */
    @Schema(description = "模型地址")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "模型地址 不能为空")
    private String url;
    /**
     * 模型KEY，落库自动加密（enc:v1: 前缀），读取自动解密；存量明文按原值兼容
     */
    @Schema(description = "模型KEY")
    @NotBlank(groups = Validation.Create.class, message = "模型KEY 不能为空")
    @Column(typeHandler = ApiKeyTypeHandler.class)
    private String apiKey;

}
