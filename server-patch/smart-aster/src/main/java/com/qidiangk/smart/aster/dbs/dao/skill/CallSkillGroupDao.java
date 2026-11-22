package com.qidiangk.smart.aster.dbs.dao.skill;

import com.qidiangk.smart.aster.dbs.dao.skill.mapper.CallSkillGroupMapper;
import com.qidiangk.smart.aster.dbs.entity.skill.CallSkillGroupDO;
import com.qidiangk.smart.aster.pojo.vo.skill.SkillGroupQueryVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 技能组 DAO
 *
 * @author 心飞
 */
@Repository
public class CallSkillGroupDao extends JpowerServiceImpl<CallSkillGroupMapper, CallSkillGroupDO> {

    public Pg<CallSkillGroupDO> page(SkillGroupQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallSkillGroupDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .like(CallSkillGroupDO::getQueueName, query.getQueueName(), Fc.isNotBlank(query.getQueueName()))
                .eq(CallSkillGroupDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallSkillGroupDO::getCreateTime, false),
                CallSkillGroupDO.class);
    }

    /**
     * 名称是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallSkillGroupDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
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
