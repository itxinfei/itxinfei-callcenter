package com.itxinfei.xfhj.aster.dbs.dao.customer;

import com.itxinfei.xfhj.aster.dbs.dao.customer.mapper.CallCustomerMapper;
import com.itxinfei.xfhj.aster.dbs.entity.customer.CallCustomerDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;

/**
 * 客户档案 DAO
 *
 * @author 心飞
 */
@Repository
public class CallCustomerDao extends JpowerServiceImpl<CallCustomerMapper, CallCustomerDO> {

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
