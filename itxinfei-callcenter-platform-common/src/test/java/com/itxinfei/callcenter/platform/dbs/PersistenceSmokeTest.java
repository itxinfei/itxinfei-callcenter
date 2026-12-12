package com.itxinfei.callcenter.platform.dbs;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.XssInjectionUtil;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 持久层语义冒烟测试：只验证与原实现等价的行为，不依赖数据库。
 */
class PersistenceSmokeTest {

    @Test
    void tenantEntityKeepsTenantCodeAndBaseFields() {
        TenantEntity entity = new TenantEntity();
        entity.setTenantCode("T100");
        entity.setCreateUser(7L);

        assertEquals("T100", entity.getTenantCode());
        assertEquals(7L, entity.getCreateUser());
        assertNotNull(entity.getParams(), "BaseEntity 的 params 必须默认初始化，否则前端过参会 NPE");
    }

    @Test
    void wrappersTranslateHumpAndSuffixIntoCondition() {
        QueryWrapper wrapper = Wrappers.getQueryWrapper(Map.of("userName_eq", "itxinfei-callcenter"));
        String condition = wrapper.toSQL();
        assertTrue(condition.contains("user_name"),
                "带 _eq 后缀的驼峰参数应被解析为 user_name 等值条件，实际条件为: " + condition);
    }

    @Test
    void xssFilterRemovesOrKeyword() {
        assertEquals("11=1", XssInjectionUtil.filter("1 or 1=1"));
        assertEquals("", XssInjectionUtil.filter("   "));
    }
}
