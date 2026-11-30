package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentDetailVO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentModelOptionVO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentVoiceOptionVO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.DialogueAgentListVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

import java.util.List;

/**
 * 智能体管理服务
 *
 * @author 心飞
 */
public interface ICallAgentService extends BaseService<AgentDO> {

    Pg<DialogueAgentListVO> page(AgentQueryVO query);

    AgentDetailVO detail(Long id);

    List<AgentModelOptionVO> listModels();

    List<AgentVoiceOptionVO> listVoices(Long modelId);

    boolean create(AgentDO agent);

    boolean updateAgent(AgentDO agent);

    boolean delete(Long id);

    boolean changeStatus(Long id, Boolean status);
}
