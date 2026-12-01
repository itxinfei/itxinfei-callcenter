package com.qidiangk.xfhj.platform.dbs.service.impl;

import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.qidiangk.xfhj.platform.dbs.entity.BaseEntity;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;

/**
 * @author mr.g
 */
public class BaseServiceImpl<M extends JpowerBaseMapper<T>,T extends BaseEntity> extends JpowerServiceImpl<M,T> implements BaseService<T> {

}


