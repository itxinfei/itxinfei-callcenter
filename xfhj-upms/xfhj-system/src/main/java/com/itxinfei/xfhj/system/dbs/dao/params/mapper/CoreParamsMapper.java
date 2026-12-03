package com.itxinfei.xfhj.system.dbs.dao.params.mapper;


import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.itxinfei.xfhj.system.dbs.entity.params.CoreParam;


/**
 * 参数数据访问映射器
 * 
 * @author mr.g
 */
@Mapper
public interface CoreParamsMapper extends JpowerBaseMapper<CoreParam> {}
