package com.itxinfei.callcenter.aster.dbs.dao.queue;

import com.itxinfei.callcenter.aster.dbs.dao.queue.mapper.CallQueueEventMapper;
import com.itxinfei.callcenter.aster.dbs.entity.queue.CallQueueEventDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 队列事件流水 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallQueueEventDao extends CallcenterCrudService<CallQueueEventMapper, CallQueueEventDO> {
}
