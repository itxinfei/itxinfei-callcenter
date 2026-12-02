package com.qidiangk.xfhj.aster.dbs.dao.ivr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.OutTaskLineDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 外呼任务-线路池 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface OutTaskLineMapper extends JpowerBaseMapper<OutTaskLineDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
