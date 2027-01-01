package com.itxinfei.callcenter.aster.pojo.vo.agent;

import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import com.itxinfei.callcenter.aster.pojo.vo.skill.AgentSkillVO;
import com.mybatisflex.annotation.Column;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能体详情，附带技能与知识库配置（DEC-17：不得继承实体）。
 *
 * <p>原实现为 {@code AgentDetailVO extends AgentDO}，基类内部字段（tenantCode / createOrg /
 * createUser / updateUser / deleteTime / params）会随响应整包外泄。本类改为纯 POJO，
 * 只保留 {@code AgentDO} 的业务字段。</p>
 *
 * <p>嵌套的技能 / 知识库同样不再内嵌 DO：分别复用 {@link AgentSkillVO} 与 {@link AgentKnowledgeVO}
 * （均为纯 POJO 出参），避免子对象把 {@code TenantEntity} 内部字段二次带进响应。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class AgentDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "智能体ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "厂商")
    @Dict(name = DictTypeConstants.MODEL_PROVIDER)
    private String provider;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "模型ID")
    private Long modelId;

    @Schema(description = "音色")
    private String voice;

    @Schema(description = "开场语 为空则由模型先开口")
    private String greeting;

    @Schema(description = "提示词")
    private String instructions;

    @Schema(description = "VAD 检测阈值 [-1.0, 1.0]，值越低越灵敏，嘈杂环境建议调高")
    private Double turnDetectionThreshold;

    @Schema(description = "VAD 断句静音时长（ms） 取值范围 [200, 6000]")
    private Integer silenceDurationMs;

    @Schema(description = "静默引导超时（ms） [5000, 30000]")
    private Integer idleTimeoutMs;

    @Schema(description = "静默提示几次挂机")
    private Integer idleHangupCount;

    @Schema(description = "静默挂机结束语 为空由模型自动生成")
    private String idleHangupText;

    @Schema(description = "模型特异性参数")
    private Map<String, Object> modelParams;

    @Schema(description = "状态 （0：未启用 1：启用）")
    private Boolean status;

    @Schema(description = "拦截/工具技能，按执行顺序升序")
    private List<AgentSkillVO> skills;

    @Schema(description = "知识库配置")
    private List<AgentKnowledgeVO> knowledges;

    /**
     * 扩展参数/字典翻译（显式声明，非基类继承）。
     *
     * <p>{@link #provider} 带 {@code @Dict}；{@code DictBindInterceptor} 只在 bean 存在
     * {@code params} 字段时才回填译文。本类是纯 POJO，若不显式声明容器，字典翻译会静默失效
     * （与 {@code DictVO} / {@code AgentKnowledgeVO} 同口径）。</p>
     */
    @Column(ignore = true)
    private Map<String, Object> params = new HashMap<>();

}
