package com.itxinfei.callcenter.system.dbs.dao.tenant.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.system.dbs.entity.tenant.CoreTenant;

@Mapper
public interface CoreTenantMapper extends CallcenterBaseMapper<CoreTenant> {
}
