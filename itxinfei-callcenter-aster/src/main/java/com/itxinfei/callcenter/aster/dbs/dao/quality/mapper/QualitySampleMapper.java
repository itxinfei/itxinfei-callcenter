package com.itxinfei.callcenter.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 质检抽检任务 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface QualitySampleMapper extends XfhjBaseMapper<QualitySampleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
