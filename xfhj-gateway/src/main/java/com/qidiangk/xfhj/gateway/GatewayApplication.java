package com.qidiangk.xfhj.gateway;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 网关启动
 *
 * @author mr.g
 **/
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_GATEWAY, GatewayApplication.class, args);
    }

}
