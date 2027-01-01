package com.itxinfei.callcenter.aster.pojo.vo;

import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 收尾·禁呼时段 + 拦截记录出参契约。
 *
 * <p>这两处是 DEC-17 全仓复扫（当时口径「控制器裸返 DO 归零」）之后新增功能带入的漏网：
 * {@code GET /quiet-period/list}、{@code GET /quiet-period/now} 与 {@code GET /intercept/page}
 * 直接返回 DO，基类内部字段（tenantCode/createOrg/deleteTime 等）会随响应外泄。
 * 本用例钉住：出参只含页面要用的白名单字段，且 ruleType 仍是枚举（序列化值不变）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17QuietInterceptVoContractTest {

    private static final String[] INTERNAL_FIELDS = {
            "tenantCode", "createOrg", "createUser", "updateUser", "deleteTime", "params"
    };

    private static final String[] QUIET_KEYS = {"id", "startTime", "endTime", "enabled", "createTime", "updateTime"};

    private static final String[] INTERCEPT_KEYS = {
            "id", "phone", "scene", "ruleType", "ruleLevel", "allowed", "reason",
            "operator", "taskId", "createTime"
    };

    private final ObjectMapper json = new ObjectMapper();

    private Set<String> keys(String body) throws Exception {
        return new HashSet<>(new ArrayList<>(json.readTree(body).propertyNames()));
    }

    @Test
    void 禁呼时段出参只含白名单字段() throws Exception {
        String body = json.writeValueAsString(new CallQuietPeriodVO());
        assertEquals(Set.of(QUIET_KEYS), keys(body));
        for (String field : INTERNAL_FIELDS) {
            assertTrue(!body.contains("\"" + field + "\""), "禁呼时段出参泄露基类字段：" + field);
        }
    }

    @Test
    void 拦截记录出参只含白名单字段() throws Exception {
        String body = json.writeValueAsString(new InterceptLogVO());
        assertEquals(Set.of(INTERCEPT_KEYS), keys(body));
        for (String field : INTERNAL_FIELDS) {
            assertTrue(!body.contains("\"" + field + "\""), "拦截记录出参泄露基类字段：" + field);
        }
    }

    @Test
    void 拦截记录规则类型保持枚举口径不变() throws Exception {
        InterceptLogVO vo = new InterceptLogVO();
        vo.setId(1L);
        vo.setRuleType(InterceptRuleEnum.QUIET_PERIOD);
        String body = json.writeValueAsString(vo);

        // 序列化值仍是枚举 value（QUIET_PERIOD），不能改成label或数字
        assertTrue(body.contains("\"ruleType\":\"QUIET_PERIOD\""), body);
        assertNotEquals("\"禁呼时段\"", body, "ruleType 不能改成中文 label");
        assertEquals(InterceptRuleEnum.class, InterceptLogVO.class.getDeclaredField("ruleType").getType(),
                "ruleType 字段类型必须与 DO 一致，不能换成字符串导致序列化变化");
    }
}
