package com.itxinfei.xfhj.aster.dbs.dao.queue.mapper;

import com.itxinfei.xfhj.aster.dbs.entity.queue.CallQueueEventDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 队列事件流水 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallQueueEventMapper extends JpowerBaseMapper<CallQueueEventDO> {
}
