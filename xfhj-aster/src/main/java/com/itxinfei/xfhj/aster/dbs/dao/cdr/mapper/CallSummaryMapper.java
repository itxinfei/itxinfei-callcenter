package com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallSummaryDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * AI 通话摘要 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallSummaryMapper extends JpowerBaseMapper<CallSummaryDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
