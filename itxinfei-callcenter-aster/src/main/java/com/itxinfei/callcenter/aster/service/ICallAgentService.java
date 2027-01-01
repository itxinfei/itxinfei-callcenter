package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentModelOptionVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentVoiceOptionVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.DialogueAgentListVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 智能体管理服务
 *
 * @author itxinfei（心飞为你飞）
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
