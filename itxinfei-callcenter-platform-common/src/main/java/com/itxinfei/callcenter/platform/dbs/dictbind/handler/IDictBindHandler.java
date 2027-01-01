package com.itxinfei.callcenter.platform.dbs.dictbind.handler;

import org.apache.ibatis.reflection.MetaObject;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

/**
 * @Au itxinfei（心飞为你飞）
 * @Date 2021/11/16 0016 0:56
 */
public interface IDictBindHandler {

    /**
     * 绑定字典
     * @author itxinfei（心飞为你飞）
     * @param dict 字典注解
     * @param fieldValue 字段值
     * @param metaObject MetaObject对象
     */
    void setMetaObject(Dict dict, String fieldName, Object fieldValue, MetaObject metaObject);
}
