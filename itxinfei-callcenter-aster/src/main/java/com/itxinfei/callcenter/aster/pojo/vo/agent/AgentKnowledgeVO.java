package com.itxinfei.callcenter.aster.pojo.vo.agent;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.KbTriggerTypeEnum;
import com.mybatisflex.annotation.Column;
import com.itxinfei.callcenter.aster.realtime.knowledge.dto.KbTriggerConfig;
import com.itxinfei.callcenter.aster.realtime.knowledge.dto.SearchConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 智能体知识库详情出参。
 *
 * <p>DEC-17：{@code GET /knowledge/{id}} 原来直接返回 {@code AgentKnowledgeDO}，基类内部字段
 * （tenantCode/createOrg/createUser/updateTime/params）一并进了浏览器；本 VO 只保留编辑回填要用的
 * 业务字段与 {@code createTime}，字段类型与注解照抄 DO，序列化形态不变。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体知识库详情")
public class AgentKnowledgeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    private Long id;

    @Schema(description = "所属智能体ID（call_agent.id）")
    private Long agentId;

    @Schema(description = "知识库编码；function 触发时为模型路由键，同一智能体内须唯一且蛇形命名；interceptor 触发可空")
    private String code;

    @Schema(description = "知识库名称")
    private String name;

    @Schema(description = "知识库描述；function 触发时作为模型判定何时调用的依据")
    private String description;

    @Schema(description = "触发通道：interceptor=拦截器门控 / function=模型工具调用")
    private KbTriggerTypeEnum triggerType;

    @Schema(description = "知识库来源")
    @Dict(name = "KNOWLEDGE_SOURCE")
    private Integer source;

    @Schema(description = "检索配置（各来源通用）；maxkb 存 workspaceId/knowledgeId")
    private SearchConfig searchConfig;

    @Schema(description = "门控规则（仅 trigger_type=interceptor 用）")
    private KbTriggerConfig triggerConfig;

    @Schema(description = "检索相似度阈值（0.00-2.00）")
    private Double similarity;

    @Schema(description = "检索返回片段数（top-k）")
    private Integer topNumber;

    @Schema(description = "检索方式：embedding=向量 / keywords=全文关键词 / hybrid=混合")
    @Dict(name = "KNOWLEDGE_SEARCH_MODE")
    private String searchMode;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;

    /**
     * 扩展参数/字典翻译（显式声明，非基类继承）。
     *
     * <p>DEC-17：{@code DictBindInterceptor} 只在 bean 存在 {@code params} 字段时才回填
     * {@code @Dict} 译文；本类是纯 POJO（不再继承 {@code TenantEntity}），若不显式声明容器，
     * {@link #source} / {@link #searchMode} 的字典翻译会静默失效。故与 {@code DictVO}
     * 同口径保留此字段。</p>
     */
    @Column(ignore = true)
    private Map<String, Object> params = new HashMap<>();
}
