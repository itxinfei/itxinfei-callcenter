package com.itxinfei.callcenter.aster.dbs.dao.quality;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualitySettingMapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySettingDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

/**
 * 录音质检设置 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class QualitySettingDao extends CallcenterCrudService<QualitySettingMapper, QualitySettingDO>
        implements BaseDaoWrapper<QualitySettingDO> {

    /**
     * 取当前租户的设置行；没有就返回 null，由上层给默认值
     *
     * @return 设置行，可能为 null
     **/
    public QualitySettingDO getCurrent() {
        QueryWrapper wrapper = Wrappers.getQueryWrapper();
        wrapper.orderBy(QualitySettingDO::getId);
        return getOne(wrapper);
    }
}
