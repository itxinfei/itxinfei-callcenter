package com.itxinfei.xfhj.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.quality.QualitySampleDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.XfhjBaseMapper;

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
