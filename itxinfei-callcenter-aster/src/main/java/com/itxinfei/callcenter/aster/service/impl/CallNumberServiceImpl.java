package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberPoolRelDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberVO;
import com.itxinfei.callcenter.aster.service.ICallNumberService;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 号码服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallNumberServiceImpl extends BaseServiceImpl<CallNumberMapper, CallNumberDO> implements ICallNumberService {

    private final CallNumberDao callNumberDao;
    private final CallNumberPoolRelDao callNumberPoolRelDao;

    @Override
    public Pg<NumberVO> page(NumberQueryVO query) {
        Pg<CallNumberDO> source = callNumberDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public NumberVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallNumberDO number) {
        number.setPhone(normalizePhone(number.getPhone()));
        CallcenterAssert.notTrue(callNumberDao.existsPhone(number.getPhone(), null), CallcenterError.Business, "号码已存在");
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
        CallcenterAssert.notNull(number.getId(), CallcenterError.Business, "号码ID不能为空");
        CallcenterAssert.notNull(getById(number.getId()), CallcenterError.Business, "号码不存在");
        number.setPhone(normalizePhone(number.getPhone()));
        CallcenterAssert.notTrue(callNumberDao.existsPhone(number.getPhone(), number.getId()), CallcenterError.Business, "号码已存在");
        return updateById(number);
    }

    /**
     * 号码去空格后再判重，否则「010」和「 010 」会同时入库
     */
    private String normalizePhone(String phone) {
        CallcenterAssert.notEmpty(phone, CallcenterError.Business, "号码不能为空");
        String normalized = phone.replaceAll("[\\s\\-()]", "");
        CallcenterAssert.notEmpty(normalized, CallcenterError.Business, "号码不能为空");
        CallcenterAssert.isTrue(NumberRules.isDialable(normalized), CallcenterError.Business,
                "号码只能包含数字、+、*、#，长度 2-32 位");
        return normalized;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "号码不存在");
        callNumberPoolRelDao.removeByNumber(id);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallNumberDO number = getById(id);
        CallcenterAssert.notNull(number, CallcenterError.Business, "号码不存在");
        number.setEnabled(enabled);
        return updateById(number);
    }

    private CallNumberDO loadById(Long id) {
        CallNumberDO number = getById(id);
        CallcenterAssert.notNull(number, CallcenterError.Business, "号码不存在");
        return number;
    }

    private NumberVO toVO(CallNumberDO number) {
        NumberVO vo = new NumberVO();
        BeanUtils.copyProperties(number, vo);
        return vo;
    }
}
