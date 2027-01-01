package com.itxinfei.callcenter.aster.dbs.dao.customer;

import com.itxinfei.callcenter.aster.dbs.dao.customer.mapper.CallCustomerMapper;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

/**
 * 客户档案 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallCustomerDao extends CallcenterCrudService<CallCustomerMapper, CallCustomerDO> {

    /**
     * 按全号查档案。号码是唯一键，理论上只有一条，limit 兜底。
     */
    public CallCustomerDO getByPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        return super.getOne(Wrappers.getQueryWrapper()
                .eq(CallCustomerDO::getPhone, phone)
                .limit(1));
    }
}
