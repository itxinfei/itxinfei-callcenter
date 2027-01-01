package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.system.api.tenant.TenantDeleteGuard;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

import javax.sql.DataSource;
import java.util.Collection;
import java.util.Objects;

/**
 * 呼叫中心租户删除守卫：平台删除租户前确认业务资源已清空。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class TenantBusinessDataGuard implements TenantDeleteGuard {

    private static final String COUNT_SQL = """
            SELECT
                (SELECT COUNT(*) FROM call_seat WHERE tenant_code = ? AND delete_time = 0)
              + (SELECT COUNT(*) FROM call_skill_group WHERE tenant_code = ? AND delete_time = 0)
              + (SELECT COUNT(*) FROM call_did WHERE tenant_code = ? AND delete_time = 0)
              + (SELECT COUNT(*) FROM call_trunk WHERE tenant_code = ? AND delete_time = 0)
            """;

    private final JdbcTemplate jdbcTemplate;

    public TenantBusinessDataGuard(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Override
    public void assertDeletable(Collection<String> tenantCodes) {
        if (Fc.isNull(tenantCodes) || tenantCodes.isEmpty()) {
            return;
        }
        tenantCodes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(Fc::isNotBlank)
                .distinct()
                .forEach(this::assertTenantDeletable);
    }

    private void assertTenantDeletable(String tenantCode) {
        Long count = jdbcTemplate.queryForObject(COUNT_SQL, Long.class,
                tenantCode, tenantCode, tenantCode, tenantCode);
        long usage = Fc.toLong(count);
        CallcenterAssert.isTrue(usage == 0, CallcenterError.Business,
                "租户 " + tenantCode + " 仍有 " + usage + " 项业务数据（坐席/技能组/DID/中继），请先清理再删除");
    }
}
