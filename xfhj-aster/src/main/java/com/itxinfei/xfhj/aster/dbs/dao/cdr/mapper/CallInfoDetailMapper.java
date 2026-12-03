package com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper;


import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

@Mapper
public interface CallInfoDetailMapper extends JpowerBaseMapper<CallInfoDetailDO> {
}
