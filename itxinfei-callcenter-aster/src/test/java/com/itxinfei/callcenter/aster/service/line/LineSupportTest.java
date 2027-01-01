package com.itxinfei.callcenter.aster.service.line;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 线路层公共入参处理的契约测试：空值归一与干跑语义只能有一套标准。
 *
 * @author itxinfei（心飞为你飞）
 */
class LineSupportTest {

    @Test
    void blanksBecomeNull() {
        assertNull(LineSupport.trimToNull(null));
        assertNull(LineSupport.trimToNull("   "));
        assertEquals("13800138000", LineSupport.trimToNull(" 13800138000 "));
    }

    @Test
    void onlyExplicitFalseLeavesDryRun() {
        assertTrue(LineSupport.dryRun(null));
        assertTrue(LineSupport.dryRun(Boolean.TRUE));
        assertFalse(LineSupport.dryRun(Boolean.FALSE));
    }
}
