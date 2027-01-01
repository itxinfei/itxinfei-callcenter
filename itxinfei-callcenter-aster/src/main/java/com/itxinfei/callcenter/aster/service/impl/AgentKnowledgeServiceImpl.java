package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.json.JSONUtil;
import com.itxinfei.callcenter.aster.constants.KbSourceEnum;
import com.itxinfei.callcenter.aster.constants.KbTriggerTypeEnum;
import com.itxinfei.callcenter.aster.constants.SearchModeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentKnowledgeMapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.KnowledgeAdminMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeVO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeTestDTO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeTestVO;
import com.itxinfei.callcenter.aster.realtime.knowledge.dto.KbTriggerConfig;
import com.itxinfei.callcenter.aster.realtime.knowledge.dto.SearchConfig;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbQuery;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbResult;
import com.itxinfei.callcenter.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.itxinfei.callcenter.aster.service.IAgentKnowledgeService;
import com.itxinfei.callcenter.aster.utils.CodeRules;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 智能体知识库 Service 实现
 * <p>
 * 这些字段直接参与实时会话装配（{@code KnowledgeBaseRegistry}），所以按运行期真实约束校验：
 * <ul>
 *     <li>function 触发必须有 code（模型工具路由键），同智能体内唯一，蛇形命名。</li>
 *     <li>interceptor 触发必须有 triggerConfig，且关键词/疑问词至少一项，否则门控永远不命中。</li>
 *     <li>MaxKB 来源要 workspaceId + knowledgeId；自定义来源要 http(s) 地址。</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class AgentKnowledgeServiceImpl extends BaseServiceImpl<AgentKnowledgeMapper, AgentKnowledgeDO>
        implements IAgentKnowledgeService {

    private static final int MAX_NAME = 100;
    private static final int MAX_DESCRIPTION = 999;
    private static final int MAX_CODE = CodeRules.MAX_SNAKE_LENGTH;

    private final AgentKnowledgeDao agentKnowledgeDao;
    private final CallAgentDao callAgentDao;
    private final KnowledgeAdminMapper knowledgeAdminMapper;
    private final KbRetrieverFactory kbRetrieverFactory;

    @Override
    public Pg<AgentKnowledgeListVO> page(KnowledgeQueryVO query) {
        return agentKnowledgeDao.page(query);
    }

    @Override
    public AgentKnowledgeVO detail(Long id) {
        return toVO(loadById(id));
    }

    /** 详情出参与内部链路共用：校验存在后返回 DO，避免内部调用被迫吃 VO */
    private AgentKnowledgeDO loadById(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "知识库ID不能为空");
        AgentKnowledgeDO kb = getById(id);
        CallcenterAssert.notNull(kb, CallcenterError.Business, "知识库不存在");
        return kb;
    }

    /** DEC-17：只带白名单字段，基类内部字段不外泄；同名字段用 BeanUtils 拷贝，枚举/JSON 类型原样保留 */
    private AgentKnowledgeVO toVO(AgentKnowledgeDO kb) {
        AgentKnowledgeVO vo = new AgentKnowledgeVO();
        BeanUtils.copyProperties(kb, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(AgentKnowledgeDO knowledge) {
        knowledge.setId(null);
        normalize(knowledge, null);
        return save(knowledge);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(AgentKnowledgeDO knowledge) {
        CallcenterAssert.notNull(knowledge.getId(), CallcenterError.Business, "知识库ID不能为空");
        CallcenterAssert.notNull(getById(knowledge.getId()), CallcenterError.Business, "知识库不存在");
        normalize(knowledge, knowledge.getId());
        String searchConfig = knowledge.getSearchConfig() == null ? null : JSONUtil.toJsonStr(knowledge.getSearchConfig());
        String triggerConfig = knowledge.getTriggerConfig() == null ? null : JSONUtil.toJsonStr(knowledge.getTriggerConfig());
        return knowledgeAdminMapper.updateAllFields(knowledge, searchConfig, triggerConfig) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "知识库不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "知识库不存在");
        return agentKnowledgeDao.enable(id, enabled);
    }

    private void normalize(AgentKnowledgeDO kb, Long excludeId) {
        CallcenterAssert.notNull(kb.getAgentId(), CallcenterError.Business, "请选择所属智能体");
        AgentDO agent = callAgentDao.getById(kb.getAgentId());
        CallcenterAssert.notNull(agent, CallcenterError.Business, "所选智能体不存在，请刷新后重新选择");

        kb.setName(trim(kb.getName()));
        CallcenterAssert.notNull(kb.getName(), CallcenterError.Business, "知识库名称不能为空");
        CallcenterAssert.isTrue(kb.getName().length() <= MAX_NAME, CallcenterError.Business,
                "知识库名称不能超过 " + MAX_NAME + " 个字符");

        kb.setDescription(trim(kb.getDescription()));
        CallcenterAssert.notNull(kb.getDescription(), CallcenterError.Business, "知识库描述不能为空");
        CallcenterAssert.isTrue(kb.getDescription().length() <= MAX_DESCRIPTION, CallcenterError.Business,
                "知识库描述不能超过 " + MAX_DESCRIPTION + " 个字符");

        KbTriggerTypeEnum triggerType = kb.getTriggerType();
        CallcenterAssert.notNull(triggerType, CallcenterError.Business, "请选择触发通道");
        kb.setCode(trim(kb.getCode()));
        if (KbTriggerTypeEnum.FUNCTION == triggerType) {
            CallcenterAssert.notNull(kb.getCode(), CallcenterError.Business, "工具调用方式必须填写知识库编码（模型工具路由键）");
        }
        if (kb.getCode() != null) {
            CallcenterAssert.isTrue(kb.getCode().length() <= MAX_CODE, CallcenterError.Business,
                    "知识库编码不能超过 " + MAX_CODE + " 个字符");
            CallcenterAssert.isTrue(CodeRules.isSnake(kb.getCode()), CallcenterError.Business,
                    "知识库编码只能用蛇形命名：小写字母开头，仅含小写字母、数字、下划线，如 kb_refund");
            CallcenterAssert.isTrue(!agentKnowledgeDao.codeExistSameAgent(kb.getAgentId(), kb.getCode(), excludeId),
                    CallcenterError.Business, "同一智能体下知识库编码已存在：" + kb.getCode());
        }

        CallcenterAssert.notNull(kb.getSource(), CallcenterError.Business, "请选择知识库来源");
        CallcenterAssert.notNull(KbSourceEnum.of(kb.getSource()), CallcenterError.Business,
                "知识库来源只支持 0 系统、1 MaxKB、99 自定义");

        CallcenterAssert.notNull(SearchModeEnum.of(kb.getSearchMode()), CallcenterError.Business,
                "检索方式只支持 embedding、keywords、hybrid");
        CallcenterAssert.notNull(kb.getSimilarity(), CallcenterError.Business, "检索阈值不能为空");
        CallcenterAssert.isTrue(kb.getSimilarity() >= 0D && kb.getSimilarity() <= 2D, CallcenterError.Business,
                "检索阈值需在 0-2 之间（MaxKB 混合检索综合得分可能大于 1）");
        CallcenterAssert.notNull(kb.getTopNumber(), CallcenterError.Business, "检索片段数不能为空");
        CallcenterAssert.isTrue(kb.getTopNumber() >= 1 && kb.getTopNumber() <= 20, CallcenterError.Business,
                "检索片段数需在 1-20 之间");

        normalizeSearchConfig(kb);
        normalizeTriggerConfig(kb);
        if (KbTriggerTypeEnum.FUNCTION == triggerType) {
            kb.setTriggerConfig(null);
        }
        if (kb.getEnabled() == null) {
            kb.setEnabled(Boolean.TRUE);
        }
    }

    private void normalizeSearchConfig(AgentKnowledgeDO kb) {
        SearchConfig config = kb.getSearchConfig();
        if (KbSourceEnum.MAXKB.getValue().equals(kb.getSource())) {
            CallcenterAssert.notNull(config, CallcenterError.Business, "MaxKB 来源需要填写检索配置");
            config.setWorkspaceId(trimToDefault(config.getWorkspaceId(), "default"));
            config.setKnowledgeId(trim(config.getKnowledgeId()));
            CallcenterAssert.notNull(config.getKnowledgeId(), CallcenterError.Business,
                    "MaxKB 来源需要填写知识库 UUID（knowledgeId）");
            kb.setSearchConfig(config);
            return;
        }
        if (KbSourceEnum.CUSTOM.getValue().equals(kb.getSource())) {
            CallcenterAssert.notNull(config, CallcenterError.Business, "自定义来源需要填写检索配置");
            config.setUrl(trim(config.getUrl()));
            CallcenterAssert.notNull(config.getUrl(), CallcenterError.Business, "自定义来源需要填写检索接口地址");
            CallcenterAssert.isTrue(config.getUrl().matches("^https?://.+"), CallcenterError.Business,
                    "检索接口地址必须以 http:// 或 https:// 开头");
            String method = trimToDefault(config.getMethod(), "POST").toUpperCase();
            CallcenterAssert.isTrue("GET".equals(method) || "POST".equals(method), CallcenterError.Business,
                    "请求方式只支持 GET 或 POST");
            config.setMethod(method);
            config.setQueryParamName(trimToDefault(config.getQueryParamName(), "query"));
            config.setTitleField(trimToDefault(config.getTitleField(), "title"));
            config.setContentField(trimToDefault(config.getContentField(), "content"));
            config.setScoreField(trimToDefault(config.getScoreField(), "score"));
            if (config.getTimeoutMs() != null) {
                CallcenterAssert.isTrue(config.getTimeoutMs() >= 500 && config.getTimeoutMs() <= 10000, CallcenterError.Business,
                        "检索超时需在 500-10000 毫秒之间");
            }
            kb.setSearchConfig(config);
            return;
        }
        // 系统来源本期只留口，保留 systemKbId 即可
        if (config != null) {
            config.setSystemKbId(trim(config.getSystemKbId()));
            kb.setSearchConfig(config);
        }
    }

    private void normalizeTriggerConfig(AgentKnowledgeDO kb) {
        if (KbTriggerTypeEnum.FUNCTION == kb.getTriggerType()) {
            return;
        }
        KbTriggerConfig config = kb.getTriggerConfig();
        CallcenterAssert.notNull(config, CallcenterError.Business, "拦截器门控方式必须填写门控规则");
        CallcenterAssert.isTrue(Fc.isNotEmpty(config.getKeywords()) || Fc.isNotEmpty(config.getQuestionMarkers()),
                CallcenterError.Business, "门控规则至少要有一条领域关键词或疑问词，否则永远不命中");
        String logic = trimToDefault(config.getLogic(), "OR").toUpperCase();
        CallcenterAssert.isTrue(List.of("OR", "AND", "KEYWORD_ONLY").contains(logic), CallcenterError.Business,
                "门控组合逻辑只支持 OR、AND、KEYWORD_ONLY");
        config.setLogic(logic);
        if (config.getMinLength() != null) {
            CallcenterAssert.isTrue(config.getMinLength() >= 1 && config.getMinLength() <= 50, CallcenterError.Business,
                    "最短实质长度需在 1-50 之间");
        }
        if (config.getTurnMin() != null) {
            CallcenterAssert.isTrue(config.getTurnMin() >= 0, CallcenterError.Business, "轮次窗口下界不能为负");
        }
        if (config.getTurnMax() != null) {
            CallcenterAssert.isTrue(config.getTurnMax() >= 0, CallcenterError.Business, "轮次窗口上界不能为负");
        }
        if (config.getTurnMin() != null && config.getTurnMax() != null) {
            CallcenterAssert.isTrue(config.getTurnMin() <= config.getTurnMax(), CallcenterError.Business,
                    "轮次窗口下界不能大于上界");
        }
        kb.setTriggerConfig(config);
    }

    @Override
    public KnowledgeTestVO testRetrieve(Long id, KnowledgeTestDTO dto) {
        AgentKnowledgeDO kb = loadById(id);
        KnowledgeTestVO vo = new KnowledgeTestVO();
        vo.setSource(kb.getSource());
        KbSourceEnum source = KbSourceEnum.of(kb.getSource());
        vo.setSourceName(source == null ? "未知" : source.getName());
        vo.setSearchMode(kb.getSearchMode());
        vo.setThreshold(kb.getSimilarity());
        if (KbSourceEnum.SYSTEM == source) {
            vo.setNote("系统知识库检索来源本期未接入，试搜只返回空结果；接入后本页可直接验证。");
        }

        KbQuery query = new KbQuery()
                .setQuery(dto.getQuery().trim())
                .setTopK(Fc.notNull(dto.getTopNumber()) ? dto.getTopNumber() : kb.getTopNumber())
                .setSimilarity(kb.getSimilarity())
                .setMode(SearchModeEnum.of(kb.getSearchMode()))
                .setConfig(kb.getSearchConfig());

        long start = System.currentTimeMillis();
        try {
            KbResult result = kbRetrieverFactory.get(source).retrieve(query);
            vo.setElapsedMs(System.currentTimeMillis() - start);
            vo.setBestScore(result == null ? null : result.getBestScore());
            vo.setChunks(result == null ? List.of() : KbResult.filterByScore(result.getChunks(), kb.getSimilarity()));
            vo.setHit(result != null && result.hit(Fc.toDouble(kb.getSimilarity(), 0D)));
        } catch (Exception e) {
            // 试搜要能把失败原因带回来，方便排查地址/凭证/token 配置，不能像运行期那样 fail-open 吞掉
            vo.setElapsedMs(System.currentTimeMillis() - start);
            vo.setChunks(List.of());
            vo.setHit(Boolean.FALSE);
            vo.setError("检索调用失败：" + (Fc.isBlank(e.getMessage()) ? e.getClass().getSimpleName() : e.getMessage()));
        }
        return vo;
    }

    private String trim(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }

    private String trimToDefault(String value, String defaultValue) {
        return Fc.isBlank(value) ? defaultValue : value.trim();
    }
}
