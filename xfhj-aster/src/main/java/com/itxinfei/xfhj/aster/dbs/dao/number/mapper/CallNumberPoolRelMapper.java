package com.itxinfei.xfhj.aster.dbs.dao.number.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.number.CallNumberPoolRelDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 号码池关系 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallNumberPoolRelMapper extends JpowerBaseMapper<CallNumberPoolRelDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
