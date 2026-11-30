package com.qidiangk.xfhj.aster.dbs.dao.customer;

import com.qidiangk.xfhj.aster.dbs.dao.customer.mapper.CallCustomerMapper;
import com.qidiangk.xfhj.aster.dbs.entity.customer.CallCustomerDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 客户档案 DAO
 *
 * @author 心飞
 */
@Repository
public class CallCustomerDao extends JpowerServiceImpl<CallCustomerMapper, CallCustomerDO> {
}
