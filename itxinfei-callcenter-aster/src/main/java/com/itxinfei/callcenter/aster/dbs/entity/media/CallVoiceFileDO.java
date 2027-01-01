package com.itxinfei.callcenter.aster.dbs.entity.media;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 语音文件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_voice_file")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallVoiceFileDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "语音文件ID")
    private Long id;

    @Schema(description = "文件名称")
    @NotBlank(message = "文件名称不能为空")
    private String name;

    @Schema(description = "对象存储文件ID，对应 tb_resource_file")
    @NotNull(message = "文件ID不能为空")
    private Long fileId;

    @Schema(description = "时长（毫秒）")
    private Integer duration;

    @Schema(description = "格式，如 wav/mp3")
    private String format;

    @Schema(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音 4:合规告知音")
    private VoicePurposeEnum purpose;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
