package com.itxinfei.callcenter.platform.dbs.tenant;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D-T9-01 回归：租户编码生成口径与平台后台「6 位数字」校验对齐。
 *
 * @author itxinfei（心飞为你飞）
 */
class TenantConstantTest {

    @Test
    void tenantCode_isSixDigits() {
        for (int i = 0; i < 20; i++) {
            String code = TenantConstant.tenantCode(List.of());
            assertTrue(code.matches("[0-9]{6}"), "应为 6 位数字，实际: " + code);
        }
    }

    @Test
    void tenantCode_avoidsExisting() {
        String generated = TenantConstant.tenantCode(List.of("123456"));
        assertTrue(generated.matches("[0-9]{6}"));
        assertNotEquals("123456", generated, "撞到已有编码应重新生成");
    }
}
