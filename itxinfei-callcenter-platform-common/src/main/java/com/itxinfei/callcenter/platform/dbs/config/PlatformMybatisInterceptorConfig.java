package com.itxinfei.callcenter.platform.dbs.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.platform.dbs.config.interceptor.CallcenterMybatisInterceptor;
import com.itxinfei.callcenter.platform.dbs.config.interceptor.chain.MybatisInterceptor;

import java.util.stream.Collectors;

/**
 * platform 侧 mybatis 拦截器聚合：收集 platform 的 {@link MybatisInterceptor}（如字典翻译），
 * 与 jpower 版各自注册，互不影响。待 jpower-core-dbs 移除后由本配置独立承担。
 *
 * @author itxinfei
 */
// 用 name 形式声明顺序，避免 platform-common 依赖 mybatis-flex starter
@AutoConfiguration(beforeName = "com.mybatisflex.spring.boot.v4.MybatisFlexAutoConfiguration")
public class PlatformMybatisInterceptorConfig {

    /**
     * 聚合 platform 拦截器链。bean 名带前缀，避免与 jpower 同名 bean 冲突。
     */
    @Bean("callcenterMybatisInterceptor")
    @ConditionalOnMissingBean(name = "callcenterMybatisInterceptor")
    public CallcenterMybatisInterceptor callcenterMybatisInterceptor(ObjectProvider<MybatisInterceptor> mybatisInterceptors) {
        return new CallcenterMybatisInterceptor(mybatisInterceptors.orderedStream().collect(Collectors.toList()));
    }
}
