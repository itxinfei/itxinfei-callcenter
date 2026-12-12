package com.itxinfei.callcenter.aster.dbs.dao.quality.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySettingDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 录音质检设置 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface QualitySettingMapper extends CallcenterBaseMapper<QualitySettingDO> {
}
