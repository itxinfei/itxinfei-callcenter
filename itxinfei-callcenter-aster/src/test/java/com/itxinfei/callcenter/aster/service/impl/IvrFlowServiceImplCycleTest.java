package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.CallRouteMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowSaveVO;
import com.itxinfei.callcenter.platform.exception.CallcenterException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

/**
 * IVR 流程保存的有向图环检测（D-T14-01）。
 *
 * <p>运行期 NodeState.proceed 无步数上限，配置期必须拒绝环形流程。这里用纯单测把
 * 「两节点互指 / 自环 / 经分支字段成环」三类坏数据与「无环正常放行」钉住。</p>
 */
@ExtendWith(MockitoExtension.class)
class IvrFlowServiceImplCycleTest {

    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private CallRouteMapper mapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private IvrFlowServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new IvrFlowServiceImpl(callRouteDao, objectMapper);
        lenient().doReturn(mapper).when(callRouteDao).getMapper();
    }

    @Test
    void create_shouldRejectTwoNodeCycle() {
        ArrayNode flow = flow(
                node("s1", "start", "a"),
                node("a", "answer", "b"),
                node("b", "answer", "a"));

        CallcenterException ex = assertThrows(CallcenterException.class, () -> create(flow));
        assertTrue(ex.getMessage().contains("流程存在环路"), "错误信息应指出环路：" + ex.getMessage());
        assertTrue(ex.getMessage().contains("a -> b -> a"), "错误信息应给出环路径：" + ex.getMessage());
    }

    @Test
    void create_shouldRejectSelfCycle() {
        ArrayNode flow = flow(
                node("s1", "start", "a"),
                node("a", "answer", "a"));

        CallcenterException ex = assertThrows(CallcenterException.class, () -> create(flow));
        assertTrue(ex.getMessage().contains("流程存在环路"), "错误信息应指出环路：" + ex.getMessage());
        assertTrue(ex.getMessage().contains("a -> a"), "错误信息应给出自环路径：" + ex.getMessage());
    }

    @Test
    void create_shouldRejectCycleThroughBranchField() {
        // condition 分支内的 nextNode 指回条件节点自身，走的是分支边而非顶层 nextNode
        ObjectNode condition = node("c1", "condition", null);
        ArrayNode conditions = objectMapper.createArrayNode();
        ObjectNode branch = objectMapper.createObjectNode();
        branch.put("nextNode", "c1");
        conditions.add(branch);
        condition.set("conditions", conditions);

        ArrayNode flow = flow(
                node("s1", "start", "c1"),
                condition,
                node("a", "answer", "end"));

        CallcenterException ex = assertThrows(CallcenterException.class, () -> create(flow));
        assertTrue(ex.getMessage().contains("流程存在环路"), "分支字段成环也应被拒：" + ex.getMessage());
    }

    @Test
    void create_shouldPassAcyclicFlow() {
        ArrayNode flow = flow(
                node("s1", "start", "a"),
                node("a", "answer", "end"));

        doReturn(true).when(callRouteDao).save(any(CallRouteDO.class));

        assertDoesNotThrow(() -> create(flow));
        verify(callRouteDao).save(any(CallRouteDO.class));
        verify(mapper).updateFlowText(any(), anyString());
    }

    private Long create(JsonNode flow) {
        IvrFlowSaveVO saveVO = new IvrFlowSaveVO();
        saveVO.setRouteCode("T14-CYCLE-" + System.nanoTime());
        saveVO.setRouteName("环检测用例");
        saveVO.setProcess(1);
        saveVO.setFlow(flow);
        return service.create(saveVO);
    }

    private ArrayNode flow(ObjectNode... nodes) {
        ArrayNode array = objectMapper.createArrayNode();
        for (ObjectNode node : nodes) {
            array.add(node);
        }
        return array;
    }

    private ObjectNode node(String code, String type, String nextNode) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("code", code);
        node.put("name", "节点-" + code);
        node.put("type", type);
        if (nextNode != null) {
            node.put("nextNode", nextNode);
        }
        return node;
    }
}
