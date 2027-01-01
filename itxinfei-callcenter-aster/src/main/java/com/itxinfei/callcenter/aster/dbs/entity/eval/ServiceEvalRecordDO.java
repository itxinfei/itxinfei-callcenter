package com.itxinfei.callcenter.aster.dbs.entity.eval;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 服务评价记录。
 *
 * <p>{@code raw_key} 必须留：客户按的是 3 分还是"不满意"，原始键位是唯一证据。
 * 只存归一化分值，以后换口径就追不回来了。{@code mode} 也存在记录上，两种模式混在一张表里
 * 算平均分会失真，存了模式才能分开统计。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_satisfaction")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class ServiceEvalRecordDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "通话 UniqueID")
    private String callId;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "接听分机或队列名")
    private String extension;

    @Schema(description = "本次使用的评价模式")
    private Integer mode;

    @Schema(description = "客户按下的原始键")
    private String rawKey;

    @Schema(description = "归一化分值 1-5，未评价为空")
    private Integer score;

    @Schema(description = "是否已评价")
    private Boolean evaluated;

    @Schema(description = "渠道：1 按键 2 短信 3 页面")
    private Integer channelType;

    @Schema(description = "文字备注")
    private String comment;
}
