package com.itxinfei.xfhj.platform.dbs.service.impl;

import com.itxinfei.xfhj.platform.dbs.service.XfhjCrudService;
import com.itxinfei.xfhj.platform.dbs.mapper.XfhjBaseMapper;
import com.itxinfei.xfhj.platform.dbs.entity.BaseEntity;
import com.itxinfei.xfhj.platform.dbs.service.BaseService;

/**
 * @author mr.g
 */
public class BaseServiceImpl<M extends XfhjBaseMapper<T>,T extends BaseEntity> extends XfhjCrudService<M,T> implements BaseService<T> {

}


