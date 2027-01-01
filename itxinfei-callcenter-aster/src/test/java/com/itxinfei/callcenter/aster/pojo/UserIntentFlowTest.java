package com.itxinfei.callcenter.aster.pojo;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * IVR 流程 JSON 反序列化回归。
 * <p>
 * 背景：{@code Intention}/{@code Variable} 只有 {@code @Builder} 时没有无参构造，
 * Jackson 3 报「no Creators」导致 {@code AgiHandler} 解析流程失败、AGI 整体异常挂断。
 * 这个测试锁住含意图分类与全局变量的流程仍能正常读出来。
 *
 * @author itxinfei（心飞为你飞）
 */
class UserIntentFlowTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldDeserializeFlowWithIntentsAndVariables() throws Exception {
        String flow = """
                [
                  {"type":"start","name":"开始","code":"n0","nextNode":"n1"},
                  {"type":"intention","name":"意图","code":"n1","question":"你好",
                   "intents":[{"code":"c1","description":"咨询","nextNode":"end"}],
                   "history":"上一句","nextNode":"n2"},
                  {"type":"variable-assign","name":"全局变量","code":"n2",
                   "variables":[{"key":"k","val":"v"}],"nextNode":"end"}
                ]
                """;

        List<UserIntent.Node> nodes = objectMapper.readValue(
                flow, objectMapper.getTypeFactory().constructCollectionType(List.class, UserIntent.Node.class));

        assertEquals(3, nodes.size());
        UserIntent.Node.IntentionNode intention = assertInstanceOf(UserIntent.Node.IntentionNode.class, nodes.get(1));
        assertNotNull(intention.getIntents());
        assertEquals(1, intention.getIntents().size());
        assertEquals("c1", intention.getIntents().get(0).getCode());
        assertEquals("咨询", intention.getIntents().get(0).getDescription());

        UserIntent.Node.GlobeValueNode globeValue = assertInstanceOf(UserIntent.Node.GlobeValueNode.class, nodes.get(2));
        assertNotNull(globeValue.getVariables());
        assertEquals(1, globeValue.getVariables().size());
        assertEquals("k", globeValue.getVariables().get(0).getKey());
        assertTrue("v".equals(globeValue.getVariables().get(0).getVal()));
    }
}
