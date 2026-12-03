package com.itxinfei.xfhj.system.dbs.dao.tenant.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.itxinfei.xfhj.system.dbs.entity.tenant.CoreTenant;

@Mapper
public interface CoreTenantMapper extends JpowerBaseMapper<CoreTenant> {
}
