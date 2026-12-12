package com.itxinfei.callcenter.common.validated;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 非空分割校验器：value 为空白直接不通过；按分隔符切开后有内容才通过。
 */
class NotBlankSpiltValidatorTest {

    private final NotBlankSpiltValidator validator = new NotBlankSpiltValidator();

    private void init(String split) {
        NotBlankSpilt annotation = mock(NotBlankSpilt.class);
        when(annotation.split()).thenReturn(split);
        validator.initialize(annotation);
    }

    @Test
    void blankValueFails() {
        init(",");
        assertFalse(validator.isValid(null, null));
        assertFalse(validator.isValid("", null));
        assertFalse(validator.isValid("   ", null));
    }

    @Test
    void nonBlankValuePasses() {
        init(",");
        assertTrue(validator.isValid("a", null));
        assertTrue(validator.isValid("a,b,c", null));
        assertTrue(validator.isValid("13800138000", null));
    }

    @Test
    void customSplitIsUsed() {
        init("|");
        assertTrue(validator.isValid("a|b", null), "按 | 切分应拿到两段");
        // 只含默认逗号、不含 | 时整体仍是一段非空内容，也应通过
        assertTrue(validator.isValid("a,b", null));
    }
}
