package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 质检设置出参。
 *
 * <p>DEC-17：{@code GET /quality/setting} 原来直接返回 {@code QualitySettingDO}；本 VO 只保留页面要改的几个开关与配置项，
 * 基类内部字段不外泄。设置本身没有「创建时间」这类展示需求，故不带时间字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检设置")
public class QualitySettingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "设置ID")
    private Long id;

    @Schema(description = "挂断后是否自动质检：1 是，0 否")
    private Integer enabled;

    @Schema(description = "质检用模型（call_model.id）")
    private Long modelId;

    @Schema(description = "文本来源：TEXT 对话文本，ASR 录音转写")
    private String source;

    @Schema(description = "自动质检署名")
    private String inspector;

    @Schema(description = "评分要求，留空用内置默认")
    private String prompt;

    @Schema(description = "评分规则 JSON：五维名称/含义/满分 + 优秀线/合格线，留空用内置默认")
    private String rules;

    @Schema(description = "通话时长低于该秒数不自动质检")
    private Integer minSeconds;

    @Schema(description = "每日自动抽检：1 是，0 否")
    private Integer autoSampleEnabled;

    @Schema(description = "自动抽检比例（百分比 1-100）")
    private Integer autoSampleRatio;
}
