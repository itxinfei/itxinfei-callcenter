package com.itxinfei.callcenter.aster.dbs.dao.number;

import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberPoolCursorMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolCursorDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

/**
 * 号码池取号游标 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallNumberPoolCursorDao extends CallcenterCrudService<CallNumberPoolCursorMapper, CallNumberPoolCursorDO> {

    public CallNumberPoolCursorDO getByPool(Long poolId) {
        return super.getOne(Wrappers.getQueryWrapper().eq(CallNumberPoolCursorDO::getPoolId, poolId));
    }

    public boolean removeByPool(Long poolId) {
        return super.remove(Wrappers.getQueryWrapper().eq(CallNumberPoolCursorDO::getPoolId, poolId));
    }

    /**
     * 占用游标：只有当前值仍等于期望值时才推进，由数据库单行更新的原子性保证
     * 并发取号不会拿到同一个号码。
     *
     * @param poolId   号码池ID
     * @param expected 期望的当前值
     * @param next     要推进到的号码ID
     * @return true=占用成功；false=已被其他请求推进，需要重读后重试
     */
    public boolean claimLastNumber(Long poolId, Long expected, Long next) {
        return getMapper().updateByQuery(UpdateWrapper.of(CallNumberPoolCursorDO.class)
                        .set(CallNumberPoolCursorDO::getLastNumberId, next).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(CallNumberPoolCursorDO::getPoolId, poolId)
                        .eq(CallNumberPoolCursorDO::getLastNumberId, expected)) > 0;
    }
}
