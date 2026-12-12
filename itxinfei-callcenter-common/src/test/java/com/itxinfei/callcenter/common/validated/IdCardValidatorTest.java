package com.itxinfei.callcenter.common.validated;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 身份证校验器：空值放行（由 @NotBlank 等注解把null/空串），非空走 GB11643 校验。
 */
class IdCardValidatorTest {

    private final IdCardValidator validator = new IdCardValidator();

    @Test
    void blankValuePassesWithoutFormatCheck() {
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid("", null));
        assertTrue(validator.isValid("   ", null));
    }

    @Test
    void wellFormedCitizenIdPasses() {
        // 前 17 位自拟，第 18 位按 GB11643 MOD11-2 算法算出（仅为格式合法，不对应真实人）
        assertTrue(validator.isValid("110101199003077758", null));
    }

    @Test
    void malformedIdFails() {
        assertFalse(validator.isValid("11010119900307775X", null), "末位校验码错误必须拦下");
        assertFalse(validator.isValid("11010119900307775", null), "17 位长度不足");
        assertFalse(validator.isValid("1101011990030777589", null), "19 位超长");
        assertFalse(validator.isValid("abcdefghijklmnopqr", null), "全字母");
    }
}
