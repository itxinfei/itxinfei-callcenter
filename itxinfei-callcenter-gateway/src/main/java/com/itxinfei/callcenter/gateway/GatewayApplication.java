package com.itxinfei.callcenter.gateway;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 网关启动
 *
 * @author itxinfei（心飞为你飞）
 **/
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_GATEWAY, GatewayApplication.class, args);
    }

}
