package com.qidiangk.xfhj.system.dbs.dao.tenant.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.qidiangk.xfhj.system.dbs.entity.tenant.CoreTenant;

@Mapper
public interface CoreTenantMapper extends JpowerBaseMapper<CoreTenant> {
}
