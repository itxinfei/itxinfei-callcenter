package com.itxinfei.callcenter.maxkb.service.impl;

import com.itxinfei.callcenter.maxkb.client.AgentClient;
import com.itxinfei.callcenter.maxkb.client.po.AgentSearchBO;
import com.itxinfei.callcenter.maxkb.pojo.vo.SelectVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link RobotServiceImpl}：下拉列表只取已发布智能体，查询参数口径固定。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RobotServiceImplTest {

    @Mock
    private AgentClient agentClient;

    @Test
    void selectOnlyPublishedAgents() {
        SelectVO vo = new SelectVO();
        vo.setId("1");
        when(agentClient.select(org.mockito.ArgumentMatchers.anyMap())).thenReturn(List.of(vo));

        List<SelectVO> result = new RobotServiceImpl(agentClient).select();

        assertEquals(1, result.size());
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(agentClient).select(captor.capture());
        // toMap() 走 hutool beanToMap 的下划线转换，键名是 publish_status
        assertEquals("published", captor.getValue().get("publish_status"),
                "只查已发布智能体");
    }
}
