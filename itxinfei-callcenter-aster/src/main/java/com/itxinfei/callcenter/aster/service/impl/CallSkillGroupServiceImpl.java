package com.itxinfei.callcenter.aster.service.impl;

import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillStrategyEnum;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.mapper.CallSkillGroupMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SeatSkillAssignVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SeatSkillVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillGroupVO;
import com.itxinfei.callcenter.aster.service.ICallSkillGroupService;
import com.itxinfei.callcenter.aster.service.support.PhysicalNameResolver;
import com.itxinfei.callcenter.aster.service.support.QueueProvisioner;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 技能组服务实现
 *
 * @author itxinfei（心飞为你飞）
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
    private static final int DEFAULT_TIME_OUT = 60;
    private static final int MIN_TIME_OUT = 5;
    private static final int MAX_TIME_OUT = 600;
    private static final int DEFAULT_QUEUE_LENGTH = 50;
    private static final int MIN_QUEUE_LENGTH = 1;
    private static final int MAX_QUEUE_LENGTH = 1000;
    /**
     * 队列名要与 Asterisk queues.name 对齐，只允许字母、数字、下划线、中划线，最长 64 位
     */
    private static final Pattern QUEUE_NAME = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    /**
     * 允许的等待音乐类，与 PBX {@code musiconhold.conf} 里已启用的段一一对应。
     * 前端只给两档选择，这里再拦一次：接口可绕过页面直传，脏值落库后 Asterisk 只会静默回落默认音乐。
     */
    private static final Set<String> ALLOWED_MOH_CLASSES = Set.of("default", "httpMusic");

    private final CallSkillGroupDao callSkillGroupDao;
    private final CallSeatSkillDao callSeatSkillDao;
    private final CallSeatDao callSeatDao;
    private final CallRouteDao callRouteDao;
    private final QueueProvisioner queueProvisioner;
    private final PhysicalNameResolver physicalNameResolver;
    private final SeatQueueAvailability seatQueueAvailability;

    @Override
    public Pg<SkillGroupVO> page(SkillGroupQueryVO query) {
        Pg<CallSkillGroupDO> source = callSkillGroupDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSkillGroupDO group) {
        group.setName(Fc.isBlank(group.getName()) ? null : group.getName().trim());
        CallcenterAssert.notNull(group.getName(), CallcenterError.Business, "技能组名称不能为空");
        String tenantCode = TenantScope.current(group.getTenantCode());
        group.setTenantCode(tenantCode);
        CallcenterAssert.notTrue(callSkillGroupDao.existsName(group.getName(), null, tenantCode), CallcenterError.Business, "技能组名称已存在");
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
        if (Fc.isNull(group.getTimeOut())) {
            group.setTimeOut(DEFAULT_TIME_OUT);
        }
        if (Fc.isNull(group.getQueueLength())) {
            group.setQueueLength(DEFAULT_QUEUE_LENGTH);
        }
        validateQueueOptions(group);
        if (Fc.isBlank(group.getQueueName())) {
            // 队列名缺省用随机后缀生成，保证与 Asterisk queues.name 一一对应且不撞名
            group.setQueueName(generateQueueName());
        } else {
            group.setQueueName(group.getQueueName().trim());
        }
        validateQueueName(group.getQueueName());
        CallcenterAssert.notTrue(callSkillGroupDao.existsQueueName(group.getQueueName(), null, tenantCode), CallcenterError.Business,
                "队列名已被本租户其他技能组占用");
        boolean saved = save(group);
        if (saved) {
            resync(group.getId());
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGroup(CallSkillGroupDO group) {
        CallcenterAssert.notNull(group.getId(), CallcenterError.Business, "技能组ID不能为空");
        CallSkillGroupDO existing = getById(group.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "技能组不存在");
        String tenantCode = TenantScope.current(existing.getTenantCode());
        if (Fc.isNotBlank(group.getTenantCode()) && !Objects.equals(group.getTenantCode().trim(), tenantCode)) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "技能组所属租户不可修改");
        }
        group.setTenantCode(tenantCode);
        group.setName(Fc.isBlank(group.getName()) ? existing.getName() : group.getName().trim());
        CallcenterAssert.notTrue(callSkillGroupDao.existsName(group.getName(), group.getId(), tenantCode), CallcenterError.Business, "技能组名称已存在");
        String oldQueueName = existing.getQueueName();
        if (Fc.isBlank(group.getQueueName())) {
            // 编辑时留空不修改队列名；历史空队列名补一个，避免拼接空值后 NPE
            group.setQueueName(Fc.isBlank(oldQueueName) ? generateQueueName() : oldQueueName);
        } else {
            group.setQueueName(group.getQueueName().trim());
        }
        validateQueueName(group.getQueueName());
        CallcenterAssert.notTrue(callSkillGroupDao.existsQueueName(group.getQueueName(), group.getId(), tenantCode), CallcenterError.Business,
                "队列名已被本租户其他技能组占用");
        validateQueueOptions(group);
        boolean updated = updateById(group);
        if (updated) {
            // updateById 默认忽略 null：声音类与备注属于"允许清空"的配置项，
            // 这里显式写入（含 NULL），否则前端取消选择后旧值会一直生效
            update(UpdateWrapper.of(CallSkillGroupDO.class)
                            .set(CallSkillGroupDO::getMusiconhold, group.getMusiconhold())
                            .set(CallSkillGroupDO::getQueueVoice, group.getQueueVoice())
                            .set(CallSkillGroupDO::getAgentVoice, group.getAgentVoice())
                            .set(CallSkillGroupDO::getOverflowValue, group.getOverflowValue())
                            .set(CallSkillGroupDO::getDescription, group.getDescription())
                            .toEntity(),
                    Wrappers.getQueryWrapper().eq(CallSkillGroupDO::getId, group.getId()));
            if (!group.getQueueName().equals(oldQueueName) && Fc.isNotBlank(oldQueueName)) {
                queueProvisioner.removeQueue(oldQueueName, tenantCode);
            }
            resync(group.getId());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallSkillGroupDO group = getById(id);
        CallcenterAssert.notNull(group, CallcenterError.Business, "技能组不存在");
        CallcenterAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.SKILL_GROUP, id), CallcenterError.Business,
                "技能组仍被路由引用，请先调整路由目标");
        callSeatSkillDao.removeBySkill(id);
        boolean removed = removeById(id);
        if (removed) {
            queueProvisioner.removeQueue(group.getQueueName(), group.getTenantCode());
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallSkillGroupDO group = getById(id);
        CallcenterAssert.notNull(group, CallcenterError.Business, "技能组不存在");
        group.setEnabled(enabled);
        boolean updated = updateById(group);
        if (updated) {
            resync(id);
        }
        return updated;
    }

    @Override
    public List<SkillGroupVO> listEnabled() {
        return callSkillGroupDao.listEnabled().stream().map(this::toVO).toList();
    }

    @Override
    public SkillGroupVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    public List<SeatSkillVO> listSeats(Long groupId) {
        CallSkillGroupDO group = getById(groupId);
        if (Fc.isNull(group)) {
            return new ArrayList<>();
        }
        List<CallSeatSkillDO> relations = callSeatSkillDao.listBySkill(groupId);
        if (relations.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> seatIds = relations.stream().map(CallSeatSkillDO::getSeatId).collect(Collectors.toList());
        List<CallSeatDO> seats = callSeatDao.list(Wrappers.getQueryWrapper()
                .in(CallSeatDO::getId, seatIds)
                .eq(CallSeatDO::getTenantCode, group.getTenantCode()));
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
        CallSkillGroupDO group = getById(groupId);
        CallcenterAssert.notNull(group, CallcenterError.Business, "技能组不存在");
        String tenantCode = TenantScope.current(group.getTenantCode());
        callSeatSkillDao.removeBySkill(groupId);
        if (Fc.isNull(seats) || seats.isEmpty()) {
            // 清空成员也要重推队列，否则 Asterisk 里还会保留旧成员
            resync(groupId);
            return Boolean.TRUE;
        }
        Set<Long> assigned = new HashSet<>();
        for (SeatSkillAssignVO item : seats) {
            CallcenterAssert.notNull(item, CallcenterError.Business, "坐席分配参数不能为空");
            CallcenterAssert.notNull(item.getSeatId(), CallcenterError.Business, "坐席ID不能为空");
            CallcenterAssert.isTrue(assigned.add(item.getSeatId()), CallcenterError.Business,
                    "同一个坐席不能重复分配：" + item.getSeatId());
            int level = Fc.isNull(item.getLevel()) ? DEFAULT_LEVEL : item.getLevel();
            CallcenterAssert.isTrue(level >= MIN_LEVEL && level <= MAX_LEVEL, CallcenterError.Business,
                    "坐席等级需在 " + MIN_LEVEL + "-" + MAX_LEVEL + " 之间：" + item.getSeatId());
            CallSeatDO seat = callSeatDao.getById(item.getSeatId());
            CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在：" + item.getSeatId());
            CallcenterAssert.isTrue(Objects.equals(seat.getTenantCode(), tenantCode), CallcenterError.Business,
                    "不能把其他租户的坐席分配到本技能组：" + item.getSeatId());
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
        CallcenterAssert.notNull(group, CallcenterError.Business, "技能组不存在");
        resync(id);
        return Boolean.TRUE;
    }

    private String generateQueueName() {
        return "xf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private void validateQueueName(String queueName) {
        CallcenterAssert.isTrue(queueName != null && QUEUE_NAME.matcher(queueName).matches(), CallcenterError.Business,
                "队列名只能包含字母、数字、下划线和中划线，最长 64 位");
    }

    private void validateQueueOptions(CallSkillGroupDO group) {
        if (!Fc.isNull(group.getTimeOut())) {
            CallcenterAssert.isTrue(group.getTimeOut() >= MIN_TIME_OUT && group.getTimeOut() <= MAX_TIME_OUT,
                    CallcenterError.Business, "成员振铃超时需在 " + MIN_TIME_OUT + "-" + MAX_TIME_OUT + " 秒之间");
        }
        if (!Fc.isNull(group.getQueueLength())) {
            CallcenterAssert.isTrue(group.getQueueLength() >= MIN_QUEUE_LENGTH && group.getQueueLength() <= MAX_QUEUE_LENGTH,
                    CallcenterError.Business, "最大排队数需在 " + MIN_QUEUE_LENGTH + "-" + MAX_QUEUE_LENGTH + " 之间");
        }
        validateMusiconhold(group.getMusiconhold());
    }

    /**
     * 等待音乐类白名单校验：只允许 {@code default} 与 {@code httpMusic}（对应 musiconhold.conf 已启用的段）。
     * 空值表示未配置，下发时回落 {@code httpMusic}。包内可见便于单测直接覆盖。
     */
    static void validateMusiconhold(String musiconhold) {
        if (Fc.isNotBlank(musiconhold)) {
            CallcenterAssert.isTrue(ALLOWED_MOH_CLASSES.contains(musiconhold.trim()), CallcenterError.Business,
                    "等待音乐只能是 default 或 httpMusic");
        }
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
        String physicalQueueName = queueProvisioner.queueName(group);
        queueProvisioner.syncQueue(group);
        if (Boolean.FALSE.equals(group.getEnabled())) {
            return;
        }
        List<CallSeatSkillDO> relations = callSeatSkillDao.listBySkill(groupId);
        if (relations.isEmpty()) {
            queueProvisioner.syncMembers(physicalQueueName, List.of());
            return;
        }
        List<Long> seatIds = relations.stream().map(CallSeatSkillDO::getSeatId).collect(Collectors.toList());
        List<CallSeatDO> seats = callSeatDao.list(Wrappers.getQueryWrapper()
                .in(CallSeatDO::getId, seatIds)
                .eq(CallSeatDO::getTenantCode, group.getTenantCode()));
        Map<Long, CallSeatDO> seatMap = seats.stream().collect(Collectors.toMap(CallSeatDO::getId, seat -> seat));
        List<QueueProvisioner.QueueMemberSpec> members = new ArrayList<>();
        for (CallSeatSkillDO relation : relations) {
            CallSeatDO seat = seatMap.get(relation.getSeatId());
            if (Fc.isNull(seat) || !Objects.equals(seat.getTenantCode(), group.getTenantCode())
                    || Fc.isBlank(seat.getExtension()) || Boolean.FALSE.equals(seat.getEnabled())) {
                // 跨租户、停用或没绑分机的坐席进队列也接不到电话，直接跳过
                continue;
            }
            String endpointId = seatQueueAvailability.endpointId(seat);
            if (Fc.isBlank(endpointId)) {
                continue;
            }
            // 非空闲的坐席（离线/小休/话后处理）进队列先暂停，否则重推一次队列就把没签入的人变回可派单
            members.add(new QueueProvisioner.QueueMemberSpec(endpointId, seat.getName(), relation.getLevel(),
                    !seatQueueAvailability.acceptable(seat.getStatus())));
        }
        queueProvisioner.syncMembers(physicalQueueName, members);
    }

    private CallSkillGroupDO loadById(Long id) {
        CallSkillGroupDO group = getById(id);
        CallcenterAssert.notNull(group, CallcenterError.Business, "技能组不存在");
        return group;
    }

    /**
     * DEC-17：对外只给 VO，基类内部字段不再出现在响应里。
     */
    private SkillGroupVO toVO(CallSkillGroupDO group) {
        SkillGroupVO vo = new SkillGroupVO();
        BeanUtils.copyProperties(group, vo);
        return vo;
    }

}
