package com.itxinfei.callcenter.aster.dbs.dao.skill;

import com.itxinfei.callcenter.aster.dbs.dao.skill.mapper.CallSeatSkillMapper;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;

/**
 * 坐席技能关系 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallSeatSkillDao extends CallcenterCrudService<CallSeatSkillMapper, CallSeatSkillDO> {

    public List<CallSeatSkillDO> listBySkill(Long skillId) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallSeatSkillDO::getSkillId, skillId)
                .orderBy(CallSeatSkillDO::getLevel, false));
    }

    public List<CallSeatSkillDO> listBySeat(Long seatId) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallSeatSkillDO::getSeatId, seatId));
    }

    /**
     * 清空技能组下的坐席关系
     */
    public boolean removeBySkill(Long skillId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallSeatSkillDO::getSkillId, skillId));
    }

    /**
     * 坐席被删除时清理其技能关系
     */
    public boolean removeBySeat(Long seatId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallSeatSkillDO::getSeatId, seatId));
    }
}
