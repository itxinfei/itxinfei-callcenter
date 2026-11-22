package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.FullBusyTypeEnum;
import com.qidiangk.smart.aster.constants.OverflowTypeEnum;
import com.qidiangk.smart.aster.constants.SkillStrategyEnum;
import com.qidiangk.smart.aster.dbs.dao.seat.CallSeatDao;
import com.qidiangk.smart.aster.dbs.dao.skill.CallSeatSkillDao;
import com.qidiangk.smart.aster.dbs.dao.skill.CallSkillGroupDao;
import com.qidiangk.smart.aster.dbs.dao.skill.mapper.CallSkillGroupMapper;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.dbs.entity.skill.CallSeatSkillDO;
import com.qidiangk.smart.aster.dbs.entity.skill.CallSkillGroupDO;
import com.qidiangk.smart.aster.pojo.vo.skill.SeatSkillAssignVO;
import com.qidiangk.smart.aster.pojo.vo.skill.SeatSkillVO;
import com.qidiangk.smart.aster.pojo.vo.skill.SkillGroupQueryVO;
import com.qidiangk.smart.aster.service.ICallSkillGroupService;
import com.qidiangk.smart.aster.service.support.QueueProvisioner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 技能组服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallSkillGroupServiceImpl extends BaseServiceImpl<CallSkillGroupMapper, CallSkillGroupDO> implements ICallSkillGroupService {

    /**
     * 坐席在该技能组里的技能等级，1 最高。上限只是防脏数据，不影响 Asterisk 侧排序
     */
    private static final int DEFAULT_LEVEL = 1;
    private static final int MIN_LEVEL = 1;
    private static final int MAX_LEVEL = 100;

    private final CallSkillGroupDao callSkillGroupDao;
    private final CallSeatSkillDao callSeatSkillDao;
    private final CallSeatDao callSeatDao;
    private final QueueProvisioner queueProvisioner;

    @Override
    public Pg<CallSkillGroupDO> page(SkillGroupQueryVO query) {
        return callSkillGroupDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSkillGroupDO group) {
        JpowerAssert.notTrue(callSkillGroupDao.existsName(group.getName(), null), JpowerError.Business, "技能组名称已存在");
        if (Fc.isNull(group.getStrategyType())) {
            group.setStrategyType(SkillStrategyEnum.RANDOM);
        }
        if (Fc.isNull(group.getFullBusyType())) {
            group.setFullBusyType(FullBusyTypeEnum.QUEUE);
        }
        if (Fc.isNull(group.getOverflowType())) {
            group.setOverflowType(OverflowTypeEnum.HANGUP);
        }
        if (Fc.isNull(group.getEnabled())) {
            group.setEnabled(Boolean.TRUE);
        }
        if (!Fc.isNotBlank(group.getQueueName())) {
            // 队列名缺省用随机后缀生成，保证与 Asterisk queues.name 一一对应且不撞名
            group.setQueueName("xf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        }
        JpowerAssert.notNull(group.getQueueName(), JpowerError.Business, "队列名不能为空");
        JpowerAssert.isTrue(!Fc.isNotBlank(group.getQueueName()) || group.getQueueName().matches("^[A-Za-z0-9_-]{1,64}$"),
                JpowerError.Business, "队列名只能包含字母、数字、下划线和中划线，最长 64 位");
        boolean saved = save(group);
        if (saved) {
            resync(group.getId());
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGroup(CallSkillGroupDO group) {
        JpowerAssert.notNull(group.getId(), JpowerError.Business, "技能组ID不能为空");
        JpowerAssert.notNull(getById(group.getId()), JpowerError.Business, "技能组不存在");
        JpowerAssert.notTrue(callSkillGroupDao.existsName(group.getName(), group.getId()), JpowerError.Business, "技能组名称已存在");
        JpowerAssert.isTrue(!Fc.isNotBlank(group.getQueueName())
                        || group.getQueueName().matches("^[A-Za-z0-9_-]{1,64}$"),
                JpowerError.Business, "队列名只能包含字母、数字、下划线和中划线，最长 64 位");
        boolean updated = updateById(group);
        if (updated) {
            resync(group.getId());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallSkillGroupDO group = getById(id);
        JpowerAssert.notNull(group, JpowerError.Business, "技能组不存在");
        callSeatSkillDao.removeBySkill(id);
        boolean removed = removeById(id);
        if (removed) {
            queueProvisioner.removeQueue(group.getQueueName());
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallSkillGroupDO group = getById(id);
        JpowerAssert.notNull(group, JpowerError.Business, "技能组不存在");
        group.setEnabled(enabled);
        boolean updated = updateById(group);
        if (updated) {
            resync(id);
        }
        return updated;
    }

    @Override
    public List<CallSkillGroupDO> listEnabled() {
        return callSkillGroupDao.listEnabled();
    }

    @Override
    public List<SeatSkillVO> listSeats(Long groupId) {
        List<CallSeatSkillDO> relations = callSeatSkillDao.listBySkill(groupId);
        if (relations.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> seatIds = relations.stream().map(CallSeatSkillDO::getSeatId).collect(Collectors.toList());
        List<CallSeatDO> seats = callSeatDao.list(Wrappers.getQueryWrapper().in(CallSeatDO::getId, seatIds));
        Map<Long, CallSeatDO> seatMap = seats.stream().collect(Collectors.toMap(CallSeatDO::getId, seat -> seat));
        List<SeatSkillVO> result = new ArrayList<>(relations.size());
        for (CallSeatSkillDO relation : relations) {
            CallSeatDO seat = seatMap.get(relation.getSeatId());
            if (Fc.isNull(seat)) {
                // 坐席已被删除但关系残留，跳过而不报错，后续由清理任务处理
                continue;
            }
            SeatSkillVO vo = new SeatSkillVO();
            vo.setSeatId(seat.getId());
            vo.setSeatNo(seat.getSeatNo());
            vo.setName(seat.getName());
            vo.setExtension(seat.getExtension());
            vo.setLevel(relation.getLevel());
            vo.setStatus(Fc.isNull(seat.getStatus()) ? null : seat.getStatus().getValue());
            vo.setEnabled(relation.getEnabled());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean assignSeats(Long groupId, List<SeatSkillAssignVO> seats) {
        JpowerAssert.notNull(getById(groupId), JpowerError.Business, "技能组不存在");
        callSeatSkillDao.removeBySkill(groupId);
        if (Fc.isNull(seats) || seats.isEmpty()) {
            return Boolean.TRUE;
        }
        Set<Long> assigned = new HashSet<>();
        for (SeatSkillAssignVO item : seats) {
            JpowerAssert.notNull(item, JpowerError.Business, "坐席分配参数不能为空");
            JpowerAssert.notNull(item.getSeatId(), JpowerError.Business, "坐席ID不能为空");
            JpowerAssert.isTrue(assigned.add(item.getSeatId()), JpowerError.Business,
                    "同一个坐席不能重复分配：" + item.getSeatId());
            int level = Fc.isNull(item.getLevel()) ? DEFAULT_LEVEL : item.getLevel();
            JpowerAssert.isTrue(level >= MIN_LEVEL && level <= MAX_LEVEL, JpowerError.Business,
                    "坐席等级需在 " + MIN_LEVEL + "-" + MAX_LEVEL + " 之间：" + item.getSeatId());
            JpowerAssert.notNull(callSeatDao.getById(item.getSeatId()), JpowerError.Business, "坐席不存在：" + item.getSeatId());
            CallSeatSkillDO relation = new CallSeatSkillDO()
                    .setSeatId(item.getSeatId())
                    .setSkillId(groupId)
                    .setLevel(level)
                    .setEnabled(Boolean.TRUE);
            callSeatSkillDao.save(relation);
        }
        resync(groupId);
        return Boolean.TRUE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeSeat(Long groupId, Long seatId) {
        boolean removed = callSeatSkillDao.remove(Wrappers.getQueryWrapper()
                .eq(CallSeatSkillDO::getSkillId, groupId)
                .eq(CallSeatSkillDO::getSeatId, seatId));
        if (removed) {
            resync(groupId);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean syncToAsterisk(Long id) {
        CallSkillGroupDO group = getById(id);
        JpowerAssert.notNull(group, JpowerError.Business, "技能组不存在");
        resync(id);
        return Boolean.TRUE;
    }

    /**
     * 把技能组自身和成员全量重推到 Asterisk。
     * <p>
     * 队列已停用时不建队列，syncQueue 内部会删掉；成员只在队列存在且有分机时写入。
     */
    private void resync(Long groupId) {
        CallSkillGroupDO group = getById(groupId);
        if (Fc.isNull(group)) {
            return;
        }
        queueProvisioner.syncQueue(group);
        if (Boolean.FALSE.equals(group.getEnabled())) {
            return;
        }
        List<CallSeatSkillDO> relations = callSeatSkillDao.listBySkill(groupId);
        if (relations.isEmpty()) {
            queueProvisioner.syncMembers(group.getQueueName(), List.of());
            return;
        }
        List<Long> seatIds = relations.stream().map(CallSeatSkillDO::getSeatId).collect(Collectors.toList());
        List<CallSeatDO> seats = callSeatDao.list(Wrappers.getQueryWrapper().in(CallSeatDO::getId, seatIds));
        Map<Long, CallSeatDO> seatMap = seats.stream().collect(Collectors.toMap(CallSeatDO::getId, seat -> seat));
        List<QueueProvisioner.QueueMemberSpec> members = new ArrayList<>();
        for (CallSeatSkillDO relation : relations) {
            CallSeatDO seat = seatMap.get(relation.getSeatId());
            if (Fc.isNull(seat) || Fc.isBlank(seat.getExtension())) {
                // 没绑分机的坐席进了队列也接不到电话，直接跳过
                continue;
            }
            members.add(new QueueProvisioner.QueueMemberSpec(seat.getExtension(), seat.getName(), relation.getLevel()));
        }
        queueProvisioner.syncMembers(group.getQueueName(), members);
    }
}
