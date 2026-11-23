package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.CallRouteTargetEnum;
import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.dbs.dao.route.CallRouteDao;
import com.qidiangk.smart.aster.dbs.dao.seat.CallSeatDao;
import com.qidiangk.smart.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.qidiangk.smart.aster.dbs.dao.skill.CallSeatSkillDao;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.dbs.entity.skill.CallSeatSkillDO;
import com.qidiangk.smart.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import com.qidiangk.smart.aster.service.ICallSeatService;
import com.qidiangk.smart.aster.service.ICallSkillGroupService;
import com.qidiangk.smart.aster.service.support.ExtensionProvisioner;
import com.qidiangk.smart.aster.service.support.PhysicalNameResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.auth.utils.ShieldUtil;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.tenant.TenantContextHolder;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 人工坐席服务实现
 *
 * @author 心飞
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
    private static final String DEFAULT_TENANT = "000000";

    private final CallSeatDao callSeatDao;
    private final CallSeatSkillDao callSeatSkillDao;
    private final CallRouteDao callRouteDao;
    private final ExtensionProvisioner extensionProvisioner;
    private final PhysicalNameResolver physicalNameResolver;
    private final ICallSkillGroupService callSkillGroupService;

    @Override
    public Pg<CallSeatDO> page(SeatQueryVO query) {
        return callSeatDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSeatDO seat) {
        String tenantCode = resolveTenant(seat.getTenantCode());
        seat.setTenantCode(tenantCode);
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), null, tenantCode), JpowerError.Business,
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
        JpowerAssert.notNull(seat.getId(), JpowerError.Business, "坐席ID不能为空");
        CallSeatDO existing = getById(seat.getId());
        JpowerAssert.notNull(existing, JpowerError.Business, "坐席不存在");
        String tenantCode = resolveTenant(Fc.isBlank(seat.getTenantCode())
                ? existing.getTenantCode() : seat.getTenantCode());
        seat.setTenantCode(tenantCode);
        JpowerAssert.notTrue(callSeatDao.existsSeatNo(seat.getSeatNo(), seat.getId(), tenantCode),
                JpowerError.Business, "工号已存在");
        normalizeAndCheck(seat, seat.getId(), false, tenantCode);
        JpowerAssert.isTrue(Objects.equals(existing.getTenantCode(), tenantCode), JpowerError.Business,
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

    /**
     * 统一处理分机号与并发上限：分机去空格并校验唯一，并发数必须落在 1-10。
     * <p>
     * 编辑时空白分机视为「不修改」而不是「解绑」：updateById 会忽略 null 字段，
     * 想真正解绑需要单独的接口，当前版本不做静默解绑，避免误清已有分机。
     */
    private void normalizeAndCheck(CallSeatDO seat, Long excludeId, boolean create, String tenantCode) {
        if (Fc.isNotBlank(seat.getExtension())) {
            String extension = seat.getExtension().trim();
            JpowerAssert.isTrue(extension.matches("\\d{2,16}"), JpowerError.Business,
                    "分机号只能是 2-16 位数字");
            JpowerAssert.notTrue(callSeatDao.existsExtension(extension, excludeId, tenantCode), JpowerError.Business,
                    "分机号已被本租户其他坐席占用：" + extension);
            seat.setExtension(extension);
            seat.setEndpointId(physicalNameResolver.endpointId(extension, tenantCode));
        } else if (create) {
            seat.setExtension(null);
            seat.setEndpointId(null);
        }
        int maxConcurrent = Fc.isNull(seat.getMaxConcurrent()) ? DEFAULT_MAX_CONCURRENT : seat.getMaxConcurrent();
        JpowerAssert.isTrue(maxConcurrent >= MIN_MAX_CONCURRENT && maxConcurrent <= MAX_MAX_CONCURRENT,
                JpowerError.Business, "最大并发需在 " + MIN_MAX_CONCURRENT + "-" + MAX_MAX_CONCURRENT + " 之间");
        seat.setMaxConcurrent(maxConcurrent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        JpowerAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.SEAT, id), JpowerError.Business,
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, SeatStatusEnum status) {
        JpowerAssert.notNull(status, JpowerError.Business, "状态不能为空");
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        seat.setStatus(status);
        return updateById(seat);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExtensionCredentialVO bindExtension(Long id, String extension) {
        JpowerAssert.notEmpty(extension, JpowerError.Business, "分机号不能为空");
        String normalized = extension.trim();
        JpowerAssert.isTrue(normalized.matches("\\d{2,16}"), JpowerError.Business, "分机号只能是 2-16 位数字");
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        JpowerAssert.notTrue(callSeatDao.existsExtension(normalized, id, seat.getTenantCode()), JpowerError.Business,
                "分机号已被本租户其他坐席占用：" + normalized);

        String oldExtension = seat.getExtension();
        String tenantCode = resolveTenant(seat.getTenantCode());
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
        JpowerAssert.isTrue(updated, JpowerError.Business, "分机绑定失败");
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
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        JpowerAssert.notEmpty(seat.getExtension(), JpowerError.Business, "坐席还没有绑定分机");
        return extensionProvisioner.resetPassword(seat.getExtension(), seat.getTenantCode());
    }

    @Override
    public ExtensionCredentialVO getExtensionCredential(Long id) {
        CallSeatDO seat = getById(id);
        JpowerAssert.notNull(seat, JpowerError.Business, "坐席不存在");
        JpowerAssert.notEmpty(seat.getExtension(), JpowerError.Business, "坐席还没有绑定分机");
        return extensionProvisioner.getCredential(seat.getExtension(), seat.getTenantCode());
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

    private String resolveTenant(String tenantCode) {
        String current = TenantContextHolder.getTenantCode();
        if (Fc.isNotBlank(tenantCode)) {
            String target = tenantCode.trim();
            // 平台超管可以代维指定租户；租户用户只能操作自己租户，防止改请求体越权
            if (!ShieldUtil.isRoot()) {
                JpowerAssert.notEmpty(current, JpowerError.Auth, "当前登录用户缺少租户上下文");
                JpowerAssert.isTrue(Objects.equals(target, current.trim()), JpowerError.Auth,
                        "不能操作其他租户的数据");
            }
            return target;
        }
        return Fc.isBlank(current) ? DEFAULT_TENANT : current.trim();
    }
}
