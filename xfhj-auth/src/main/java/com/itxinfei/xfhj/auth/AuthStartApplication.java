package com.itxinfei.xfhj.auth;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.xfhj.common.constants.AppConstant;
import com.itxinfei.xfhj.platform.deploy.XfhjApplication;

/**
 * 登录服务入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.xfhj.*.api"})
public class AuthStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_AUTH,AuthStartApplication.class,args);
    }
}
