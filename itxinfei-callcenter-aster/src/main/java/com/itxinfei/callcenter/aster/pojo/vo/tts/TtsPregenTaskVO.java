package com.itxinfei.callcenter.aster.pojo.vo.tts;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * TTS 预生成批次进度视图：批次头 + 明细列表。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class TtsPregenTaskVO {

    @Schema(description = "批次ID")
    private Long id;

    @Schema(description = "状态：0-待处理，1-执行中，2-已完成")
    private Integer status;

    @Schema(description = "总条数")
    private Integer totalCount;

    @Schema(description = "成功条数")
    private Integer successCount;

    @Schema(description = "失败条数")
    private Integer failedCount;

    @Schema(description = "明细列表")
    private List<Item> items;

    /**
     * 明细条目。
     */
    @Data
    public static class Item {

        @Schema(description = "批次内序号")
        private Integer seq;

        @Schema(description = "合成文本")
        private String content;

        @Schema(description = "语音名称")
        private String name;

        @Schema(description = "状态：0-待处理，1-执行中，2-成功，3-失败")
        private Integer status;

        @Schema(description = "合成后的语音名称")
        private String voiceName;

        @Schema(description = "失败原因")
        private String errorMessage;

        @Schema(description = "已重试次数")
        private Integer retryCount;
    }
}
