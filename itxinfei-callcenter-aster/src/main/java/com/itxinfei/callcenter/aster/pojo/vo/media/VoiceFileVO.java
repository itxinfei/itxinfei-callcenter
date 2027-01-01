package com.itxinfei.callcenter.aster.pojo.vo.media;

import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 语音文件出参（分页、列表、详情共用）。
 *
 * <p>DEC-17：{@code /voice/page}、{@code /voice/list}、{@code /voice/{id}} 原来直接返回
 * {@code CallVoiceFileDO}，基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code purpose} 在实体里就是枚举且带 {@code @JsonValue}，这里照抄类型，对外仍是数字口径。
 * 对象存储文件 ID 与格式是运营配置数据，不是凭据，不做掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "语音文件")
public class VoiceFileVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "语音文件ID")
    private Long id;

    @Schema(description = "文件名称")
    private String name;

    @Schema(description = "对象存储文件ID，对应 tb_resource_file")
    private Long fileId;

    @Schema(description = "时长（毫秒）")
    private Integer duration;

    @Schema(description = "格式，如 wav/mp3")
    private String format;

    @Schema(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音")
    private VoicePurposeEnum purpose;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
