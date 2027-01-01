package com.itxinfei.callcenter.aster.dbs.dao.quality;

import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualitySampleMapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import org.springframework.stereotype.Repository;

/**
 * 质检抽检任务 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class QualitySampleDao extends CallcenterCrudService<QualitySampleMapper, QualitySampleDO> {
}
