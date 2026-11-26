package com.qidiangk.xfhj.aster.dbs.dao.queue.mapper;

import com.qidiangk.xfhj.aster.dbs.entity.queue.CallQueueEventDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

/**
 * 队列事件流水 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallQueueEventMapper extends JpowerBaseMapper<CallQueueEventDO> {
}
