package com.qidiangk.xfhj.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualitySampleItemDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 质检抽检明细 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface QualitySampleItemMapper extends JpowerBaseMapper<QualitySampleItemDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
