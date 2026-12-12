package com.itxinfei.callcenter.aster.dbs.dao.quality.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleItemDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 质检抽检明细 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface QualitySampleItemMapper extends XfhjBaseMapper<QualitySampleItemDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
