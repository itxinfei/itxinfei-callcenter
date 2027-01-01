package com.itxinfei.callcenter.system.dbs.dao.params.mapper;


import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.system.dbs.entity.params.CoreParam;


/**
 * 参数数据访问映射器
 * 
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CoreParamsMapper extends CallcenterBaseMapper<CoreParam> {}
