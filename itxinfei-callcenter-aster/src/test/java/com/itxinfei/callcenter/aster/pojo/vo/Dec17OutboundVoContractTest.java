package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.TaskStartWayEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskCallDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskLineDao;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundTaskAdminMapper;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutTaskVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.aster.service.ICallTrunkService;
import com.itxinfei.callcenter.aster.service.impl.OutboundTaskServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：外呼任务详情改造后，出参不得再带基类内部字段。
 *
 * <p>本批覆盖 {@code GET /outbound/{id}} 与 {@code GET /outbound/trunk/list}
 * 两个原来裸返实体的接口。</p>
 *
 * <p>审计字段口径：{@code createTime} 在列表页与 {@code OutboundTaskPageVO} 已暴露，按白名单保留；
 * {@code tenantCode}/{@code createOrg}/{@code createUser}/{@code updateUser}/{@code updateTime}/
 * {@code deleteTime}/{@code params} 一律不出。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class Dec17OutboundVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "createUser", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 外呼任务详情出参的白名单字段 */
    private static final String[] OUT_TASK_KEYS = {
            "id", "name", "priorities", "restSeconds", "startWay", "startDate", "times", "weeks",
            "isWeekend", "weekendTimes", "robotNum", "pacingEnabled", "agentRouteId", "lineId",
            "isReCall", "reCallStatus", "reCallNum", "reCallMinutes", "reCallPolicy", "isDuplicates",
            "status", "autoStarted", "lineIds", "lineConcurrency", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Mock
    private OutTaskCallDao outTaskCallDao;
    @Mock
    private OutTaskDao outTaskDao;
    @Mock
    private CallTrunkDao callTrunkDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private CallDncDao callDncDao;
    @Mock
    private OutboundStatsMapper outboundStatsMapper;
    @Mock
    private OutboundTaskAdminMapper outboundTaskAdminMapper;
    @Mock
    private OutTaskLineDao outTaskLineDao;
    @Mock
    private ICallTrunkService callTrunkService;

    @InjectMocks
    private OutboundTaskServiceImpl service;

    @Test
    void outTaskVONeverLeaksTenantInternals() throws Exception {
        OutTaskVO vo = new OutTaskVO();
        vo.setId(1L);
        vo.setName("双十二回访");
        vo.setPriorities(10);
        vo.setRestSeconds(30);
        vo.setStartWay(TaskStartWayEnum.TIMING);
        vo.setStartDate(LocalDate.of(2026, 12, 27));
        vo.setTimes(List.of("09:00~12:00", "13:00~18:00"));
        vo.setWeeks(List.of(1, 2, 3, 4, 5));
        vo.setIsWeekend(Boolean.TRUE);
        vo.setWeekendTimes(List.of("10:00~12:00"));
        vo.setRobotNum(8);
        vo.setPacingEnabled(Boolean.FALSE);
        vo.setAgentRouteId(3L);
        vo.setLineId("trunk_1");
        vo.setIsReCall(Boolean.TRUE);
        vo.setReCallStatus(List.of(1001, 1002));
        vo.setReCallNum(3);
        vo.setReCallMinutes(15);
        vo.setReCallPolicy("[{\"result\":1001,\"times\":3,\"minutes\":15}]");
        vo.setIsDuplicates(Boolean.TRUE);
        vo.setStatus(TaskStatusEnum.ENABLE);
        vo.setAutoStarted(Boolean.TRUE);
        vo.setLineIds(List.of("trunk_1", "trunk_2"));
        vo.setLineConcurrency(Map.of("trunk_1", 5, "trunk_2", 3));
        vo.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));

        assertKeysAndNoInternals("外呼任务详情", json.writeValueAsString(vo), OUT_TASK_KEYS);
    }

    /** 枚举照抄实体的 @JsonValue，对外仍是数字；线路池、重呼策略等配置数据不掩码 */
    @Test
    void enumKeepsNumericContractAndConfigKeptRaw() throws Exception {
        OutTaskVO vo = new OutTaskVO();
        vo.setStartWay(TaskStartWayEnum.TIMING);
        vo.setStatus(TaskStatusEnum.ENABLE);
        vo.setLineId("trunk_1");
        vo.setReCallPolicy("[{\"result\":1001,\"times\":3,\"minutes\":15}]");

        var node = json.readTree(json.writeValueAsString(vo));
        assertEquals(2, node.get("startWay").intValue(), "启动方式必须是数字口径");
        assertEquals(1, node.get("status").intValue(), "任务状态必须是数字口径");
        assertTrue(node.get("lineId").stringValue().startsWith("trunk_"), "线路端点标识原样返回");
        assertTrue(node.get("reCallPolicy").stringValue().contains("1001"), "分级重呼策略 JSON 不能丢");
    }

    /** 映射转换：详情出参要完整保住列表/编辑要用的字段，且不出基类内部口径 */
    @Test
    void mappingKeepsBusinessFieldsOnly() {
        Map<String, Integer> limits = new LinkedHashMap<>();
        limits.put("trunk_1", 5);
        OutTaskDO task = new OutTaskDO();
        task.setId(1L);
        task.setName("双十二回访");
        task.setStartWay(TaskStartWayEnum.MANUALLY);
        task.setStatus(TaskStatusEnum.DISABLE);
        task.setTimes(List.of("09:00~12:00"));
        task.setWeeks(List.of(1, 2, 3));
        task.setLineIds(List.of("trunk_1"));
        task.setLineConcurrency(limits);
        task.setReCallPolicy("[{\"result\":1001,\"times\":3,\"minutes\":15}]");
        // createTime 是基类字段，继承来的 setter 视实体是否链式而定，统一拆开写避免类型丢失
        task.setCreateTime(LocalDateTime.of(2026, 12, 26, 18, 0));

        OutTaskVO vo = (OutTaskVO) ReflectionTestUtils.invokeMethod(service, "toVO", task);

        assertEquals("双十二回访", vo.getName());
        assertEquals(TaskStartWayEnum.MANUALLY, vo.getStartWay(), "启动方式枚举语义不能丢");
        assertEquals(TaskStatusEnum.DISABLE, vo.getStatus(), "任务状态枚举语义不能丢");
        assertEquals(List.of("09:00~12:00"), vo.getTimes(), "拨打时间段不能丢");
        assertEquals(List.of(1, 2, 3), vo.getWeeks(), "拨打星期不能丢");
        assertEquals(List.of("trunk_1"), vo.getLineIds(), "线路池不能丢");
        assertEquals(Integer.valueOf(5), vo.getLineConcurrency().get("trunk_1"), "线路并发上限不能丢");
        assertTrue(vo.getReCallPolicy().contains("1001"), "分级重呼策略不能丢");
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 0), vo.getCreateTime(), "创建时间不能丢");

        // 可选线路复用 TrunkVO：带派生端点、不带认证密码，也不带基类内部字段
        assertFalse(hasDeclaredField(TrunkVO.class, "password"), "中继出参不回显认证密码");
        assertTrue(hasDeclaredField(TrunkVO.class, "endpoint"), "中继出参要有派生端点标识");
        for (String field : INTERNAL_FIELDS) {
            assertFalse(hasDeclaredField(TrunkVO.class, field), "中继出参不应包含基类内部字段 " + field);
        }
    }

    private boolean hasDeclaredField(Class<?> type, String name) {
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (field.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private void assertKeysAndNoInternals(String domain, String body, String[] whitelist) throws Exception {
        var node = json.readTree(body);
        List<String> actualKeys = new ArrayList<>(node.propertyNames());
        assertEquals(Set.of(whitelist), Set.copyOf(actualKeys),
                domain + "出参字段集必须与 VO 声明一致（多出的字段多为基类内部口径泄漏），实际：" + actualKeys);
        for (String field : INTERNAL_FIELDS) {
            assertFalse(body.contains("\"" + field + "\""),
                    domain + "出参不应包含基类内部字段 " + field + "，实际响应：" + body);
        }
    }
}
