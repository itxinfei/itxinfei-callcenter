package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通话录音标识
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CdrRecordingVO {

    @Schema(description = "录音文件标识。数字为文件服务记录ID，路径为 Asterisk 本地录音路径")
    private String fileId;

    @Schema(description = "文件服务地址，仅数字文件ID可生成；本地路径为空")
    private String url;
}
