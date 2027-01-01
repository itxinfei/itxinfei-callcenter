package com.itxinfei.callcenter.aster.service.line;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试模式归一化与白名单的契约测试。
 *
 * @author itxinfei（心飞为你飞）
 */
class LineTestModeTest {

    @Test
    void blankModeFallsBackToConnectivity() {
        assertEquals("connectivity", LineTestMode.normalize(null));
        assertEquals("connectivity", LineTestMode.normalize("   "));
    }

    @Test
    void modeIsTrimmedAndLoweredWithoutGuessingUnknownValues() {
        assertEquals("inbound", LineTestMode.normalize(" INBOUND "));
        assertEquals("real-call", LineTestMode.normalize(" Real-Call "));
    }

    @Test
    void onlyKnownModesAreSupported() {
        assertTrue(LineTestMode.supports("connectivity"));
        assertTrue(LineTestMode.supports("inbound"));
        assertTrue(LineTestMode.supports("outbound"));
        assertFalse(LineTestMode.supports("real-call"));
        assertFalse(LineTestMode.supports(null));
    }

    @Test
    void loweringIsLocaleIndependent() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("inbound", LineTestMode.normalize("INBOUND"));
        } finally {
            Locale.setDefault(original);
        }
    }
}
