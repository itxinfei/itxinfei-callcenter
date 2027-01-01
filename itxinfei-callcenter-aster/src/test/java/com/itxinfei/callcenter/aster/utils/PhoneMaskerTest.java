package com.itxinfei.callcenter.aster.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 号码脱敏口径：明文权限与否都只走 {@link PhoneMasker#maskUnless} 一个入口。
 *
 * @author itxinfei（心飞为你飞）
 */
class PhoneMaskerTest {

    @Test
    void maskUnlessKeepsFullNumberWhenPlainAllowed() {
        assertThat(PhoneMasker.maskUnless("13800001234", true)).isEqualTo("13800001234");
    }

    @Test
    void maskUnlessMasksByDefault() {
        assertThat(PhoneMasker.maskUnless("13800001234", false)).isEqualTo("138****1234");
    }

    @Test
    void maskUnlessHandlesBlankWithoutNpe() {
        assertThat(PhoneMasker.maskUnless(null, false)).isEmpty();
        assertThat(PhoneMasker.maskUnless("  ", false)).isEmpty();
        assertThat(PhoneMasker.maskUnless(null, true)).isEmpty();
    }

    @Test
    void maskShrinksShortNumbersInsteadOfPretending() {
        assertThat(PhoneMasker.mask("12345")).isEqualTo("1***5");
        assertThat(PhoneMasker.mask("123")).isEqualTo("***");
    }
}
