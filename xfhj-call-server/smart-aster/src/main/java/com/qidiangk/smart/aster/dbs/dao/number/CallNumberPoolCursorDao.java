package com.qidiangk.smart.aster.dbs.dao.number;

import com.qidiangk.smart.aster.dbs.dao.number.mapper.CallNumberPoolCursorMapper;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberPoolCursorDO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.support.Wrappers;

/**
 * 号码池取号游标 DAO
 *
 * @author 心飞
 */
@Repository
public class CallNumberPoolCursorDao extends JpowerServiceImpl<CallNumberPoolCursorMapper, CallNumberPoolCursorDO> {

    public CallNumberPoolCursorDO getByPool(Long poolId) {
        return super.getOne(Wrappers.getQueryWrapper().eq(CallNumberPoolCursorDO::getPoolId, poolId));
    }

    public boolean removeByPool(Long poolId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallNumberPoolCursorDO::getPoolId, poolId));
    }
}
