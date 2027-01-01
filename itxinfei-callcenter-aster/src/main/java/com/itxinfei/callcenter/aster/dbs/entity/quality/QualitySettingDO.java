package com.itxinfei.callcenter.aster.dbs.entity.quality;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 录音质检设置：决定「谁来质检、什么时候质检、按什么要求质检」
 * <p>
 * 一张表一行，按租户隔离。全部字段都在后台页面改，换质检模型、开关自动质检、改评分要求都不用动代码。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quality_setting")
@EqualsAndHashCode(callSuper = true)
public class QualitySettingDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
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

    @Schema(description = "每日自动抽检：1 是，0 否；开启后凌晨按昨日通话以设定比例自动生成并执行抽检任务")
    private Integer autoSampleEnabled;

    @Schema(description = "自动抽检比例（百分比 1-100），仅在自动抽检开启时生效")
    private Integer autoSampleRatio;
}
