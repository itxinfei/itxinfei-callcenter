package com.itxinfei.callcenter.log.dbs.dao.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogError;

/**
 * 错误日志
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface LogErrorMapper extends CallcenterBaseMapper<LogError> {

	/**
	 * 插入一条记录
	 *
	 * @param entity 实体对象
	 * @return 插入数量
	 */
	@NoSqlLog
	int insert(LogError entity);
}
