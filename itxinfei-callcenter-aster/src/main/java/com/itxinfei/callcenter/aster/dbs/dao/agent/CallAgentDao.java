package com.itxinfei.callcenter.aster.dbs.dao.agent;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelVoiceDO;
import com.itxinfei.callcenter.aster.pojo.SelectVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.DialogueAgentListVO;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.aster.dbs.entity.agent.table.AgentDOTableDef.AGENT_DO;
import static com.itxinfei.callcenter.aster.dbs.entity.model.table.ModelDOTableDef.MODEL_DO;
import static com.itxinfei.callcenter.aster.dbs.entity.model.table.ModelVoiceDOTableDef.MODEL_VOICE_DO;

/**
 * 智能体对话机器人 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallAgentDao extends CallcenterCrudService<AgentMapper, AgentDO> implements BaseDaoWrapper<AgentDO> {

    /**
     * 填充创建人姓名
     *
     * @author itxinfei（心飞为你飞）
     * @param vo 智能体列表VO
     **/
    private void build(DialogueAgentListVO vo) {
        if (Fc.notNull(vo)) {
            if (Fc.notNull(vo.getCreateUser())) {
                CoreUserDTO user = UserCache.getById(vo.getCreateUser());
                if (Fc.notNull(user)) {
                    vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
                }
            }
        }
    }

    /**
     * 智能体分页列表（仅核心字段，含创建人姓名填充）
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 分页列表
     **/
    public Pg<DialogueAgentListVO> pageListVO(Map<String, Object> map) {
        Pg<DialogueAgentListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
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
                        .leftJoin(ModelVoiceDO.class).on(AGENT_DO.VOICE.eq(MODEL_VOICE_DO.VOICE_ID).and(MODEL_VOICE_DO.MODEL_ID.eq(AGENT_DO.MODEL_ID)))
                        .orderBy(AgentDO::getCreateTime).desc(), DialogueAgentListVO.class);
        return pageConvert(pg, this::build);
    }

    public List<SelectVO> selectByEnable() {
        return super.listAs(Wrappers.getQueryWrapper()
                        .select(AGENT_DO.ID.as(SelectVO::getId),
                                AGENT_DO.NAME.as(SelectVO::getName))
                .eq(AgentDO::getStatus, YN01Enum.Y.getValue())
                .orderBy(AGENT_DO.CREATE_TIME.desc()), SelectVO.class);
    }
}
