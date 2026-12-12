package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallDidMapper;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidQueryVO;
import com.itxinfei.callcenter.aster.service.ICallDidService;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.XfhjError;
import com.itxinfei.callcenter.platform.exception.XfhjAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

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
        String tenantCode = TenantScope.current(did.getTenantCode());
        did.setPhone(phone).setTenantCode(tenantCode);
        XfhjAssert.notTrue(callDidDao.existsPhoneGlobal(phone, null), XfhjError.Business,
                "DID 已归属其他租户或本租户，一个号码只能配置一次");
        validateRelation(did, tenantCode);
        if (Fc.isNull(did.getEnabled())) {
            did.setEnabled(Boolean.TRUE);
        }
        did.setDescription(StrUtil.trimToNull(did.getDescription()));
        try {
            return save(did);
        } catch (DataIntegrityViolationException exception) {
            log.warn("DID 唯一键冲突：phone={}, tenant={}", phone, tenantCode);
            XfhjAssert.isTrue(Boolean.FALSE, XfhjError.Business, "DID 已存在，不能重复配置");
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDid(CallDidDO did) {
        XfhjAssert.notNull(did.getId(), XfhjError.Business, "DID ID 不能为空");
        CallDidDO existing = getById(did.getId());
        XfhjAssert.notNull(existing, XfhjError.Business, "DID 不存在");
        String tenantCode = TenantScope.current();
        if (Fc.isNotBlank(did.getTenantCode()) && !Objects.equals(did.getTenantCode().trim(), tenantCode)) {
            XfhjAssert.isTrue(Boolean.FALSE, XfhjError.Business, "DID 所属租户不可修改");
        }
        String phone = normalizePhone(did.getPhone());
        did.setPhone(phone).setTenantCode(tenantCode);
        XfhjAssert.notTrue(callDidDao.existsPhoneGlobal(phone, did.getId()), XfhjError.Business,
                "DID 已归属其他租户或本租户，一个号码只能配置一次");
        validateRelation(did, tenantCode);
        did.setDescription(StrUtil.trimToNull(did.getDescription()));
        if (Fc.isNull(did.getEnabled())) {
            did.setEnabled(existing.getEnabled());
        }
        return getMapper().updateAllFields(did) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        XfhjAssert.notNull(getById(id), XfhjError.Business, "DID 不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        XfhjAssert.notNull(enabled, XfhjError.Business, "启用状态不能为空");
        CallDidDO did = getById(id);
        XfhjAssert.notNull(did, XfhjError.Business, "DID 不存在");
        did.setEnabled(enabled);
        return updateById(did);
    }

    /**
     * DID 必须绑定本租户的入站中继；路由可选，绑定后必须是本租户启用的呼入路由。
     */
    private void validateRelation(CallDidDO did, String tenantCode) {
        XfhjAssert.notNull(did.getTrunkId(), XfhjError.Business, "DID 必须绑定入站中继");
        CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
        XfhjAssert.notNull(trunk, XfhjError.Business, "DID 绑定的中继不存在或不属于本租户");
        XfhjAssert.isTrue(Objects.equals(trunk.getTenantCode(), tenantCode), XfhjError.Business,
                "不能把 DID 绑定到其他租户的中继");
        XfhjAssert.isTrue(!Boolean.FALSE.equals(trunk.getEnabled()), XfhjError.Business, "DID 绑定的中继已停用");
        XfhjAssert.notNull(trunk.getTrunkType(), XfhjError.Business, "DID 绑定的中继缺少用途配置");
        XfhjAssert.isTrue(trunk.getTrunkType().canInbound(), XfhjError.Business, "DID 绑定的中继不支持呼入");

        if (Fc.isNull(did.getRouteId())) {
            return;
        }
        CallRouteDO route = callRouteDao.getById(did.getRouteId());
        XfhjAssert.notNull(route, XfhjError.Business, "DID 绑定的路由不存在或不属于本租户");
        XfhjAssert.isTrue(Objects.equals(route.getTenantCode(), tenantCode), XfhjError.Business,
                "不能把 DID 绑定到其他租户的路由");
        XfhjAssert.isTrue(Objects.equals(route.getType(), CallRouteDirectionEnum.INBOUND), XfhjError.Business,
                "DID 只能绑定呼入路由");
        XfhjAssert.isTrue(!Boolean.FALSE.equals(route.getEnabled()), XfhjError.Business, "DID 绑定的路由已停用");
    }

    private String normalizePhone(String phone) {
        XfhjAssert.notEmpty(phone, XfhjError.Business, "DID 号码不能为空");
        String normalized = phone.replaceAll("[\\s\\-()]", "");
        XfhjAssert.notEmpty(normalized, XfhjError.Business, "DID 号码不能为空");
        XfhjAssert.isTrue(NumberRules.isDialable(normalized), XfhjError.Business,
                "DID 号码只能包含数字、+、*、#，长度 2-32 位");
        return normalized;
    }


}
