package com.qidiangk.xfhj.aster.dbs.dao.cdr.mapper;


import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

@Mapper
public interface CallInfoDetailMapper extends JpowerBaseMapper<CallInfoDetailDO> {
}
