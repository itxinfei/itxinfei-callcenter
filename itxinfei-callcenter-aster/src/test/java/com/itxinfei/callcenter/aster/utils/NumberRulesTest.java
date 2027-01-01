package com.itxinfei.callcenter.aster.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 号码规则的契约测试：DID、号码池、中继、线路层、分机必须共用同一套宽严标准。
 *
 * @author itxinfei（心飞为你飞）
 */
class NumberRulesTest {

    @Test
    void dialableAcceptsOnlyConfiguredCharactersAndLength() {
        assertTrue(NumberRules.isDialable("12"));
        assertTrue(NumberRules.isDialable("400000001"));
        assertTrue(NumberRules.isDialable("+8613800138000"));
        assertTrue(NumberRules.isDialable("*61#"));
        assertFalse(NumberRules.isDialable(null));
        assertFalse(NumberRules.isDialable(""));
        assertFalse(NumberRules.isDialable("1"));
        assertFalse(NumberRules.isDialable("bad number!"));
        assertFalse(NumberRules.isDialable("123456789012345678901234567890123"));
    }

    @Test
    void extensionAcceptsOnlyTwoToSixteenDigits() {
        assertTrue(NumberRules.isExtension("10"));
        assertTrue(NumberRules.isExtension("8001"));
        assertTrue(NumberRules.isExtension("1234567890123456"));
        assertFalse(NumberRules.isExtension(null));
        assertFalse(NumberRules.isExtension("1"));
        assertFalse(NumberRules.isExtension("12345678901234567"));
        assertFalse(NumberRules.isExtension("80a1"));
        assertFalse(NumberRules.isExtension("+8001"));
    }
}
