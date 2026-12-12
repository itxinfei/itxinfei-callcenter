package com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 站内通知 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallNotifyMapper extends XfhjBaseMapper<CallNotifyDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
