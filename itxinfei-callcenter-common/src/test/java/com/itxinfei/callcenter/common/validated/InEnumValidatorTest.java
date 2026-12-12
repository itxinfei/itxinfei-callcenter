package com.itxinfei.callcenter.common.validated;

import com.itxinfei.callcenter.common.enums.ArrayValuable;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 单值枚举校验器：null 放行；命中枚举值通过；未命中走自定义错误提示。
 */
class InEnumValidatorTest {

    /** 测试用枚举：array() 返回允许值集合 */
    enum Level implements ArrayValuable<Integer> {
        LOW(1), HIGH(2);

        private final Integer value;

        Level(Integer value) {
            this.value = value;
        }

        @Override
        public Integer[] array() {
            return new Integer[]{LOW.value, HIGH.value};
        }
    }

    private InEnum annotation() {
        InEnum annotation = mock(InEnum.class);
        when(annotation.value()).thenReturn((Class) Level.class);
        return annotation;
    }

    private ConstraintValidatorContext context() {
        var context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);
        when(context.getDefaultConstraintMessageTemplate()).thenReturn("必须在指定范围 {value}");
        return context;
    }

    @Test
    void nullValuePassesWithoutTouchingContext() {
        InEnumValidator validator = new InEnumValidator();
        validator.initialize(annotation());
        assertTrue(validator.isValid(null, null));
    }

    @Test
    void containedValuePasses() {
        InEnumValidator validator = new InEnumValidator();
        validator.initialize(annotation());
        assertTrue(validator.isValid(1, context()));
        assertTrue(validator.isValid(2, context()));
    }

    @Test
    void valueOutsideEnumFailsWithCustomMessage() {
        InEnumValidator validator = new InEnumValidator();
        validator.initialize(annotation());
        assertFalse(validator.isValid(9, context()));
    }
}
