package com.itxinfei.callcenter.aster.internal.ari;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAmiProperties;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAriProperties;

/**
 * ARI 客户端装配：配置存在即注册，保持失败时由业务侧回退 AMI，不影响可用性。
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration
@EnableConfigurationProperties(AsteriskAriProperties.class)
public class AriConfig {

    @Bean
    public AriClient ariClient(AsteriskAriProperties ariProperties, AsteriskAmiProperties amiProperties) {
        return new AriClient(ariProperties, amiProperties);
    }

}
