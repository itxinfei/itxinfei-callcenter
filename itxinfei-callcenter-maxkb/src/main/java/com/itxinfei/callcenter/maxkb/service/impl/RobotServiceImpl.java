package com.itxinfei.callcenter.maxkb.service.impl;

import com.itxinfei.callcenter.maxkb.client.AgentClient;
import com.itxinfei.callcenter.maxkb.client.po.AgentSearchBO;
import com.itxinfei.callcenter.maxkb.pojo.vo.SelectVO;
import com.itxinfei.callcenter.maxkb.service.IRobotService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 智能体服务
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class RobotServiceImpl implements IRobotService {

    private final AgentClient agentClient;


    @Override
    public List<SelectVO> select() {
        return agentClient.select(AgentSearchBO.builder()
                        .publishStatus("published")
                        .build().toMap());
    }
}
