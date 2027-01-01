package com.itxinfei.callcenter.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 质检抽检任务 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface QualitySampleMapper extends CallcenterBaseMapper<QualitySampleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
