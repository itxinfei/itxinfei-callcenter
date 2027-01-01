package com.itxinfei.callcenter.aster.pojo.vo.tts;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * TTS 预生成参数：把一段文本提前合成成语音文件入库，供 IVR 放音/排队音等场景直接引用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "TTS 预生成参数")
public class TtsPregenVO {

    @Schema(description = "要合成的文本，最长 500 字")
    @NotBlank(message = "合成文本不能为空")
    private String text;

    @Schema(description = "语音文件名称，留空自动生成")
    private String name;

    @Schema(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音")
    private Integer purpose;

    @Schema(description = "合成模型名，缺省 cosyvoice-v3-flash；需与音色配套且账号已开通")
    private String model;

    @Schema(description = "音色，缺省 longanyang（cosyvoice-v3-flash 真机验证可用）")
    private String voice;

    @Schema(description = "采样率 Hz，缺省 8000（电话场景）")
    private Integer sampleRate;
}
