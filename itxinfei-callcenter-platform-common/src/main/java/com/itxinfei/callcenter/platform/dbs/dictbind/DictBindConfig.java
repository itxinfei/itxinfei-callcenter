package com.itxinfei.callcenter.platform.dbs.dictbind;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.platform.dbs.config.interceptor.CallcenterMybatisInterceptor;
import com.itxinfei.callcenter.platform.dbs.dictbind.handler.IDictBindHandler;
import com.itxinfei.callcenter.platform.dbs.dictbind.interceptor.DictBindInterceptor;

/**
 * @Author 心飞为你飞
 * @Date 2021/11/16 0016 21:33
 */
@AutoConfiguration
@AutoConfigureBefore({CallcenterMybatisInterceptor.class})
@ConditionalOnProperty(value = {"itxinfei-callcenter.dictbind.enable"}, matchIfMissing = true)
@ConditionalOnBean(IDictBindHandler.class)
public class DictBindConfig {

    @Bean
    @ConditionalOnMissingBean({DictBindInterceptor.class})
    public DictBindInterceptor dictBindInterceptor(IDictBindHandler dictBindHandler) {
        DictBindInterceptor interceptor = new DictBindInterceptor();
        interceptor.setDictBindHandler(dictBindHandler);
        return interceptor;
    }

}
