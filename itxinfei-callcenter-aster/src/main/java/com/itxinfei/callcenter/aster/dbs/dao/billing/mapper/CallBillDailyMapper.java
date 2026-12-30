package com.itxinfei.callcenter.aster.dbs.dao.billing.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 日终账单 Mapper
 *
 * @author itxinfei
 */
@Mapper
public interface CallBillDailyMapper extends CallcenterBaseMapper<CallBillDailyDO> {
}
