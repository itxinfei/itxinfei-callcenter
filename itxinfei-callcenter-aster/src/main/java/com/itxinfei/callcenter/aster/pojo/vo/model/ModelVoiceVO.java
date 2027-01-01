package com.itxinfei.callcenter.aster.pojo.vo.model;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 音色出参（分页与详情共用）。
 *
 * <p>DEC-17：音色原先直接返回 {@code ModelVoiceDO}，基类内部字段随之外泄；本 VO 只保留
 * 页面要用的字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "音色")
public class ModelVoiceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "音色ID")
    private Long id;

    @Schema(description = "音色名称")
    private String name;

    @Schema(description = "音色描述")
    private String description;

    @Schema(description = "模型ID")
    private Long modelId;

    @Schema(description = "音色文件：资源文件ID 或可访问的音频地址")
    private String voiceFile;

    @Schema(description = "音色ID，传递给模型的值")
    private String voiceId;

    @Schema(description = "创建类型")
    @Dict(name = DictTypeConstants.VOICE_CREATE_TYPE)
    private Integer createType;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;
}
