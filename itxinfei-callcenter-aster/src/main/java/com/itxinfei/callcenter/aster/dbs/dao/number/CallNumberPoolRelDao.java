package com.itxinfei.callcenter.aster.dbs.dao.number;

import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberPoolRelMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolRelDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;

/**
 * 号码池关系 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallNumberPoolRelDao extends CallcenterCrudService<CallNumberPoolRelMapper, CallNumberPoolRelDO> {

    public List<CallNumberPoolRelDO> listByPool(Long poolId) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallNumberPoolRelDO::getPoolId, poolId)
                .orderBy(CallNumberPoolRelDO::getWeight, false));
    }

    public boolean removeByPool(Long poolId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallNumberPoolRelDO::getPoolId, poolId));
    }

    /**
     * 号码被删除时清理其在各号码池中的关系
     */
    public boolean removeByNumber(Long numberId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallNumberPoolRelDO::getNumberId, numberId));
    }
}
