package com.itxinfei.callcenter.common.validated;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.List;

/**
 * 字符串分割校验
 *
 * @author itxinfei（心飞为你飞）
 */
public class NotBlankSpiltValidator implements ConstraintValidator<NotBlankSpilt, String> {

    private NotBlankSpilt annotation;

    @Override
    public void initialize(NotBlankSpilt annotation) {
        this.annotation = annotation;
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (StrUtil.isBlank(value)) {
            return false;
        }

        List<String> values = StrUtil.split(value, annotation.split());

        return Fc.isNotEmpty(values);
    }

}
