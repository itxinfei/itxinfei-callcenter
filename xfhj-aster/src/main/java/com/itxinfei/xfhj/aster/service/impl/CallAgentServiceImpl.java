package com.itxinfei.xfhj.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.xfhj.aster.dbs.dao.agent.AgentKnowledgeDao;
import com.itxinfei.xfhj.aster.dbs.dao.agent.AgentSkillDao;
import com.itxinfei.xfhj.aster.dbs.dao.agent.mapper.AgentAdminMapper;
import com.itxinfei.xfhj.aster.dbs.dao.agent.mapper.AgentMapper;
import com.itxinfei.xfhj.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.xfhj.aster.dbs.dao.model.ModelVoiceDao;
import com.itxinfei.xfhj.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.xfhj.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.xfhj.aster.dbs.entity.agent.AgentSkillDO;
import com.itxinfei.xfhj.aster.dbs.entity.model.ModelDO;
import com.itxinfei.xfhj.aster.dbs.entity.model.ModelVoiceDO;
import com.itxinfei.xfhj.aster.pojo.vo.agent.AgentDetailVO;
import com.itxinfei.xfhj.aster.pojo.vo.agent.AgentModelOptionVO;
import com.itxinfei.xfhj.aster.pojo.vo.agent.AgentQueryVO;
import com.itxinfei.xfhj.aster.pojo.vo.agent.AgentVoiceOptionVO;
import com.itxinfei.xfhj.aster.pojo.vo.agent.DialogueAgentListVO;
import com.itxinfei.xfhj.aster.service.ICallAgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.xfhj.platform.dbs.page.PaginationContext;
import com.itxinfei.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;

import java.util.List;

import static com.itxinfei.xfhj.aster.dbs.entity.agent.table.AgentDOTableDef.AGENT_DO;
import static com.itxinfei.xfhj.aster.dbs.entity.model.table.ModelDOTableDef.MODEL_DO;
import static com.itxinfei.xfhj.aster.dbs.entity.model.table.ModelVoiceDOTableDef.MODEL_VOICE_DO;

/**
 * 智能体管理服务实现
 * <p>
 * 底座 {@code call_agent} 各字段直接参与实时会话装配，因此这里按运行期真实约束校验：
 * <ul>
 *     <li>模型必须存在，且厂商与模型厂商一致，避免选了模型却用另一家厂商的 Key 调用。</li>
 *     <li>VAD 阈值 [-1,1]、断句静音 [200,6000]、静默引导 [5000,30000]，静默挂机次数依赖静默引导。</li>
 *     <li>编辑使用全字段更新，允许清空描述、开场语、静默挂机等可选项，不能沿用 updateById 的忽略 null 行为。</li>
 * </ul>
 *
 * @author 心飞
 */
