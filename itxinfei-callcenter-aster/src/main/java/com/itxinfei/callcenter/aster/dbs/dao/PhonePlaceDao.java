package com.itxinfei.callcenter.aster.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.mapper.PhonePlaceMapper;
import com.itxinfei.callcenter.aster.dbs.entity.PhonePlaceDO;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class PhonePlaceDao extends CallcenterCrudService<PhonePlaceMapper, PhonePlaceDO> {
}
