package com.itxinfei.callcenter.platform.log.boolex;

import ch.qos.logback.core.boolex.PropertyConditionBase;
import cn.hutool.core.util.StrUtil;

/**
 * logback <if> 条件：判断上下文中某属性是否包含给定值。
 *
 * @author itxinfei（心飞为你飞）
 */
public class PropertyContainsCondition extends PropertyConditionBase {

    private String key;

    private String value;

    public void setKey(String key) {
        this.key = key;
    }

    public void setValue(String value) {
        this.value = value;
    }

    @Override
    public void start() {
        if (key == null) {
            addError("In PropertyContainsCondition 'key' parameter cannot be null");
            return;
        }
        if (value == null) {
            addError("In PropertyContainsCondition 'value' parameter cannot be null");
            return;
        }
        super.start();
    }

    @Override
    public boolean evaluate() {
        if (key == null) {
            addError("key cannot be null");
            return false;
        }
        String property = p(key);
        return StrUtil.contains(property, value);
    }
}
