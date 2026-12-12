package com.itxinfei.callcenter.aster.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeRulesTest {

    @Test
    void acceptsSnakeCode() {
        assertTrue(CodeRules.isSnake("a"));
        assertTrue(CodeRules.isSnake("kb_refund"));
        assertTrue(CodeRules.isSnake("query_order_v2"));
        assertTrue(CodeRules.isSnake("a".repeat(CodeRules.MAX_SNAKE_LENGTH)));
    }

    @Test
    void rejectsInvalidCode() {
        assertFalse(CodeRules.isSnake(null));
        assertFalse(CodeRules.isSnake(""));
        assertFalse(CodeRules.isSnake("Kb_Refund"));
        assertFalse(CodeRules.isSnake("1abc"));
        assertFalse(CodeRules.isSnake("_abc"));
        assertFalse(CodeRules.isSnake("kb-refund"));
        assertFalse(CodeRules.isSnake("kb refund"));
        assertFalse(CodeRules.isSnake("a".repeat(CodeRules.MAX_SNAKE_LENGTH + 1)));
    }
}
