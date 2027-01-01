package com.itxinfei.callcenter.aster.dbs.dao.ticket;

import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper.CallMonitorTicketMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallMonitorTicketDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.Date;

/**
 * 监听票据 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallMonitorTicketDao extends CallcenterCrudService<CallMonitorTicketMapper, CallMonitorTicketDO> {

    /**
     * 按票据码查（租户内唯一）。
     */
    public CallMonitorTicketDO getByCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return getOne(Wrappers.getQueryWrapper()
                .eq(CallMonitorTicketDO::getCode, code)
                .limit(1));
    }

    /**
     * 核销：只有仍为待使用的票据能被改成已使用，并发下只有一个请求成功。
     *
     * @return true=核销成功
     */
    public boolean consume(Long id) {
        return getMapper().updateByQuery(UpdateWrapper.of(CallMonitorTicketDO.class)
                        .set(CallMonitorTicketDO::getStatus, 1)
                        .set(CallMonitorTicketDO::getUseTime, new Date())
                        .toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(CallMonitorTicketDO::getId, id)
                        .eq(CallMonitorTicketDO::getStatus, 0)) > 0;
    }

    /**
     * 过期归档：把到点仍是待使用的票据置为已过期，保持数据可读。
     */
    public void markExpired(Long id) {
        updateById(new CallMonitorTicketDO().setId(id).setStatus(2));
    }
}
