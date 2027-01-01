package com.itxinfei.callcenter.aster.dbs.entity.model;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 音色
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_model_voice")
@EqualsAndHashCode(callSuper = true)
public class ModelVoiceDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "音色ID 不能为空")
    @Schema(description = "音色ID")
    private Long id;
    /**
     * 音色名称
     */
    @Schema(description = "音色名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "音色名称 不能为空")
    private String name;
    /**
     * 音色描述
     */
    @Schema(description = "音色描述")
    private String description;
    /**
     * 模型ID
     */
    @Schema(description = "模型ID")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "模型ID 不能为空")
    private Long modelId;
    /**
     * 音色文件（选填）
     * <br/>
     * 资源文件ID 或可访问的音频地址，用于试听与克隆留档；
     * 火山等只认音色ID（voiceId）的厂商可以不填。
     */
    @Schema(description = "音色文件")
    private String voiceFile;
    /**
     * 音色ID，传递给模型的值
     */
    @Schema(description = "音色ID，传递给模型的值")
    private String voiceId;
    /**
     * 创建类型 字典：VOICE_CREATE_TYPE
     */
    @Schema(description = "创建类型")
    @Dict(name = DictTypeConstants.VOICE_CREATE_TYPE)
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "创建类型 不能为空")
    private Integer createType;

}
