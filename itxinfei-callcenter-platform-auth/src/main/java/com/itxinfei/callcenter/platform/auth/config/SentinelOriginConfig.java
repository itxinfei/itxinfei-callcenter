package com.itxinfei.callcenter.platform.auth.config;

import com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.RequestOriginParser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.platform.auth.sentinel.OriginParserHandler;

/**
 * Sentinel 流控来源解析：依赖 ShieldUtil 从请求头解析客户端标识，仅在存在 ShieldUtil 的模块生效。
 * <p>
 * 原 jpower 由 core-feign 的 CallcenterFeignConfiguration 声明该 Bean；因 OriginParserHandler 需要
 * auth 模块的 ShieldUtil，而 platform-common 不能反向依赖 platform-auth（会形成 reactor 循环），
 * 故随 ShieldUtil 下沉到本模块单独注册。
 *
 * @author itxinfei
 */
@AutoConfiguration
@ConditionalOnClass(RequestOriginParser.class)
public class SentinelOriginConfig {

    @Bean
    @ConditionalOnMissingBean
    public RequestOriginParser originParserHandler() {
        return new OriginParserHandler();
    }

}
