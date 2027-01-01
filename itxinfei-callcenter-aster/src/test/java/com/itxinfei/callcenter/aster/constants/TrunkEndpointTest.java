package com.itxinfei.callcenter.aster.constants;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 中继端点标识规则的契约测试：所有调用方必须共用同一套宽严标准。
 *
 * @author itxinfei（心飞为你飞）
 */
class TrunkEndpointTest {

    @Test
    void generatesOnlyPositiveIds() {
        assertEquals("trunk_12", TrunkEndpoint.of(12L));
        assertNull(TrunkEndpoint.of(null));
        assertNull(TrunkEndpoint.of(0L));
        assertNull(TrunkEndpoint.of(-1L));
    }

    @Test
    void acceptsCanonicalEndpointOnly() {
        assertTrue(TrunkEndpoint.isValid("trunk_1"));
        assertTrue(TrunkEndpoint.isValid("trunk_123"));
        assertFalse(TrunkEndpoint.isValid(null));
        assertFalse(TrunkEndpoint.isValid("trunk_0"));
        assertFalse(TrunkEndpoint.isValid("trunk_01"));
        assertFalse(TrunkEndpoint.isValid("trunk_"));
        assertFalse(TrunkEndpoint.isValid("trunk_1a"));
        assertFalse(TrunkEndpoint.isValid("PJSIP/trunk_1"));
        assertFalse(TrunkEndpoint.isValid("trunk_99999999999999999999"));
    }

    @Test
    void parsesValidEndpointAndReturnsNullForInvalid() {
        assertEquals(12L, TrunkEndpoint.parse("trunk_12"));
        assertNull(TrunkEndpoint.parse("trunk_0"));
        assertNull(TrunkEndpoint.parse("trunk_01"));
        assertNull(TrunkEndpoint.parse("trunk_x"));
        assertNull(TrunkEndpoint.parse("trunk_99999999999999999999"));
        assertNull(TrunkEndpoint.parse(null));
    }
}
