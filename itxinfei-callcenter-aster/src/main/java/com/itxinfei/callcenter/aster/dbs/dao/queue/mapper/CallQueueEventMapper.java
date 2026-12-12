package com.itxinfei.callcenter.aster.dbs.dao.queue.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.queue.CallQueueEventDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 队列事件流水 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallQueueEventMapper extends XfhjBaseMapper<CallQueueEventDO> {
}
