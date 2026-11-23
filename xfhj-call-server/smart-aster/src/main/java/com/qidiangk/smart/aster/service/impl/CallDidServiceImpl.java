package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.CallRouteDirectionEnum;
import com.qidiangk.smart.aster.dbs.dao.number.CallDidDao;
import com.qidiangk.smart.aster.dbs.dao.number.mapper.CallDidMapper;
import com.qidiangk.smart.aster.dbs.dao.route.CallRouteDao;
import com.qidiangk.smart.aster.dbs.dao.trunk.CallTrunkDao;
import com.qidiangk.smart.aster.dbs.entity.number.CallDidDO;
import com.qidiangk.smart.aster.dbs.entity.route.CallRouteDO;
import com.qidiangk.smart.aster.dbs.entity.trunk.CallTrunkDO;
import com.qidiangk.smart.aster.pojo.vo.number.DidQueryVO;
import com.qidiangk.smart.aster.service.ICallDidService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.auth.utils.ShieldUtil;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.tenant.TenantContextHolder;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.Objects;

/**
 * DID 归属服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallDidServiceImpl extends BaseServiceImpl<CallDidMapper, CallDidDO> implements ICallDidService {

    private static final String DEFAULT_TENANT = "000000";

    private final CallDidDao callDidDao;
    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;

    @Override
    public Pg<CallDidDO> page(DidQueryVO query) {
        Pg<CallDidDO> page = callDidDao.page(query);
        for (CallDidDO did : page.getList()) {
            if (!Fc.isNull(did.getTrunkId())) {
                CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
                did.setTrunkName(Fc.isNull(trunk) ? null : trunk.getName());
            }
            if (!Fc.isNull(did.getRouteId())) {
                CallRouteDO route = callRouteDao.getById(did.getRouteId());
                did.setRouteName(Fc.isNull(route) ? null : route.getName());
            }
        }
        return page;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallDidDO did) {
        String phone = normalizePhone(did.getPhone());
        String tenantCode = resolveTenant(did.getTenantCode());
        did.setPhone(phone).setTenantCode(tenantCode);
        JpowerAssert.notTrue(callDidDao.existsPhoneGlobal(phone, null), JpowerError.Business,
                "DID 已归属其他租户或本租户，一个号码只能配置一次");
        validateRelation(did, tenantCode);
        if (Fc.isNull(did.getEnabled())) {
            did.setEnabled(Boolean.TRUE);
        }
        did.setDescription(trimToNull(did.getDescription()));
        try {
            return save(did);
        } catch (DataIntegrityViolationException exception) {
            log.warn("DID 唯一键冲突：phone={}, tenant={}", phone, tenantCode);
            JpowerAssert.isTrue(Boolean.FALSE, JpowerError.Business, "DID 已存在，不能重复配置");
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDid(CallDidDO did) {
        JpowerAssert.notNull(did.getId(), JpowerError.Business, "DID ID 不能为空");
        CallDidDO existing = getById(did.getId());
        JpowerAssert.notNull(existing, JpowerError.Business, "DID 不存在");
        String tenantCode = resolveTenant(existing.getTenantCode());
        if (Fc.isNotBlank(did.getTenantCode()) && !Objects.equals(did.getTenantCode().trim(), tenantCode)) {
            JpowerAssert.isTrue(Boolean.FALSE, JpowerError.Business, "DID 所属租户不可修改");
        }
        String phone = normalizePhone(did.getPhone());
        did.setPhone(phone).setTenantCode(tenantCode);
        JpowerAssert.notTrue(callDidDao.existsPhoneGlobal(phone, did.getId()), JpowerError.Business,
                "DID 已归属其他租户或本租户，一个号码只能配置一次");
        validateRelation(did, tenantCode);
        did.setDescription(trimToNull(did.getDescription()));
        if (Fc.isNull(did.getEnabled())) {
            did.setEnabled(existing.getEnabled());
        }
        return getMapper().updateAllFields(did) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "DID 不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallDidDO did = getById(id);
        JpowerAssert.notNull(did, JpowerError.Business, "DID 不存在");
        did.setEnabled(enabled);
        return updateById(did);
    }

    /**
     * DID 必须绑定本租户的入站中继；路由可选，绑定后必须是本租户启用的呼入路由。
     */
    private void validateRelation(CallDidDO did, String tenantCode) {
        JpowerAssert.notNull(did.getTrunkId(), JpowerError.Business, "DID 必须绑定入站中继");
        CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
        JpowerAssert.notNull(trunk, JpowerError.Business, "DID 绑定的中继不存在或不属于本租户");
        JpowerAssert.isTrue(Objects.equals(trunk.getTenantCode(), tenantCode), JpowerError.Business,
                "不能把 DID 绑定到其他租户的中继");
        JpowerAssert.isTrue(!Boolean.FALSE.equals(trunk.getEnabled()), JpowerError.Business, "DID 绑定的中继已停用");
        JpowerAssert.notNull(trunk.getTrunkType(), JpowerError.Business, "DID 绑定的中继缺少用途配置");
        JpowerAssert.isTrue(trunk.getTrunkType().canInbound(), JpowerError.Business, "DID 绑定的中继不支持呼入");

        if (Fc.isNull(did.getRouteId())) {
            return;
        }
        CallRouteDO route = callRouteDao.getById(did.getRouteId());
        JpowerAssert.notNull(route, JpowerError.Business, "DID 绑定的路由不存在或不属于本租户");
        JpowerAssert.isTrue(Objects.equals(route.getTenantCode(), tenantCode), JpowerError.Business,
                "不能把 DID 绑定到其他租户的路由");
        JpowerAssert.isTrue(Objects.equals(route.getType(), CallRouteDirectionEnum.INBOUND), JpowerError.Business,
                "DID 只能绑定呼入路由");
        JpowerAssert.isTrue(!Boolean.FALSE.equals(route.getEnabled()), JpowerError.Business, "DID 绑定的路由已停用");
    }

    private String normalizePhone(String phone) {
        JpowerAssert.notEmpty(phone, JpowerError.Business, "DID 号码不能为空");
        String normalized = phone.replaceAll("[\\s\\-()]", "");
        JpowerAssert.notEmpty(normalized, JpowerError.Business, "DID 号码不能为空");
        JpowerAssert.isTrue(normalized.matches("^[0-9+*#]{2,32}$"), JpowerError.Business,
                "DID 号码只能包含数字、+、*、#，长度 2-32 位");
        return normalized;
    }

    private String trimToNull(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }

    /**
     * DID 归属租户：请求指定优先；非平台超管只能使用当前租户。
     */
    private String resolveTenant(String tenantCode) {
        String current = TenantContextHolder.getTenantCode();
        if (Fc.isNotBlank(tenantCode)) {
            String target = tenantCode.trim();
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
