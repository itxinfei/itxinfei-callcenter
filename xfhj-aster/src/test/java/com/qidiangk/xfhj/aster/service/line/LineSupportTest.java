package com.qidiangk.xfhj.aster.service.line;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 线路层公共入参规则的契约测试：号码格式与干跑语义只能有一套标准。
 *
 * @author 心飞
 */
class LineSupportTest {

    @Test
    void acceptsOnlyConfiguredNumberCharactersAndLength() {
        assertTrue(LineSupport.isNumber("12"));
        assertTrue(LineSupport.isNumber("400000001"));
        assertTrue(LineSupport.isNumber("+8613800138000"));
        assertTrue(LineSupport.isNumber("*61#"));
        assertFalse(LineSupport.isNumber(null));
        assertFalse(LineSupport.isNumber(""));
        assertFalse(LineSupport.isNumber("1"));
        assertFalse(LineSupport.isNumber("bad number!"));
        assertFalse(LineSupport.isNumber("123456789012345678901234567890123"));
    }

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
