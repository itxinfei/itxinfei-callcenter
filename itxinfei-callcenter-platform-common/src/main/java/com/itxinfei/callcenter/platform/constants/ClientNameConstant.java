package com.itxinfei.callcenter.platform.constants;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.core.util.ReflectUtil;
import com.itxinfei.callcenter.platform.util.ClassUtil;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Set;

/**
 * 服务名常量契约：各服务提供自己的实现（如 AppConstant），
 * 其他模块通过 {@link #getInstance()} 扫描拿到服务名。
 * <p>
 * 由 jpower {@code com.itxinfei.callcenter.platform.constants.ClientNameConstant} 内化而来。
 *
 * @author itxinfei
 * @date 2024/4/30 5:03 PM
 */
public interface ClientNameConstant {

    String ITXINFEI_CALLCENTER_SYSTEM = "itxinfei-callcenter-system";

    static ClientNameConstant getInstance(){
        Set<Class<?>> set = ClassUtil.scanPackageBySuper(StringPool.EMPTY, ClientNameConstant.class);
        if (Fc.isEmpty(set)){
            return new ClientNameConstant() {};
        }

        return set.stream().map(clz->{
            try {
                return (ClientNameConstant) ReflectUtil.newInstance(clz);
            } catch (UtilException e){
                return null;
            }
        }).filter(Fc::notNull).findFirst().get();
    }

    default String getCallcenterSystem() {
        return ITXINFEI_CALLCENTER_SYSTEM;
    }

}
