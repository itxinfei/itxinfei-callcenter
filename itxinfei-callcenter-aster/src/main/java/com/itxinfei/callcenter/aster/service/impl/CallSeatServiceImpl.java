package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.config.SipClientProperties;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.ContactsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.ContactsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.QueueMembersDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SipClientProfileVO;
import com.itxinfei.callcenter.aster.service.ICallSeatService;
import com.itxinfei.callcenter.aster.service.ICallSkillGroupService;
import com.itxinfei.callcenter.aster.service.support.ExtensionProvisioner;
import com.itxinfei.callcenter.aster.service.support.PhysicalNameResolver;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import com.itxinfei.callcenter.aster.service.support.SeatStateLogRecorder;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.ONLINE_AGENT;

/**
 * 人工坐席服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallSeatServiceImpl extends BaseServiceImpl<CallSeatMapper, CallSeatDO> implements ICallSeatService {

    /**
     * 最大并发：1 个坐席同一时刻能接的电话数。上限与前端输入框保持一致，防止脏数据
     */
    private static final int DEFAULT_MAX_CONCURRENT = 1;
    private static final int MIN_MAX_CONCURRENT = 1;
    private static final int MAX_MAX_CONCURRENT = 10;

    private final CallSeatDao callSeatDao;
    private final CallSeatSkillDao callSeatSkillDao;
    private final CallRouteDao callRouteDao;
    private final ExtensionProvisioner extensionProvisioner;
    private final PhysicalNameResolver physicalNameResolver;
    private final ICallSkillGroupService callSkillGroupService;
    private final CallSkillGroupDao callSkillGroupDao;
    private final QueueMembersDao queueMembersDao;
    private final ContactsDao contactsDao;
    private final CdrDao cdrDao;
    private final SipClientProperties sipClientProperties;
    private final SeatQueueAvailability seatQueueAvailability;
    private final SeatStateLogRecorder seatStateLogRecorder;
    /**
     * 强制复位要复用它的通道对账与进程内计时标记（busySince / afterCallSince），
     * 不注入的话这两个 Map 在服务层无法同步，复位后坐席会卡在话后处理。
     */
    private final com.itxinfei.callcenter.aster.listener.SeatStatusSyncListener seatStatusSyncListener;

    /**
     * 坐席手动用话机呼出时，OutAgiHandler 从 ONLINE_AGENT 里按端点取"这个坐席选了哪条线路"。
     * 以前只有读没有写，坐席永远落回兜底线路（历史上是外网中继），拨出去必然无应答。
     */
    private final RedissonClient redissonClient;
    private final EndpointsDao endpointsDao;

    /** 强制复位允许的目标状态：离线 / 空闲 / 话后处理（不允许直接置成"通话中"自欺欺人） */
    private static final java.util.Set<SeatStatusEnum> FORCE_RESET_TARGETS =
            java.util.EnumSet.of(SeatStatusEnum.OFFLINE, SeatStatusEnum.IDLE, SeatStatusEnum.AFTER_CALL);

    @Override
    public Pg<SeatVO> page(SeatQueryVO query) {
        Pg<CallSeatDO> page = callSeatDao.page(query);
        applyRegistered(page.getList());
        return Pg.of(page.getTotal(), page.getList().stream().map(this::toVO).toList());
    }

    @Override
    public SeatVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSeatDO seat) {
        String tenantCode = TenantScope.current(seat.getTenantCode());
        seat.setTenantCode(tenantCode);
        CallcenterAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), null, tenantCode), CallcenterError.Business,
                "工号已存在");
        normalizeAndCheck(seat, null, true, tenantCode);
        if (Fc.isNull(seat.getStatus())) {
            seat.setStatus(SeatStatusEnum.OFFLINE);
        }
        if (Fc.isNull(seat.getEnabled())) {
            seat.setEnabled(Boolean.TRUE);
        }

        ExtensionCredentialVO credential = null;
        if (Fc.isNotBlank(seat.getExtension())) {
            credential = extensionProvisioner.provision(seat.getExtension(), seat.getName(), seat.getTenantCode());
        }
        try {
            return save(seat);
        } catch (RuntimeException exception) {
            // 业务表没写成功时把刚开通的分机收回，避免 PBX 上留下无主端点
            if (credential != null && !Boolean.TRUE.equals(credential.getReused())) {
                extensionProvisioner.deprovision(seat.getExtension(), seat.getTenantCode());
            }
            throw exception;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSeat(CallSeatDO seat) {
        CallcenterAssert.notNull(seat.getId(), CallcenterError.Business, "坐席ID不能为空");
        CallSeatDO existing = getById(seat.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "坐席不存在");
        String tenantCode = TenantScope.current(seat.getTenantCode());
        seat.setTenantCode(tenantCode);
        CallcenterAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), seat.getId(), tenantCode),
                CallcenterError.Business, "工号已存在");
        normalizeAndCheck(seat, seat.getId(), false, tenantCode);
        CallcenterAssert.isTrue(Objects.equals(existing.getTenantCode(), tenantCode), CallcenterError.Business,
                "不允许把坐席迁移到其他租户，请新建坐席");

        String newExtension = seat.getExtension();
        String oldExtension = existing.getExtension();
        boolean extensionChanged = Fc.isNotBlank(newExtension) && !newExtension.equals(oldExtension);
        boolean nameChanged = !Objects.equals(seat.getName(), existing.getName());
        boolean enabledChanged = !Objects.equals(seat.getEnabled(), existing.getEnabled());

        // 编辑时留空表示不修改分机，沿用原值和原物理端点，避免 updateById 忽略 null 后出现「界面空了但库里有」
        if (Fc.isBlank(newExtension)) {
            seat.setExtension(oldExtension);
            seat.setEndpointId(Fc.isBlank(oldExtension) ? null
                    : Fc.isBlank(existing.getEndpointId())
                    ? physicalNameResolver.endpointId(oldExtension, tenantCode)
                    : existing.getEndpointId());
        }

        ExtensionCredentialVO credential = null;
        if (extensionChanged) {
            credential = extensionProvisioner.provision(newExtension, seat.getName(), tenantCode);
        }
        boolean updated;
        try {
            updated = updateById(seat);
        } catch (RuntimeException exception) {
            if (credential != null && !Boolean.TRUE.equals(credential.getReused())) {
                extensionProvisioner.deprovision(newExtension, tenantCode);
            }
            throw exception;
        }
        if (updated && extensionChanged && Fc.isNotBlank(oldExtension)) {
            extensionProvisioner.deprovision(oldExtension, tenantCode);
        }
        if (updated && (extensionChanged || nameChanged || enabledChanged)) {
            resyncSeatQueues(seat.getId());
        }
        return updated;
    }

    @Override
    public boolean bindUser(Long id, Long userId) {
        CallcenterAssert.notNull(userId, CallcenterError.Business, "绑定的用户ID不能为空");
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        return callSeatDao.bindUserId(id, userId, seat.getTenantCode());
    }

    @Override
    public boolean unbindUser(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        return callSeatDao.clearUserId(id, seat.getTenantCode());
    }

    /**
     * 统一处理分机号与并发上限：分机去空格并校验唯一，并发数必须落在 1-10。
     * <p>
     * 编辑时空白分机视为「不修改」而不是「解绑」：updateById 会忽略 null 字段，
     * 想真正解绑需要单独的接口，当前版本不做静默解绑，避免误清已有分机。
     */
    private void normalizeAndCheck(CallSeatDO seat, Long excludeId, boolean create, String tenantCode) {
        if (Fc.isNotBlank(seat.getExtension())) {
            String extension = seat.getExtension().trim();
            CallcenterAssert.isTrue(NumberRules.isExtension(extension), CallcenterError.Business,
                    "分机号只能是 2-16 位数字");
            CallcenterAssert.notTrue(callSeatDao.existsExtension(extension, excludeId, tenantCode), CallcenterError.Business,
                    "分机号已被本租户其他坐席占用：" + extension);
            seat.setExtension(extension);
            seat.setEndpointId(physicalNameResolver.endpointId(extension, tenantCode));
        } else if (create) {
            seat.setExtension(null);
            seat.setEndpointId(null);
        }
        int maxConcurrent = Fc.isNull(seat.getMaxConcurrent()) ? DEFAULT_MAX_CONCURRENT : seat.getMaxConcurrent();
        CallcenterAssert.isTrue(maxConcurrent >= MIN_MAX_CONCURRENT && maxConcurrent <= MAX_MAX_CONCURRENT,
                CallcenterError.Business, "最大并发需在 " + MIN_MAX_CONCURRENT + "-" + MAX_MAX_CONCURRENT + " 之间");
        seat.setMaxConcurrent(maxConcurrent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.SEAT, id), CallcenterError.Business,
                "坐席仍被路由引用，请先调整路由目标");
        List<Long> groupIds = groupIdsOfSeat(id);
        callSeatSkillDao.removeBySeat(id);
        boolean removed = removeById(id);
        if (removed && Fc.isNotBlank(seat.getExtension())) {
            extensionProvisioner.deprovision(seat.getExtension(), seat.getTenantCode());
        }
        if (removed) {
            groupIds.forEach(callSkillGroupService::syncToAsterisk);
        }
        return removed;
    }

    /**
     * 状态变更统一出口：更新实体 + 记一段状态流水（工时报表的数据源）。
     * 埋点失败由 recorder 自己兜底，不回滚主流程。
     */
    private boolean applyStatus(CallSeatDO seat, SeatStatusEnum target) {
        Integer from = seat.getStatus() == null ? null : seat.getStatus().getValue();
        seat.setStatus(target);
        boolean updated = updateById(seat);
        if (updated) {
            seatStateLogRecorder.record(seat, from);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, SeatStatusEnum status) {
        CallcenterAssert.notNull(status, CallcenterError.Business, "状态不能为空");
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        // 通话中的状态由 AMI 事件驱动（桥接置通话中、挂机置话后处理），手动改会跟真实通话状态打架
        CallcenterAssert.notTrue(seat.getStatus() == SeatStatusEnum.BUSY, CallcenterError.Business,
                "坐席正在通话中，不能手动改状态，请等通话结束后再操作");
        boolean updated = applyStatus(seat, status);
        if (updated) {
            // 小休/离线等状态要同步到队列暂停标记，否则客户还会被派到不接单的坐席
            seatQueueAvailability.sync(seat);
        }
        return updated;
    }

    /**
     * 强制复位：仅用于"坐席卡在通话中、实际已无通话"的场景（CC-P2-02）。
     *
     * <p>为什么不能复用 {@link #changeStatus}：那里对 BUSY 一律拒绝，卡死时管理员没有任何出口；
     * 但也不能无条件放行——快照能拿到且该分机仍有 Up 通道时必须拒绝，否则会把真实通话强行置没。
     * AMI 拿不到快照时不阻拦（这正是要放掉卡死坐席的场景），由后续扫描/兜底继续兜。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean forceReset(Long id, SeatStatusEnum target) {
        CallcenterAssert.notNull(target, CallcenterError.Business, "目标状态不能为空");
        CallcenterAssert.isTrue(FORCE_RESET_TARGETS.contains(target), CallcenterError.Business,
                "强制复位只能到离线 / 空闲 / 话后处理，当前目标状态不合法");
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.isTrue(seat.getStatus() == SeatStatusEnum.BUSY, CallcenterError.Business,
                "坐席当前不是「通话中」，不需要强制复位");
        CallcenterAssert.notTrue(seatStatusSyncListener.endpointTalkingNow(seat.getEndpointId()), CallcenterError.Business,
                "坐席在 Asterisk 仍有进行中的通话通道，不允许强制复位；请先在话机或工作台挂断");
        boolean updated = applyStatus(seat, target);
        if (updated) {
            seatStatusSyncListener.onForceReset(seat, target);
            // 复位后必须同步队列可用性：转离线/话后处理要停派单，回空闲要重新开派单
            seatQueueAvailability.sync(seat);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExtensionCredentialVO bindExtension(Long id, String extension) {
        CallcenterAssert.notEmpty(extension, CallcenterError.Business, "分机号不能为空");
        String normalized = extension.trim();
        CallcenterAssert.isTrue(NumberRules.isExtension(normalized), CallcenterError.Business, "分机号只能是 2-16 位数字");
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notTrue(callSeatDao.existsExtension(normalized, id, seat.getTenantCode()), CallcenterError.Business,
                "分机号已被本租户其他坐席占用：" + normalized);

        String oldExtension = seat.getExtension();
        String tenantCode = TenantScope.current();
        ExtensionCredentialVO credential = extensionProvisioner.provision(normalized, seat.getName(), tenantCode);
        seat.setExtension(normalized);
        seat.setEndpointId(credential.getEndpointId());
        boolean updated;
        try {
            updated = updateById(seat);
        } catch (RuntimeException exception) {
            if (!Boolean.TRUE.equals(credential.getReused())) {
                extensionProvisioner.deprovision(normalized, tenantCode);
            }
            throw exception;
        }
        CallcenterAssert.isTrue(updated, CallcenterError.Business, "分机绑定失败");
        if (!normalized.equals(oldExtension) && Fc.isNotBlank(oldExtension)) {
            extensionProvisioner.deprovision(oldExtension, tenantCode);
        }
        if (!normalized.equals(oldExtension)) {
            resyncSeatQueues(id);
        }
        return credential;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExtensionCredentialVO resetExtensionPassword(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notEmpty(seat.getExtension(), CallcenterError.Business, "坐席还没有绑定分机");
        return extensionProvisioner.resetPassword(seat.getExtension(), seat.getTenantCode());
    }

    @Override
    public ExtensionCredentialVO getExtensionCredential(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notEmpty(seat.getExtension(), CallcenterError.Business, "坐席还没有绑定分机");
        return extensionProvisioner.getCredential(seat.getExtension(), seat.getTenantCode());
    }

    @Override
    public SipClientProfileVO getSipClientProfile(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notEmpty(seat.getExtension(), CallcenterError.Business, "坐席还没有绑定分机");

        ExtensionCredentialVO udp = extensionProvisioner.getCredential(seat.getExtension(), seat.getTenantCode());
        SipClientProfileVO profile = new SipClientProfileVO();
        profile.setSeatId(seat.getId());
        profile.setSeatNo(seat.getSeatNo());
        profile.setSeatName(seat.getName());
        profile.setExtension(udp.getExtension());
        profile.setEndpointId(udp.getEndpointId());
        profile.setUsername(udp.getUsername());
        profile.setPassword(udp.getPassword());
        profile.setContext(udp.getContext());
        profile.setSipHost(sipClientProperties.getHost());
        profile.setSipPort(sipClientProperties.getUdpPort());
        profile.setSipTransport(udp.getTransport());
        profile.setDomain(sipClientProperties.resolveDomain());
        profile.setWsUrl(sipClientProperties.resolveWsUrl());
        profile.setWssUrl(sipClientProperties.resolveWssUrl());
        profile.setWebrtcEnabled(sipClientProperties.getWebrtcEnabled());
        profile.setIceServers(sipClientProperties.getIceServers());

        if (Boolean.TRUE.equals(sipClientProperties.getWebrtcEnabled())) {
            ExtensionCredentialVO web = extensionProvisioner.provisionWeb(
                    seat.getExtension(), seat.getName(), seat.getTenantCode());
            profile.setWebEndpointId(web.getEndpointId());
            profile.setWebUsername(web.getUsername());
            profile.setWebPassword(web.getPassword());
            profile.setWebTransport(web.getTransport());
        }
        return profile;
    }

    /**
     * 坐席分机或显示名变化后，重推其所在技能组的队列成员。
     * 不重推的话话机换了分机，Asterisk 队列仍会把电话打到旧分机。
     */
    private void resyncSeatQueues(Long seatId) {
        groupIdsOfSeat(seatId).forEach(callSkillGroupService::syncToAsterisk);
    }

    private List<Long> groupIdsOfSeat(Long seatId) {
        return callSeatSkillDao.listBySeat(seatId).stream()
                .map(CallSeatSkillDO::getSkillId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public SeatWorkbenchVO board() {
        List<CallSeatDO> seats = callSeatDao.list(Wrappers.getQueryWrapper()
                .orderBy(CallSeatDO::getStatus, true)
                .orderBy(CallSeatDO::getSeatNo, true));

        List<CallSeatSkillDO> seatSkills = callSeatSkillDao.list(Wrappers.getQueryWrapper());
        List<CallSkillGroupDO> groups = callSkillGroupDao.list(Wrappers.getQueryWrapper());
        Map<Long, String> groupNameById = groups.stream()
                .filter(g -> g.getId() != null)
                .collect(Collectors.toMap(CallSkillGroupDO::getId,
                        g -> Fc.isBlank(g.getName()) ? g.getQueueName() : g.getName(), (a, b) -> a));
        Map<Long, List<String>> queuesBySeat = new HashMap<>();
        for (CallSeatSkillDO relation : seatSkills) {
            if (relation.getSeatId() == null || relation.getSkillId() == null) {
                continue;
            }
            String queue = groupNameById.get(relation.getSkillId());
            if (queue != null) {
                queuesBySeat.computeIfAbsent(relation.getSeatId(), k -> new ArrayList<>()).add(queue);
            }
        }

        Map<String, Map<String, Object>> todayByExtension = todaySeatStats();
        Map<String, ContactsDO> registrations = activeContacts(seats.stream()
                .map(CallSeatDO::getEndpointId)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet()));
        SeatWorkbenchVO result = new SeatWorkbenchVO();
        SeatWorkbenchVO.Summary summary = result.getSummary();
        summary.setTotal(seats.size());
        for (CallSeatDO seat : seats) {
            SeatWorkbenchVO.SeatRow row = new SeatWorkbenchVO.SeatRow();
            row.setId(seat.getId());
            row.setSeatNo(seat.getSeatNo());
            row.setName(seat.getName());
            row.setExtension(seat.getExtension());
            row.setUserId(seat.getUserId());
            row.setStatus(seat.getStatus() == null ? 0 : seat.getStatus().getValue());
            row.setStatusName(seat.getStatus() == null ? "离线" : seat.getStatus().getName());
            ContactsDO registration = Fc.isBlank(seat.getEndpointId()) ? null : registrations.get(seat.getEndpointId());
            row.setRegistered(registration != null);
            row.setRegisterUserAgent(registration == null ? null : registration.getUserAgent());
            if (registration != null) {
                summary.setDevicesOnline(summary.getDevicesOnline() + 1);
            }
            row.setQueues(queuesBySeat.getOrDefault(seat.getId(), new ArrayList<>()));
            applyTodayStats(row, seat.getExtension(), todayByExtension);
            switch (row.getStatus()) {
                case 1 -> summary.setIdle(summary.getIdle() + 1);
                case 2 -> summary.setBusy(summary.getBusy() + 1);
                case 3 -> summary.setRest(summary.getRest() + 1);
                case 4 -> summary.setAfterCall(summary.getAfterCall() + 1);
                default -> { }
            }
            if (row.getStatus() != 0) {
                summary.setOnline(summary.getOnline() + 1);
            }
            result.getSeats().add(row);
        }

        List<QueueMembersDO> members = queueMembersDao.list(Wrappers.getQueryWrapper());
        Map<String, List<QueueMembersDO>> membersByQueue = members.stream()
                .filter(m -> m.getQueueName() != null)
                .collect(Collectors.groupingBy(QueueMembersDO::getQueueName));
        for (CallSkillGroupDO group : groups) {
            String physical = physicalNameResolver.queueName(group.getQueueName(), group.getTenantCode());
            SeatWorkbenchVO.QueueRow row = new SeatWorkbenchVO.QueueRow();
            row.setSkillId(group.getId());
            row.setQueueName(physical);
            row.setShowName(Fc.isBlank(group.getName()) ? group.getQueueName() : group.getName());
            List<QueueMembersDO> queueMemberList = membersByQueue.getOrDefault(physical, new ArrayList<>());
            row.setMembers(queueMemberList.size());
            int paused = (int) queueMemberList.stream()
                    .filter(m -> Boolean.TRUE.equals(m.getPaused())).count();
            row.setPaused(paused);
            row.setAvailable(queueMemberList.size() - paused);
            result.getQueues().add(row);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkIn(Long id) {
        return checkIn(id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkIn(Long id, String lineId) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.isTrue(Boolean.TRUE.equals(seat.getEnabled()), CallcenterError.Business, "坐席已停用，不能签入");
        CallcenterAssert.notEmpty(seat.getExtension(), CallcenterError.Business, "坐席还没有绑定分机，不能签入");
        CallcenterAssert.isTrue(seat.getStatus() == null || seat.getStatus() == SeatStatusEnum.OFFLINE,
                CallcenterError.Business, "坐席当前状态为「" + statusName(seat) + "」，无需重复签入");
        if (Fc.isNotBlank(lineId)) {
            CallcenterAssert.isTrue(endpointsDao.getById(lineId) != null, CallcenterError.Business,
                    "选中的外呼线路不存在：" + lineId);
        }
        boolean updated = applyStatus(seat, SeatStatusEnum.IDLE);
        if (updated) {
            // 签入即恢复队列派单
            seatQueueAvailability.sync(seat);
            bindOnlineLine(seat, lineId);
        }
        return updated;
    }

    /**
     * 记住坐席这次签入选的外呼线路；没选就清掉，外呼时走系统兜底线路。
     */
    private void bindOnlineLine(CallSeatDO seat, String lineId) {
        String attend = Fc.isNotBlank(seat.getEndpointId()) ? seat.getEndpointId() : seat.getExtension();
        if (Fc.isBlank(attend)) {
            return;
        }
        if (Fc.isBlank(lineId)) {
            redissonClient.getMap(ONLINE_AGENT).remove(attend);
            return;
        }
        redissonClient.getMap(ONLINE_AGENT).put(attend, lineId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkOut(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.isTrue(seat.getStatus() != SeatStatusEnum.BUSY, CallcenterError.Business,
                "坐席正在通话中，不能签出，请先结束通话");
        boolean updated = applyStatus(seat, SeatStatusEnum.OFFLINE);
        if (updated) {
            // 签出必须暂停队列派单：话机可能还注册着，Asterisk 光看 device state 分不出人已经下班
            seatQueueAvailability.sync(seat);
            bindOnlineLine(seat, null);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resume(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.isTrue(seat.getStatus() == SeatStatusEnum.REST || seat.getStatus() == SeatStatusEnum.AFTER_CALL,
                CallcenterError.Business, "只有小休或话后处理状态可以恢复空闲，当前状态为「" + statusName(seat) + "」");
        boolean updated = applyStatus(seat, SeatStatusEnum.IDLE);
        if (updated) {
            // 恢复空闲，重新可接队列来电
            seatQueueAvailability.sync(seat);
        }
        return updated;
    }

    private CallSeatDO loadById(Long id) {
        CallSeatDO seat = getById(id);
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        return seat;
    }

    private SeatVO toVO(CallSeatDO seat) {
        SeatVO vo = new SeatVO();
        BeanUtils.copyProperties(seat, vo);
        return vo;
    }

    /**
     * 给列表补设备注册状态。只读展示，不回写坐席状态，
     * 避免把"签入状态"与"设备是否在线"混成一个字段。
     */
    private void applyRegistered(List<CallSeatDO> seats) {
        if (seats == null || seats.isEmpty()) {
            return;
        }
        Map<String, ContactsDO> registrations = activeContacts(seats.stream()
                .map(CallSeatDO::getEndpointId)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet()));
        for (CallSeatDO seat : seats) {
            seat.setRegistered(Fc.isNotBlank(seat.getEndpointId())
                    && registrations.containsKey(seat.getEndpointId()));
        }
    }

    /**
     * 查 ps_contacts 里仍在有效期内的注册记录，key 为 endpoint。
     * 只认 expiration_time 大于当前时间的行：过期行还留在表里，但设备实际已经掉线。
     */
    private Map<String, ContactsDO> activeContacts(Collection<String> endpointIds) {
        if (endpointIds == null || endpointIds.isEmpty()) {
            return new HashMap<>();
        }
        long nowSeconds = System.currentTimeMillis() / 1000;
        return contactsDao.list(Wrappers.getQueryWrapper()
                        .in(ContactsDO::getEndpoint, endpointIds)
                        .gt(ContactsDO::getExpirationTime, nowSeconds))
                .stream()
                .filter(contact -> Fc.isNotBlank(contact.getEndpoint()))
                .collect(Collectors.toMap(ContactsDO::getEndpoint, contact -> contact, (a, b) -> a));
    }

    /** 今日各分机的通话量，key 为分机号；按坐席报表口径聚合，避免前端再算一遍 */
    private Map<String, Map<String, Object>> todaySeatStats() {
        Date start = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date end = Date.from(LocalDateTime.of(LocalDate.now(), LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant());
        return cdrDao.seatReport(start, end, 200).stream()
                .filter(row -> row.get("dim_key") != null)
                .collect(Collectors.toMap(row -> String.valueOf(row.get("dim_key")), row -> row, (a, b) -> a));
    }

    private void applyTodayStats(SeatWorkbenchVO.SeatRow row, String extension,
                                Map<String, Map<String, Object>> todayByExtension) {
        if (Fc.isBlank(extension)) {
            return;
        }
        Map<String, Object> stats = todayByExtension.get(extension.trim());
        if (stats == null) {
            return;
        }
        row.setTodayCalls(toLong(stats.get("total")));
        row.setTodayAnswered(toLong(stats.get("answered")));
        row.setTodayTalkSeconds(toLong(stats.get("talk_seconds")));
        row.setTodayAnswerRate(row.getTodayCalls() == 0 ? 0D
                : BigDecimal.valueOf(row.getTodayAnswered() * 100D / row.getTodayCalls())
                .setScale(2, RoundingMode.HALF_UP).doubleValue());
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private String statusName(CallSeatDO seat) {
        return seat.getStatus() == null ? "离线" : seat.getStatus().getName();
    }
}
