package com.itxinfei.callcenter.gateway;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;

/**
 * 网关启动
 *
 * @author mr.g
 **/
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.XFHJ_GATEWAY, GatewayApplication.class, args);
    }

}
