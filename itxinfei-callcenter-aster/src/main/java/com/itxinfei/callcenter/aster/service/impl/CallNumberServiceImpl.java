package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberPoolRelDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberQueryVO;
import com.itxinfei.callcenter.aster.service.ICallNumberService;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.XfhjError;
import com.itxinfei.callcenter.platform.exception.XfhjAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 号码服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallNumberServiceImpl extends BaseServiceImpl<CallNumberMapper, CallNumberDO> implements ICallNumberService {

    private final CallNumberDao callNumberDao;
    private final CallNumberPoolRelDao callNumberPoolRelDao;

    @Override
    public Pg<CallNumberDO> page(NumberQueryVO query) {
        return callNumberDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallNumberDO number) {
        number.setPhone(normalizePhone(number.getPhone()));
        XfhjAssert.notTrue(callNumberDao.existsPhone(number.getPhone(), null), XfhjError.Business, "号码已存在");
        if (Fc.isNull(number.getType())) {
            number.setType(NumberTypeEnum.CALLER);
        }
        if (Fc.isNull(number.getEnabled())) {
            number.setEnabled(Boolean.TRUE);
        }
        return save(number);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateNumber(CallNumberDO number) {
        XfhjAssert.notNull(number.getId(), XfhjError.Business, "号码ID不能为空");
        XfhjAssert.notNull(getById(number.getId()), XfhjError.Business, "号码不存在");
        number.setPhone(normalizePhone(number.getPhone()));
        XfhjAssert.notTrue(callNumberDao.existsPhone(number.getPhone(), number.getId()), XfhjError.Business, "号码已存在");
        return updateById(number);
    }

    /**
     * 号码去空格后再判重，否则「010」和「 010 」会同时入库
     */
    private String normalizePhone(String phone) {
        XfhjAssert.notEmpty(phone, XfhjError.Business, "号码不能为空");
        String normalized = phone.replaceAll("[\\s\\-()]", "");
        XfhjAssert.notEmpty(normalized, XfhjError.Business, "号码不能为空");
        XfhjAssert.isTrue(NumberRules.isDialable(normalized), XfhjError.Business,
                "号码只能包含数字、+、*、#，长度 2-32 位");
        return normalized;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        XfhjAssert.notNull(getById(id), XfhjError.Business, "号码不存在");
        callNumberPoolRelDao.removeByNumber(id);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        XfhjAssert.notNull(enabled, XfhjError.Business, "启用状态不能为空");
        CallNumberDO number = getById(id);
        XfhjAssert.notNull(number, XfhjError.Business, "号码不存在");
        number.setEnabled(enabled);
        return updateById(number);
    }
}
