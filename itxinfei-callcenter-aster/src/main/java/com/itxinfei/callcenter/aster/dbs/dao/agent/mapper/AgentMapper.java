package com.itxinfei.callcenter.aster.dbs.dao.agent.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 智能体对话机器人 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface AgentMapper extends CallcenterBaseMapper<AgentDO> {
}
