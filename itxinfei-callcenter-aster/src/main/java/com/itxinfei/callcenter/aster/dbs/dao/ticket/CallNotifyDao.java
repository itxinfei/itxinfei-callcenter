package com.itxinfei.callcenter.aster.dbs.dao.ticket;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper.CallNotifyMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.Date;
import java.util.List;

/**
 * 站内通知 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallNotifyDao extends CallcenterCrudService<CallNotifyMapper, CallNotifyDO> {

    /**
     * 全部置为已读，返回受影响行数。单用户未读量有限，读改写比批量 update 直观。
     */
    public int markAllRead(Long userId) {
        if (userId == null || userId <= 0) {
            return 0;
        }
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(CallNotifyDO::getUserId, userId)
                .eq(CallNotifyDO::getReadStatus, 0)
                .limit(500);
        List<CallNotifyDO> unread = super.list(wrapper);
        Date now = new Date();
        int count = 0;
        for (CallNotifyDO item : unread) {
            item.setReadStatus(1).setReadTime(now);
            if (super.updateById(item)) {
                count++;
            }
        }
        return count;
    }
}
