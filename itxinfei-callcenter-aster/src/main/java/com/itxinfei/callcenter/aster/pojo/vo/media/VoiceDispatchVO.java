package com.itxinfei.callcenter.aster.pojo.vo.media;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 语音下发清单项：PBX 侧拉取脚本照着这个列表下载文件。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "语音下发清单")
public class VoiceDispatchVO {

    @Schema(description = "语音文件ID（call_voice_file.id）")
    private Long voiceId;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "用途 0 通用 1 排队音 2 转坐席音 3 IVR 放音")
    private Integer purpose;

    @Schema(description = "格式")
    private String format;

    @Schema(description = "对象存储文件ID")
    private Long fileId;

    @Schema(description = "可下载的外链")
    private String url;

    @Schema(description = "PBX 侧落地路径（不带扩展名，Asterisk 会自动补）")
    private String targetPath;

    @Schema(description = "取链失败原因，成功为空")
    private String error;
}
