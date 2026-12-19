package com.itxinfei.callcenter.platform.constants;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.core.util.ReflectUtil;
import com.itxinfei.callcenter.platform.util.ClassUtil;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Set;

/**
 * 日志服务名常量契约，语义同 {@link ClientNameConstant}。
 * <p>
 * 由 jpower {@code top.jpower.core.exception.enums.constants.LogConstant} 内化而来。
 *
 * @author itxinfei
 * @date 2024/4/30 4:38 PM
 */
public interface LogConstant {

    String ITXINFEI_CALLCENTER_LOG = "itxinfei-callcenter-log";

    static LogConstant getInstance(){
        Set<Class<?>> set = ClassUtil.scanPackageBySuper(StringPool.EMPTY, LogConstant.class);
        if (Fc.isEmpty(set)){
            return new LogConstant() {};
        }

        return set.stream().map(clz->{
            try {
                return (LogConstant) ReflectUtil.newInstance(clz);
            } catch (UtilException e){
                return null;
            }
        }).filter(Fc::notNull).findFirst().get();
    }

    default String getCallcenterLog() {
        return ITXINFEI_CALLCENTER_LOG;
    }
}
