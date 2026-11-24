package com.qidiangk.xfhj.aster.service.impl;

import cn.hutool.json.JSONUtil;
import com.qidiangk.xfhj.aster.constants.KbSourceEnum;
import com.qidiangk.xfhj.aster.constants.KbTriggerTypeEnum;
import com.qidiangk.xfhj.aster.constants.SearchModeEnum;
import com.qidiangk.xfhj.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.qidiangk.xfhj.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.xfhj.aster.dbs.dao.agent.mapper.AgentKnowledgeMapper;
import com.qidiangk.xfhj.aster.dbs.dao.agent.mapper.KnowledgeAdminMapper;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.qidiangk.xfhj.aster.pojo.vo.knowledge.KnowledgeQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.knowledge.KnowledgeTestDTO;
import com.qidiangk.xfhj.aster.pojo.vo.knowledge.KnowledgeTestVO;
import com.qidiangk.xfhj.aster.realtime.knowledge.dto.KbTriggerConfig;
import com.qidiangk.xfhj.aster.realtime.knowledge.dto.SearchConfig;
import com.qidiangk.xfhj.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.xfhj.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.xfhj.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.qidiangk.xfhj.aster.service.IAgentKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.regex.Pattern;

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
 * @author 心飞
 */
@Service
@RequiredArgsConstructor
public class AgentKnowledgeServiceImpl extends BaseServiceImpl<AgentKnowledgeMapper, AgentKnowledgeDO>
        implements IAgentKnowledgeService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{0,63}$");
    private static final int MAX_NAME = 100;
    private static final int MAX_DESCRIPTION = 999;
    private static final int MAX_CODE = 64;

    private final AgentKnowledgeDao agentKnowledgeDao;
    private final CallAgentDao callAgentDao;
    private final KnowledgeAdminMapper knowledgeAdminMapper;
    private final KbRetrieverFactory kbRetrieverFactory;

    @Override
    public Pg<AgentKnowledgeListVO> page(KnowledgeQueryVO query) {
        return agentKnowledgeDao.page(query);
    }

    @Override
    public AgentKnowledgeDO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "知识库ID不能为空");
        AgentKnowledgeDO kb = getById(id);
        JpowerAssert.notNull(kb, JpowerError.Business, "知识库不存在");
        return kb;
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
        JpowerAssert.notNull(knowledge.getId(), JpowerError.Business, "知识库ID不能为空");
        JpowerAssert.notNull(getById(knowledge.getId()), JpowerError.Business, "知识库不存在");
        normalize(knowledge, knowledge.getId());
        String searchConfig = knowledge.getSearchConfig() == null ? null : JSONUtil.toJsonStr(knowledge.getSearchConfig());
        String triggerConfig = knowledge.getTriggerConfig() == null ? null : JSONUtil.toJsonStr(knowledge.getTriggerConfig());
        return knowledgeAdminMapper.updateAllFields(knowledge, searchConfig, triggerConfig) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "知识库不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        JpowerAssert.notNull(getById(id), JpowerError.Business, "知识库不存在");
        return agentKnowledgeDao.enable(id, enabled);
    }

    private void normalize(AgentKnowledgeDO kb, Long excludeId) {
        JpowerAssert.notNull(kb.getAgentId(), JpowerError.Business, "请选择所属智能体");
        AgentDO agent = callAgentDao.getById(kb.getAgentId());
        JpowerAssert.notNull(agent, JpowerError.Business, "所选智能体不存在，请刷新后重新选择");

        kb.setName(trim(kb.getName()));
        JpowerAssert.notNull(kb.getName(), JpowerError.Business, "知识库名称不能为空");
        JpowerAssert.isTrue(kb.getName().length() <= MAX_NAME, JpowerError.Business,
                "知识库名称不能超过 " + MAX_NAME + " 个字符");

        kb.setDescription(trim(kb.getDescription()));
        JpowerAssert.notNull(kb.getDescription(), JpowerError.Business, "知识库描述不能为空");
        JpowerAssert.isTrue(kb.getDescription().length() <= MAX_DESCRIPTION, JpowerError.Business,
                "知识库描述不能超过 " + MAX_DESCRIPTION + " 个字符");

        KbTriggerTypeEnum triggerType = kb.getTriggerType();
        JpowerAssert.notNull(triggerType, JpowerError.Business, "请选择触发通道");
        kb.setCode(trim(kb.getCode()));
        if (KbTriggerTypeEnum.FUNCTION == triggerType) {
            JpowerAssert.notNull(kb.getCode(), JpowerError.Business, "工具调用方式必须填写知识库编码（模型工具路由键）");
        }
        if (kb.getCode() != null) {
            JpowerAssert.isTrue(kb.getCode().length() <= MAX_CODE, JpowerError.Business,
                    "知识库编码不能超过 " + MAX_CODE + " 个字符");
            JpowerAssert.isTrue(CODE_PATTERN.matcher(kb.getCode()).matches(), JpowerError.Business,
                    "知识库编码只能用蛇形命名：小写字母开头，仅含小写字母、数字、下划线，如 kb_refund");
            JpowerAssert.isTrue(!agentKnowledgeDao.codeExistSameAgent(kb.getAgentId(), kb.getCode(), excludeId),
                    JpowerError.Business, "同一智能体下知识库编码已存在：" + kb.getCode());
        }

        JpowerAssert.notNull(kb.getSource(), JpowerError.Business, "请选择知识库来源");
        JpowerAssert.notNull(KbSourceEnum.of(kb.getSource()), JpowerError.Business,
                "知识库来源只支持 0 系统、1 MaxKB、99 自定义");

        JpowerAssert.notNull(SearchModeEnum.of(kb.getSearchMode()), JpowerError.Business,
                "检索方式只支持 embedding、keywords、hybrid");
        JpowerAssert.notNull(kb.getSimilarity(), JpowerError.Business, "检索阈值不能为空");
        JpowerAssert.isTrue(kb.getSimilarity() >= 0D && kb.getSimilarity() <= 2D, JpowerError.Business,
                "检索阈值需在 0-2 之间（MaxKB 混合检索综合得分可能大于 1）");
        JpowerAssert.notNull(kb.getTopNumber(), JpowerError.Business, "检索片段数不能为空");
        JpowerAssert.isTrue(kb.getTopNumber() >= 1 && kb.getTopNumber() <= 20, JpowerError.Business,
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
            JpowerAssert.notNull(config, JpowerError.Business, "MaxKB 来源需要填写检索配置");
            config.setWorkspaceId(trimToDefault(config.getWorkspaceId(), "default"));
            config.setKnowledgeId(trim(config.getKnowledgeId()));
            JpowerAssert.notNull(config.getKnowledgeId(), JpowerError.Business,
                    "MaxKB 来源需要填写知识库 UUID（knowledgeId）");
            kb.setSearchConfig(config);
            return;
        }
        if (KbSourceEnum.CUSTOM.getValue().equals(kb.getSource())) {
            JpowerAssert.notNull(config, JpowerError.Business, "自定义来源需要填写检索配置");
            config.setUrl(trim(config.getUrl()));
            JpowerAssert.notNull(config.getUrl(), JpowerError.Business, "自定义来源需要填写检索接口地址");
            JpowerAssert.isTrue(config.getUrl().matches("^https?://.+"), JpowerError.Business,
                    "检索接口地址必须以 http:// 或 https:// 开头");
            String method = trimToDefault(config.getMethod(), "POST").toUpperCase();
            JpowerAssert.isTrue("GET".equals(method) || "POST".equals(method), JpowerError.Business,
                    "请求方式只支持 GET 或 POST");
            config.setMethod(method);
            config.setQueryParamName(trimToDefault(config.getQueryParamName(), "query"));
            config.setTitleField(trimToDefault(config.getTitleField(), "title"));
            config.setContentField(trimToDefault(config.getContentField(), "content"));
            config.setScoreField(trimToDefault(config.getScoreField(), "score"));
            if (config.getTimeoutMs() != null) {
                JpowerAssert.isTrue(config.getTimeoutMs() >= 500 && config.getTimeoutMs() <= 10000, JpowerError.Business,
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
        JpowerAssert.notNull(config, JpowerError.Business, "拦截器门控方式必须填写门控规则");
        JpowerAssert.isTrue(Fc.isNotEmpty(config.getKeywords()) || Fc.isNotEmpty(config.getQuestionMarkers()),
                JpowerError.Business, "门控规则至少要有一条领域关键词或疑问词，否则永远不命中");
        String logic = trimToDefault(config.getLogic(), "OR").toUpperCase();
        JpowerAssert.isTrue(List.of("OR", "AND", "KEYWORD_ONLY").contains(logic), JpowerError.Business,
                "门控组合逻辑只支持 OR、AND、KEYWORD_ONLY");
        config.setLogic(logic);
        if (config.getMinLength() != null) {
            JpowerAssert.isTrue(config.getMinLength() >= 1 && config.getMinLength() <= 50, JpowerError.Business,
                    "最短实质长度需在 1-50 之间");
        }
        if (config.getTurnMin() != null) {
            JpowerAssert.isTrue(config.getTurnMin() >= 0, JpowerError.Business, "轮次窗口下界不能为负");
        }
        if (config.getTurnMax() != null) {
            JpowerAssert.isTrue(config.getTurnMax() >= 0, JpowerError.Business, "轮次窗口上界不能为负");
        }
        if (config.getTurnMin() != null && config.getTurnMax() != null) {
            JpowerAssert.isTrue(config.getTurnMin() <= config.getTurnMax(), JpowerError.Business,
                    "轮次窗口下界不能大于上界");
        }
        kb.setTriggerConfig(config);
    }

    @Override
    public KnowledgeTestVO testRetrieve(Long id, KnowledgeTestDTO dto) {
        AgentKnowledgeDO kb = detail(id);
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
