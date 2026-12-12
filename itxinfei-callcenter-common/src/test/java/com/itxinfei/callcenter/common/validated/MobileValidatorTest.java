package com.itxinfei.callcenter.common.validated;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 手机号校验器：空值放行，非空走大陆手机号规则。
 */
class MobileValidatorTest {

    private final MobileValidator validator = new MobileValidator();

    @Test
    void blankValuePassesWithoutFormatCheck() {
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid("", null));
        assertTrue(validator.isValid("   ", null));
    }

    @Test
    void wellFormedMobilePasses() {
        assertTrue(validator.isValid("13800138000", null));
        assertTrue(validator.isValid("19912345678", null));
    }

    @Test
    void malformedMobileFails() {
        assertFalse(validator.isValid("1380013800", null), "10 位长度不足");
        assertFalse(validator.isValid("138001380001", null), "12 位超长");
        assertFalse(validator.isValid("23800138000", null), "非 1 开头");
        assertFalse(validator.isValid("138-0013-8000", null), "带分隔符");
        assertFalse(validator.isValid("abcdefghijk", null), "全字母");
    }
}
