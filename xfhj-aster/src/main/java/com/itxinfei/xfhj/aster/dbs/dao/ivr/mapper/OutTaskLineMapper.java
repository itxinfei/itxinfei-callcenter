package com.itxinfei.xfhj.aster.dbs.dao.ivr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.ivr.OutTaskLineDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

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
