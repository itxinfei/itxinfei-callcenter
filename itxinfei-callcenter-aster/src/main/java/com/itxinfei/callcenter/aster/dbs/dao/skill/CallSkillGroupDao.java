package com.itxinfei.callcenter.aster.dbs.dao.skill;

import com.itxinfei.callcenter.aster.dbs.dao.skill.mapper.CallSkillGroupMapper;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 技能组 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallSkillGroupDao extends CallcenterCrudService<CallSkillGroupMapper, CallSkillGroupDO> {

    public Pg<CallSkillGroupDO> page(SkillGroupQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallSkillGroupDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .like(CallSkillGroupDO::getQueueName, query.getQueueName(), Fc.isNotBlank(query.getQueueName()))
                .eq(CallSkillGroupDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallSkillGroupDO::getCreateTime, false),
                CallSkillGroupDO.class);
    }

    /**
     * 技能组名称是否已存在；名称在租户内唯一，excludeId 用于编辑时排除自身。
     */
    public boolean existsName(String name, Long excludeId, String tenantCode) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallSkillGroupDO::getId, excludeId);
        }
        if (Fc.isNotBlank(tenantCode)) {
            wrapper.eq(CallSkillGroupDO::getTenantCode, tenantCode);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 逻辑队列名是否已存在；queue_name 只在租户内唯一，Asterisk 物理名由
     * PhysicalNameResolver 加租户前缀，跨租户不会撞名。
     */
    public boolean existsQueueName(String queueName, Long excludeId, String tenantCode) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getQueueName, queueName);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallSkillGroupDO::getId, excludeId);
        }
        if (Fc.isNotBlank(tenantCode)) {
            wrapper.eq(CallSkillGroupDO::getTenantCode, tenantCode);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 是否有技能组把排队音或坐席音指向该语音文件
     */
    public boolean existsVoice(Long voiceId) {
        if (voiceId == null) {
            return false;
        }
        return super.exists(Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getQueueVoice, voiceId))
                || super.exists(Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getAgentVoice, voiceId));
    }

    /**
     * 启用中的技能组，用于下拉和路由
     */
    public List<CallSkillGroupDO> listEnabled() {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallSkillGroupDO::getEnabled, Boolean.TRUE)
                .orderBy(CallSkillGroupDO::getName, true));
    }
}
