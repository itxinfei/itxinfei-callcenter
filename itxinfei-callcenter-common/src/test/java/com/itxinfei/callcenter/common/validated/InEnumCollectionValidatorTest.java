package com.itxinfei.callcenter.common.validated;

import com.itxinfei.callcenter.common.enums.ArrayValuable;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 集合枚举校验器：null 放行；集合内每个元素都命中枚举值才通过。
 */
class InEnumCollectionValidatorTest {

    enum Status implements ArrayValuable<Integer> {
        ON(1), OFF(0);

        private final Integer value;

        Status(Integer value) {
            this.value = value;
        }

        @Override
        public Integer[] array() {
            return new Integer[]{ON.value, OFF.value};
        }
    }

    private InEnum annotation() {
        InEnum annotation = mock(InEnum.class);
        when(annotation.value()).thenReturn((Class) Status.class);
        return annotation;
    }

    private ConstraintValidatorContext context() {
        var context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);
        when(context.getDefaultConstraintMessageTemplate()).thenReturn("必须在指定范围 {value}");
        return context;
    }

    @Test
    void nullCollectionPasses() {
        InEnumCollectionValidator validator = new InEnumCollectionValidator();
        validator.initialize(annotation());
        assertTrue(validator.isValid(null, null));
    }

    @Test
    void allContainedValuesPass() {
        InEnumCollectionValidator validator = new InEnumCollectionValidator();
        validator.initialize(annotation());
        Collection<Integer> values = List.of(1, 0, 1);
        assertTrue(validator.isValid(values, context()));
    }

    @Test
    void collectionWithOutsideValueFails() {
        InEnumCollectionValidator validator = new InEnumCollectionValidator();
        validator.initialize(annotation());
        Collection<Integer> values = List.of(1, 5);
        assertFalse(validator.isValid(values, context()));
    }
}
