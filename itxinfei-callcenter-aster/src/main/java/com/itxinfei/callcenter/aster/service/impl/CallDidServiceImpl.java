package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallDidMapper;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidVO;
import com.itxinfei.callcenter.aster.service.ICallDidService;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * DID 归属服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallDidServiceImpl extends BaseServiceImpl<CallDidMapper, CallDidDO> implements ICallDidService {

    private final CallDidDao callDidDao;
    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;

    @Override
    public Pg<DidVO> page(DidQueryVO query) {
        Pg<CallDidDO> page = callDidDao.page(query);
        List<DidVO> list = new ArrayList<>(page.getList().size());
        for (CallDidDO did : page.getList()) {
            if (!Fc.isNull(did.getTrunkId())) {
                CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
                did.setTrunkName(Fc.isNull(trunk) ? null : trunk.getName());
            }
            if (!Fc.isNull(did.getRouteId())) {
                CallRouteDO route = callRouteDao.getById(did.getRouteId());
                did.setRouteName(Fc.isNull(route) ? null : route.getName());
            }
            list.add(toVO(did));
        }
        return Pg.of(page.getTotal(), list);
    }

    @Override
    public DidVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallDidDO did) {
        String phone = normalizePhone(did.getPhone());
        String tenantCode = TenantScope.current(did.getTenantCode());
        did.setPhone(phone).setTenantCode(tenantCode);
        CallcenterAssert.notTrue(callDidDao.existsPhoneGlobal(phone, null), CallcenterError.Business,
                "DID 已归属其他租户或本租户，一个号码只能配置一次");
        validateRelation(did, tenantCode);
        if (Fc.isNull(did.getEnabled())) {
            did.setEnabled(Boolean.TRUE);
        }
        did.setDescription(StrUtil.trimToNull(did.getDescription()));
        try {
            return save(did);
        } catch (DataIntegrityViolationException exception) {
            log.warn("DID 唯一键冲突：phone={}, tenant={}", PhoneMasker.mask(phone), tenantCode);
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "DID 已存在，不能重复配置");
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDid(CallDidDO did) {
        CallcenterAssert.notNull(did.getId(), CallcenterError.Business, "DID ID 不能为空");
        CallDidDO existing = getById(did.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "DID 不存在");
        String tenantCode = TenantScope.current();
        if (Fc.isNotBlank(did.getTenantCode()) && !Objects.equals(did.getTenantCode().trim(), tenantCode)) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "DID 所属租户不可修改");
        }
        String phone = normalizePhone(did.getPhone());
        did.setPhone(phone).setTenantCode(tenantCode);
        CallcenterAssert.notTrue(callDidDao.existsPhoneGlobal(phone, did.getId()), CallcenterError.Business,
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
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "DID 不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallDidDO did = getById(id);
        CallcenterAssert.notNull(did, CallcenterError.Business, "DID 不存在");
        did.setEnabled(enabled);
        return updateById(did);
    }

    /**
     * DID 必须绑定本租户的入站中继；路由可选，绑定后必须是本租户启用的呼入路由。
     */
    private void validateRelation(CallDidDO did, String tenantCode) {
        CallcenterAssert.notNull(did.getTrunkId(), CallcenterError.Business, "DID 必须绑定入站中继");
        CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "DID 绑定的中继不存在或不属于本租户");
        CallcenterAssert.isTrue(Objects.equals(trunk.getTenantCode(), tenantCode), CallcenterError.Business,
                "不能把 DID 绑定到其他租户的中继");
        CallcenterAssert.isTrue(!Boolean.FALSE.equals(trunk.getEnabled()), CallcenterError.Business, "DID 绑定的中继已停用");
        CallcenterAssert.notNull(trunk.getTrunkType(), CallcenterError.Business, "DID 绑定的中继缺少用途配置");
        CallcenterAssert.isTrue(trunk.getTrunkType().canInbound(), CallcenterError.Business, "DID 绑定的中继不支持呼入");

        if (Fc.isNull(did.getRouteId())) {
            return;
        }
        CallRouteDO route = callRouteDao.getById(did.getRouteId());
        CallcenterAssert.notNull(route, CallcenterError.Business, "DID 绑定的路由不存在或不属于本租户");
        CallcenterAssert.isTrue(Objects.equals(route.getTenantCode(), tenantCode), CallcenterError.Business,
                "不能把 DID 绑定到其他租户的路由");
        CallcenterAssert.isTrue(Objects.equals(route.getType(), CallRouteDirectionEnum.INBOUND), CallcenterError.Business,
                "DID 只能绑定呼入路由");
        CallcenterAssert.isTrue(!Boolean.FALSE.equals(route.getEnabled()), CallcenterError.Business, "DID 绑定的路由已停用");
    }

    private String normalizePhone(String phone) {
        CallcenterAssert.notEmpty(phone, CallcenterError.Business, "DID 号码不能为空");
        String normalized = phone.replaceAll("[\\s\\-()]", "");
        CallcenterAssert.notEmpty(normalized, CallcenterError.Business, "DID 号码不能为空");
        CallcenterAssert.isTrue(NumberRules.isDialable(normalized), CallcenterError.Business,
                "DID 号码只能包含数字、+、*、#，长度 2-32 位");
        return normalized;
    }

    private CallDidDO loadById(Long id) {
        CallDidDO did = getById(id);
        CallcenterAssert.notNull(did, CallcenterError.Business, "DID 不存在");
        return did;
    }

    private DidVO toVO(CallDidDO did) {
        DidVO vo = new DidVO();
        BeanUtils.copyProperties(did, vo);
        return vo;
    }
}
