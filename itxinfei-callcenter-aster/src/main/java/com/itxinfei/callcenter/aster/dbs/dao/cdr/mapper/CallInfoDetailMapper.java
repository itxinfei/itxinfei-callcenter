package com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper;


import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

@Mapper
public interface CallInfoDetailMapper extends CallcenterBaseMapper<CallInfoDetailDO> {
}
