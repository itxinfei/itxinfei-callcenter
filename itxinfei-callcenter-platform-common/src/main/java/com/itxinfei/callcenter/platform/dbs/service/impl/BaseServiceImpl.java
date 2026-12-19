package com.itxinfei.callcenter.platform.dbs.service.impl;

import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;

/**
 * @author itxinfei
 */
public class BaseServiceImpl<M extends CallcenterBaseMapper<T>,T extends BaseEntity> extends CallcenterCrudService<M,T> implements BaseService<T> {

}


