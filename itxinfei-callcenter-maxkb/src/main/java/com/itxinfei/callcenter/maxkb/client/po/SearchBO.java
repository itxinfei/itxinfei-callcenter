package com.itxinfei.callcenter.maxkb.client.po;

import cn.hutool.core.bean.BeanUtil;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 公共转换类
 *
 * @author itxinfei（心飞为你飞）
 */
public class SearchBO implements Serializable {

    public Map<String, Object> toMap() {
        return BeanUtil.beanToMap(this, true, true);
    }

}
