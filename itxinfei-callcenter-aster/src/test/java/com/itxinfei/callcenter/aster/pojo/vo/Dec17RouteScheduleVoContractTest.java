package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.ScheduleTypeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteVO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleVO;
import com.itxinfei.callcenter.aster.service.impl.CallRouteServiceImpl;
import com.itxinfei.callcenter.aster.service.impl.CallScheduleServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 出参契约：号码路由与日程改造后，出参不得再带基类内部字段。
 *
 * <p>路由与日程原来直接返回实体（{@code /route/page}、{@code /route/{id}}、{@code /route/match}、
 * {@code /schedule/page}、{@code /schedule/list}），租户、创建人、更新人、删除时间等内部口径一并外泄；
 * 本测试钉住新 VO 的字段白名单与映射行为。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17RouteScheduleVoContractTest {

    /**
     * 基类 TenantEntity 上属于「内部口径」的字段，一律不得出现在对外出参里。
     */
    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "updateUser", "updateTime", "deleteTime", "params"
    };

    /** 路由出参的白名单字段 */
    private static final String[] ROUTE_KEYS = {
            "id", "name", "routeNum", "type", "level", "scheduleId",
            "routeType", "routeValue", "description", "enabled"
    };

    /** 日程出参的白名单字段 */
    private static final String[] SCHEDULE_KEYS = {
            "id", "name", "level", "type", "startDay", "endDay",
            "startTime", "endTime", "workCycle", "enabled"
    };

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void routeVONeverLeaksTenantInternals() throws Exception {
        RouteVO vo = new RouteVO();
        vo.setId(1L);
        vo.setName("销售组");
        vo.setRouteNum("^027123456$");
        vo.setType(CallRouteDirectionEnum.INBOUND);
        vo.setLevel(5);
        vo.setScheduleId(7L);
        vo.setRouteType(CallRouteTargetEnum.SKILL_GROUP);
        vo.setRouteValue("5");
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("路由", json.writeValueAsString(vo), ROUTE_KEYS);
    }

    @Test
    void scheduleVONeverLeaksTenantInternals() throws Exception {
        ScheduleVO vo = new ScheduleVO();
        vo.setId(1L);
        vo.setName("工作时间");
        vo.setLevel(0);
        vo.setType(ScheduleTypeEnum.RELATIVE);
        vo.setStartDay("2026-12-01");
        vo.setEndDay("2026-12-31");
        vo.setStartTime("09:00:00");
        vo.setEndTime("18:00:00");
        vo.setWorkCycle("1,2,3,4,5");
        vo.setEnabled(Boolean.TRUE);

        assertKeysAndNoInternals("日程", json.writeValueAsString(vo), SCHEDULE_KEYS);
    }

    /** 映射转换：业务字段与枚举口径都不丢，枚举仍是数字而不是名字 */
    @Test
    void mappingKeepsBusinessFieldsAndEnumValue() {
        CallRouteServiceImpl routeService = new CallRouteServiceImpl(
                null, null, null, null, null, null, null, null);
        CallRouteDO route = new CallRouteDO()
                .setId(1L)
                .setName("销售组")
                .setRouteNum("^027123456$")
                .setType(CallRouteDirectionEnum.OUTBOUND)
                .setLevel(5)
                .setScheduleId(7L)
                .setRouteType(CallRouteTargetEnum.OUTBOUND)
                .setRouteValue("trunk_9")
                .setEnabled(Boolean.TRUE);
        RouteVO routeVO = (RouteVO) ReflectionTestUtils.invokeMethod(routeService, "toVO", route);

        assertEquals(Long.valueOf(1L), routeVO.getId());
        assertEquals("^027123456$", routeVO.getRouteNum());
        assertEquals(CallRouteDirectionEnum.OUTBOUND, routeVO.getType(), "方向要保留枚举语义");
        assertEquals(CallRouteTargetEnum.OUTBOUND, routeVO.getRouteType(), "目标类型要保留枚举语义");
        assertEquals(Integer.valueOf(5), routeVO.getLevel());
        assertEquals(Long.valueOf(7L), routeVO.getScheduleId());
        assertFalse(hasDeclaredField(RouteVO.class, "customerId"));
        try {
            String body = json.writeValueAsString(routeVO);
            assertTrue(body.contains("\"type\":2"), "方向枚举应序列化成数字 2，实际：" + body);
            assertTrue(body.contains("\"routeType\":2"), "目标类型枚举应序列化成数字 2，实际：" + body);
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }

        CallScheduleServiceImpl scheduleService = new CallScheduleServiceImpl(null, null);
        CallScheduleDO schedule = new CallScheduleDO()
                .setId(2L)
                .setName("工作时间")
                .setLevel(0)
                .setType(ScheduleTypeEnum.FIXED)
                .setStartDay("2026-12-01")
                .setEndDay("2026-12-31")
                .setStartTime("09:00:00")
                .setEndTime("18:00:00")
                .setWorkCycle("1,2,3,4,5")
                .setEnabled(Boolean.TRUE);
        ScheduleVO scheduleVO = (ScheduleVO) ReflectionTestUtils.invokeMethod(scheduleService, "toVO", schedule);

        assertEquals(Long.valueOf(2L), scheduleVO.getId());
        assertEquals("工作时间", scheduleVO.getName());
        assertEquals(ScheduleTypeEnum.FIXED, scheduleVO.getType());
        assertEquals("1,2,3,4,5", scheduleVO.getWorkCycle());
        assertFalse(hasDeclaredField(ScheduleVO.class, "customerId"));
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
