package com.itxinfei.callcenter.aster.pojo.vo.media;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 语音文件查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class VoiceFileQueryVO {

    @Schema(description = "文件名称，模糊匹配")
    private String name;

    @Schema(description = "用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音")
    private Integer purpose;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
