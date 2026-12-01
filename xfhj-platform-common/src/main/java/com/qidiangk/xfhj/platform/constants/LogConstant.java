package com.qidiangk.xfhj.platform.constants;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.core.util.ReflectUtil;
import com.qidiangk.xfhj.platform.util.ClassUtil;
import com.qidiangk.xfhj.platform.util.Fc;

import java.util.Set;

/**
 * 日志服务名常量契约，语义同 {@link ClientNameConstant}。
 * <p>
 * 由 jpower {@code top.jpower.core.exception.enums.constants.LogConstant} 内化而来。
 *
 * @author mr.g
 * @date 2024/4/30 4:38 PM
 */
public interface LogConstant {

    String JPOWER_LOG = "jpower-log";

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

    default String getJpowerLog() {
        return JPOWER_LOG;
    }
}
