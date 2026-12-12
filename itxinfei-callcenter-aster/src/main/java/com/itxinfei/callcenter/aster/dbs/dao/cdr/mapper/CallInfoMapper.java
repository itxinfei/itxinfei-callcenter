package com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper;


import com.mybatisflex.core.constant.FuncName;
import com.mybatisflex.core.query.CPI;
import com.mybatisflex.core.query.FunctionQueryColumn;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.CollectionUtil;
import com.mybatisflex.core.util.MapperUtil;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;

import java.util.Collections;
import java.util.List;

import static com.mybatisflex.core.query.QueryMethods.count;

@Mapper
public interface CallInfoMapper extends CallcenterBaseMapper<CallInfoDO> {

    /**
     * 查询数据量。
     *
     * @param queryWrapper 条件
     * @return 数据量
     */
    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

}
