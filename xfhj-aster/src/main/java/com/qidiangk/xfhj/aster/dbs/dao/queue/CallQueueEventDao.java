package com.qidiangk.xfhj.aster.dbs.dao.queue;

import com.qidiangk.xfhj.aster.dbs.dao.queue.mapper.CallQueueEventMapper;
import com.qidiangk.xfhj.aster.dbs.entity.queue.CallQueueEventDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 队列事件流水 DAO
 *
 * @author 心飞
 */
@Repository
public class CallQueueEventDao extends JpowerServiceImpl<CallQueueEventMapper, CallQueueEventDO> {
}
