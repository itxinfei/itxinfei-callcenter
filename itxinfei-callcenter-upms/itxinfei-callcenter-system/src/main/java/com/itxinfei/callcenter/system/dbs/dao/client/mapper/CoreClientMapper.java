package com.itxinfei.callcenter.system.dbs.dao.client.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.system.dbs.entity.client.CoreClient;

/**
 * 客户端数据访问映射器
 * 
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CoreClientMapper extends CallcenterBaseMapper<CoreClient> {
}
