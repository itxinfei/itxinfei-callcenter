package com.itxinfei.callcenter.platform.dbs.service.impl;

import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;

/**
 * @author mr.g
 */
public class BaseServiceImpl<M extends XfhjBaseMapper<T>,T extends BaseEntity> extends XfhjCrudService<M,T> implements BaseService<T> {

}


