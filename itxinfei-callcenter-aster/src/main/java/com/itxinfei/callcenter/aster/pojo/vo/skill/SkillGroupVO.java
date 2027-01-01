package com.itxinfei.callcenter.aster.pojo.vo.skill;

import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillStrategyEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 技能组出参（分页、列表、详情共用）。
 *
 * <p>DEC-17：{@code /skill/page}、{@code /skill/list}、{@code /skill/{id}} 原来直接返回
 * {@code CallSkillGroupDO}，基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code strategyType}/{@code fullBusyType}/{@code overflowType} 在实体里就是枚举且带 {@code @JsonValue}，
 * 这里照抄类型，对外仍是数字口径，不因换 VO 而变成枚举名。队列名、溢出目标值是运营配置数据，不是凭据，不做掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "技能组")
public class SkillGroupVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "技能组ID")
    private Long id;

    @Schema(description = "技能组名称")
    private String name;

    @Schema(description = "租户内逻辑队列名；Asterisk 物理队列名为 t{租户编码}_逻辑名，默认租户不加前缀")
    private String queueName;

    @Schema(description = "分配策略 0:随机 1:轮询 2:最长空闲 3:当天最少应答 4:最长话后时长")
    private SkillStrategyEnum strategyType;

    @Schema(description = "全忙处理 0:排队 1:溢出 2:挂机")
    private FullBusyTypeEnum fullBusyType;

    @Schema(description = "溢出策略 0:挂机 1:转IVR 2:转技能组 3:转外线")
    private OverflowTypeEnum overflowType;

    @Schema(description = "溢出策略值：转IVR=路由编码或ID；转技能组=技能组ID；转外线=完整拨号串")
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
