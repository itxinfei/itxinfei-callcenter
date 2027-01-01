package com.itxinfei.callcenter.gateway;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;
import com.itxinfei.callcenter.platform.auth.properties.JwtSecretProperties;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;

/**
 * 网关启动
 *
 * @author itxinfei（心飞为你飞）
 **/
@SpringBootApplication
@EnableConfigurationProperties({CallcenterProperties.class, JwtSecretProperties.class})
public class GatewayApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_GATEWAY, GatewayApplication.class, args);
    }

}