@Service
@RequiredArgsConstructor
public class CallAgentServiceImpl extends BaseServiceImpl<AgentMapper, AgentDO>
        implements ICallAgentService {

    private static final int MAX_INSTRUCTIONS_LENGTH = 20000;

    private final CallModelDao callModelDao;
    private final ModelVoiceDao modelVoiceDao;
    private final AgentSkillDao agentSkillDao;
    private final AgentKnowledgeDao agentKnowledgeDao;
    private final AgentAdminMapper agentAdminMapper;

    @Override
    public Pg<DialogueAgentListVO> page(AgentQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                        .select(AGENT_DO.ID.as(DialogueAgentListVO::getId),
                                AGENT_DO.NAME.as(DialogueAgentListVO::getName),
                                AGENT_DO.PROVIDER.as(DialogueAgentListVO::getProvider),
                                AGENT_DO.DESCRIPTION.as(DialogueAgentListVO::getDescription),
                                MODEL_DO.MODEL.as(DialogueAgentListVO::getModel),
                                MODEL_VOICE_DO.NAME.as(DialogueAgentListVO::getVoice),
                                AGENT_DO.STATUS.as(DialogueAgentListVO::getStatus),
                                AGENT_DO.CREATE_TIME.as(DialogueAgentListVO::getCreateTime),
                                AGENT_DO.CREATE_USER.as(DialogueAgentListVO::getCreateUser))
                        .leftJoin(ModelDO.class).on(ModelDO::getId, AgentDO::getModelId)
                        .leftJoin(ModelVoiceDO.class).on(AGENT_DO.VOICE.eq(MODEL_VOICE_DO.VOICE_ID)
                                .and(MODEL_VOICE_DO.MODEL_ID.eq(AGENT_DO.MODEL_ID)))
                        .like(AgentDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(AgentDO::getProvider, query.getProvider(), Fc.isNotBlank(query.getProvider()))
                        .eq(AgentDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()))
                        .orderBy(AgentDO::getCreateTime, false),
                DialogueAgentListVO.class);
    }

    @Override
    public AgentDetailVO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "智能体ID不能为空");
        AgentDO agent = getById(id);
        JpowerAssert.notNull(agent, JpowerError.Business, "智能体不存在");
        AgentDetailVO detail = new AgentDetailVO();
        BeanUtils.copyProperties(agent, detail);
        detail.setSkills(agentSkillDao.list(Wrappers.getQueryWrapper()
                .eq(AgentSkillDO::getAgentId, id)
                .orderBy(AgentSkillDO::getOrderNo, true)));
        detail.setKnowledges(agentKnowledgeDao.list(Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, id)
                .orderBy(AgentKnowledgeDO::getCreateTime, true)));
        return detail;
    }

    @Override
    public List<AgentModelOptionVO> listModels() {
        return callModelDao.list(Wrappers.getQueryWrapper().orderBy(ModelDO::getName, true))
                .stream()
                .map(model -> {
                    AgentModelOptionVO option = new AgentModelOptionVO();
                    option.setId(model.getId());
                    option.setName(model.getName());
                    option.setProvider(model.getProvider());
                    option.setType(model.getType());
                    option.setModel(model.getModel());
                    return option;
                })
                .toList();
    }

    @Override
    public List<AgentVoiceOptionVO> listVoices(Long modelId) {
        var wrapper = Wrappers.getQueryWrapper();
        if (!Fc.isNull(modelId)) {
            wrapper.eq(ModelVoiceDO::getModelId, modelId);
        }
        return modelVoiceDao.list(wrapper.orderBy(ModelVoiceDO::getName, true))
                .stream()
                .map(voice -> {
                    AgentVoiceOptionVO option = new AgentVoiceOptionVO();
                    option.setId(voice.getId());
                    option.setName(voice.getName());
                    option.setVoiceId(voice.getVoiceId());
                    option.setModelId(voice.getModelId());
                    option.setCreateType(voice.getCreateType());
                    return option;
                })
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(AgentDO agent) {
        normalize(agent);
        checkUnique(agent.getName(), null);
        return save(agent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateAgent(AgentDO agent) {
        JpowerAssert.notNull(agent.getId(), JpowerError.Business, "智能体ID不能为空");
        AgentDO old = getById(agent.getId());
        JpowerAssert.notNull(old, JpowerError.Business, "智能体不存在");
        // 必填项缺省时沿用旧值，可选项按提交内容整体覆盖（允许清空）
        if (Fc.isBlank(agent.getName())) {
            agent.setName(old.getName());
        }
        if (Fc.isBlank(agent.getProvider())) {
            agent.setProvider(old.getProvider());
        }
        if (Fc.isNull(agent.getModelId())) {
            agent.setModelId(old.getModelId());
        }
        if (Fc.isNull(agent.getStatus())) {
            agent.setStatus(old.getStatus());
        }
        normalize(agent);
        checkUnique(agent.getName(), agent.getId());
        return updateAllFields(agent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        AgentDO agent = getById(id);
        JpowerAssert.notNull(agent, JpowerError.Business, "智能体不存在");
        agentSkillDao.remove(Wrappers.getQueryWrapper().eq(AgentSkillDO::getAgentId, id));
        agentKnowledgeDao.remove(Wrappers.getQueryWrapper().eq(AgentKnowledgeDO::getAgentId, id));
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, Boolean status) {
        JpowerAssert.notNull(id, JpowerError.Business, "智能体ID不能为空");
        JpowerAssert.notNull(status, JpowerError.Business, "启用状态不能为空");
        AgentDO agent = getById(id);
        JpowerAssert.notNull(agent, JpowerError.Business, "智能体不存在");
        return update(UpdateWrapper.of(AgentDO.class).set(AgentDO::getStatus, status).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentDO::getId, id));
    }

    private boolean updateAllFields(AgentDO agent) {
        String modelParams = (Fc.isNull(agent.getModelParams()) || agent.getModelParams().isEmpty())
                ? null : JSONUtil.toJsonStr(agent.getModelParams());
        return agentAdminMapper.updateAllFields(agent, modelParams) > 0;
    }

    private void normalize(AgentDO agent) {
        agent.setName(StrUtil.trimToNull(agent.getName()));
        JpowerAssert.notNull(agent.getName(), JpowerError.Business, "智能体名称不能为空");
        JpowerAssert.isTrue(agent.getName().length() <= 30, JpowerError.Business, "智能体名称不能超过 30 个字符");

        agent.setProvider(StrUtil.trimToNull(agent.getProvider()));
        JpowerAssert.notNull(agent.getProvider(), JpowerError.Business, "智能体厂商不能为空");
        JpowerAssert.isTrue(agent.getProvider().length() <= 30, JpowerError.Business, "智能体厂商不能超过 30 个字符");

        JpowerAssert.notNull(agent.getModelId(), JpowerError.Business, "请选择智能体模型");
        JpowerAssert.isTrue(agent.getModelId() > 0, JpowerError.Business, "智能体模型不正确");
        ModelDO model = callModelDao.getById(agent.getModelId());
        JpowerAssert.notNull(model, JpowerError.Business, "所选模型不存在，请刷新后重新选择");
        JpowerAssert.isTrue(model.getProvider().equalsIgnoreCase(agent.getProvider()), JpowerError.Business,
                "厂商与所选模型不一致，请重新选择模型");
        agent.setProvider(model.getProvider());

        agent.setDescription(StrUtil.trimToNull(agent.getDescription()));
        JpowerAssert.isTrue(agent.getDescription() == null || agent.getDescription().length() <= 999,
                JpowerError.Business, "智能体描述不能超过 999 个字符");

        agent.setVoice(StrUtil.trimToNull(agent.getVoice()));
        JpowerAssert.isTrue(agent.getVoice() == null || agent.getVoice().length() <= 499,
                JpowerError.Business, "音色值不能超过 499 个字符");

        agent.setGreeting(StrUtil.trimToNull(agent.getGreeting()));
        JpowerAssert.isTrue(agent.getGreeting() == null || agent.getGreeting().length() <= 1999,
                JpowerError.Business, "开场语不能超过 1999 个字符");

        if (Fc.isBlank(agent.getInstructions())) {
            agent.setInstructions(null);
        } else {
            agent.setInstructions(agent.getInstructions().trim());
            JpowerAssert.isTrue(agent.getInstructions().length() <= MAX_INSTRUCTIONS_LENGTH, JpowerError.Business,
                    "系统提示词不能超过 " + MAX_INSTRUCTIONS_LENGTH + " 个字符");
        }

        if (Fc.isNull(agent.getTurnDetectionThreshold())) {
            agent.setTurnDetectionThreshold(0.5D);
        }
        JpowerAssert.isTrue(agent.getTurnDetectionThreshold() >= -1D
                        && agent.getTurnDetectionThreshold() <= 1D, JpowerError.Business,
                "VAD 检测阈值需在 -1 到 1 之间");

        if (Fc.isNull(agent.getSilenceDurationMs())) {
            agent.setSilenceDurationMs(800);
        }
        JpowerAssert.isTrue(agent.getSilenceDurationMs() >= 200 && agent.getSilenceDurationMs() <= 6000,
                JpowerError.Business, "断句静音时长需在 200-6000 毫秒之间");

        if (!Fc.isNull(agent.getIdleTimeoutMs())) {
            JpowerAssert.isTrue(agent.getIdleTimeoutMs() >= 5000 && agent.getIdleTimeoutMs() <= 30000,
                    JpowerError.Business, "静默引导超时需在 5000-30000 毫秒之间");
        }
        if (!Fc.isNull(agent.getIdleHangupCount())) {
            // 0 表示不启用静默挂机（isIdleHangupEnabled 判定 >0），存量数据多为 0，不能按 1-10 卡死编辑
            JpowerAssert.isTrue(agent.getIdleHangupCount() >= 0 && agent.getIdleHangupCount() <= 10,
                    JpowerError.Business, "静默挂机次数需在 0-10 次之间（0 表示不启用）");
            if (agent.getIdleHangupCount() > 0) {
                JpowerAssert.notNull(agent.getIdleTimeoutMs(), JpowerError.Business,
                        "设置静默挂机次数前，请先设置静默引导超时");
            }
        }
        agent.setIdleHangupText(StrUtil.trimToNull(agent.getIdleHangupText()));
        JpowerAssert.isTrue(agent.getIdleHangupText() == null || agent.getIdleHangupText().length() <= 999,
                JpowerError.Business, "静默挂机结束语不能超过 999 个字符");

        if (Fc.isNull(agent.getStatus())) {
            agent.setStatus(Boolean.FALSE);
        }
    }

    private void checkUnique(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(AgentDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(AgentDO::getId, excludeId);
        }
        JpowerAssert.isTrue(getOne(wrapper) == null, JpowerError.Business, "智能体名称已存在");
    }

}
