package com.qidiangk.xfhj.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualitySampleDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 质检抽检任务 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface QualitySampleMapper extends JpowerBaseMapper<QualitySampleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
