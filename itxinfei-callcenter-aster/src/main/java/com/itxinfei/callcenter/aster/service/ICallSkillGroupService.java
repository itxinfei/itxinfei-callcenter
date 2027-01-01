package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SeatSkillAssignVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SeatSkillVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 技能组服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallSkillGroupService extends BaseService<CallSkillGroupDO> {

    /**
     * 技能组分页，出参为 {@link SkillGroupVO}（DEC-17：不再裸返实体）。
     */
    Pg<SkillGroupVO> page(SkillGroupQueryVO query);

    boolean create(CallSkillGroupDO group);

    boolean updateGroup(CallSkillGroupDO group);

    /**
     * 删除技能组，同时清理其坐席关系
     */
    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 启用中的技能组列表，出参为 {@link SkillGroupVO}
     */
    List<SkillGroupVO> listEnabled();

    /**
     * 技能组详情，出参为 {@link SkillGroupVO}；不存在时抛业务异常
     */
    SkillGroupVO detail(Long id);

    /**
     * 技能组下的坐席列表
     */
    List<SeatSkillVO> listSeats(Long groupId);

    /**
     * 覆盖式分配坐席：传入的集合即该技能组的最终成员
     */
    boolean assignSeats(Long groupId, List<SeatSkillAssignVO> seats);

    boolean removeSeat(Long groupId, Long seatId);

    /**
     * 手动把技能组与成员重推到 Asterisk（queues / queue_members + AMI reload）
     */
    boolean syncToAsterisk(Long id);
}
