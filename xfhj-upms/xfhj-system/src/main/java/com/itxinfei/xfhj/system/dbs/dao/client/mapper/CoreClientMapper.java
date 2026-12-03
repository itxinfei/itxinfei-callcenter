package com.itxinfei.xfhj.system.dbs.dao.client.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.itxinfei.xfhj.system.dbs.entity.client.CoreClient;

/**
 * 客户端数据访问映射器
 * 
 * @author mr.g
 */
@Mapper
public interface CoreClientMapper extends JpowerBaseMapper<CoreClient> {
}
