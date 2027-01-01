package com.itxinfei.callcenter.aster.dbs.dao.queue.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.queue.CallQueueEventDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 队列事件流水 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallQueueEventMapper extends CallcenterBaseMapper<CallQueueEventDO> {
}
