package com.itxinfei.xfhj.aster.pojo.vo.tts;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * TTS 预生成批量结果中的一条：成功的带语音文件 ID，失败的带原因。
 *
 * @author 心飞
 */
@Data
@Schema(description = "TTS 预生成结果")
public class TtsPregenResultVO {

    @Schema(description = "文本")
    private String text;

    @Schema(description = "语音文件名称")
    private String name;

    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "成功时的语音文件ID")
    private Long voiceId;

    @Schema(description = "失败原因")
    private String errorMessage;

    public static TtsPregenResultVO ok(String text, String name, Long voiceId) {
        TtsPregenResultVO vo = new TtsPregenResultVO();
        vo.setText(text);
        vo.setName(name);
        vo.setSuccess(true);
        vo.setVoiceId(voiceId);
        return vo;
    }

    public static TtsPregenResultVO fail(String text, String name, String errorMessage) {
        TtsPregenResultVO vo = new TtsPregenResultVO();
        vo.setText(text);
        vo.setName(name);
        vo.setSuccess(false);
        vo.setErrorMessage(errorMessage);
        return vo;
    }
}
