package com.itxinfei.xfhj.maxkb.service.impl;

import com.itxinfei.xfhj.maxkb.client.AgentClient;
import com.itxinfei.xfhj.maxkb.client.po.AgentSearchBO;
import com.itxinfei.xfhj.maxkb.pojo.vo.SelectVO;
import com.itxinfei.xfhj.maxkb.service.IRobotService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 智能体服务
 *
 * @author mr.g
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
