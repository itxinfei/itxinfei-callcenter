package com.itxinfei.callcenter.platform.auth.user;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import com.itxinfei.callcenter.platform.util.user.UserConfig;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2025/1/15 21:46
 */
@AutoConfiguration
@AutoConfigureOrder(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnMissingBean(UserConfig.class)
public class UserConfiguration {

    @Bean
    public UserConfig userConfig() {
        return new DefaultUserConfig();
    }

}
