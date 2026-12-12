package com.itxinfei.callcenter.platform;

import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 平台语义层冒烟测试：确认内化后的 R、断言、Fc 行为与 jpower 原实现一致。
 * 该模块不依赖任何 jpower 包，测试通过即证明这 19 个类可独立承载。
 */
class PlatformCommonSmokeTest {

    @Test
    void ok() {
        R<String> r = R.ok("操作成功", "payload");
        assertEquals(200, r.getCode());
        assertTrue(r.isStatus());
        assertEquals("操作成功", r.getMessage());
        assertEquals("payload", r.getData());
    }

    @Test
    void fail() {
        R<String> r = R.fail("余额不足");
        assertEquals(505, r.getCode());
        assertFalse(r.isStatus());
        assertEquals("余额不足", r.getMessage());
    }

    @Test
    void assertExceptionCarriesFormattedMessageAndCode() {
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> CallcenterAssert.isTrue(false, CallcenterError.Business, "订单不存在"));
        assertEquals(300, ex.getCode());
        assertEquals("订单不存在", ex.getMessage());
        assertInstanceOf(CallcenterException.class, ex);
    }

    @Test
    void assertPassesWhenExpressionTrue() {
        CallcenterAssert.isTrue(true, CallcenterError.Business, "不会触发");
    }

    @Test
    void fcBlankAndDefaultValue() {
        assertTrue(Fc.isBlank("   "));
        assertFalse(Fc.isBlank("x"));
        assertEquals("d", Fc.toStr(null, "d"));
        assertEquals("1", Fc.toStr(1, "d"));
    }
}
