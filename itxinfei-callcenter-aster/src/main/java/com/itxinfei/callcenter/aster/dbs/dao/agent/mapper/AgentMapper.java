package com.itxinfei.callcenter.aster.dbs.dao.agent.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 智能体对话机器人 Mapper
 *
 * @author itxinfei
 */
@Mapper
public interface AgentMapper extends CallcenterBaseMapper<AgentDO> {
}
