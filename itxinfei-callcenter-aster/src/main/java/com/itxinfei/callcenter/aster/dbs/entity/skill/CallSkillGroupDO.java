package com.itxinfei.callcenter.aster.dbs.entity.skill;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillStrategyEnum;

/**
 * 技能组（对应 Asterisk 的一个 queue）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_skill_group")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSkillGroupDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "技能组ID")
    private Long id;

    @Schema(description = "技能组名称")
    @NotBlank(message = "技能组名称不能为空")
    private String name;

    @Schema(description = "租户内逻辑队列名；Asterisk 物理队列名为 t{租户编码}_逻辑名，默认租户不加前缀")
    private String queueName;

    @Schema(description = "分配策略")
    private SkillStrategyEnum strategyType;

    @Schema(description = "全忙处理")
    private FullBusyTypeEnum fullBusyType;

    @Schema(description = "溢出策略")
    private OverflowTypeEnum overflowType;

    @Schema(description = "溢出策略值：转IVR=路由编码或ID；转技能组=技能组ID；转外线=完整拨号串(如 PJSIP/号码@中继名)")
    private String overflowValue;

    @Schema(description = "排队超时时间（秒）")
    private Integer timeOut;

    @Schema(description = "最大排队人数")
    private Integer queueLength;

    @Schema(description = "排队音，call_voice_file.id")
    private Long queueVoice;

    @Schema(description = "等待音乐类（Asterisk musiconhold.conf 中的类名），留空由系统回落 httpMusic")
    private String musiconhold;

    @Schema(description = "转坐席提示音，call_voice_file.id")
    private Long agentVoice;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
