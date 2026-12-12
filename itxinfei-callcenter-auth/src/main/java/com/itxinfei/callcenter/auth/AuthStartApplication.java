package com.itxinfei.callcenter.auth;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;

/**
 * 登录服务入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class AuthStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.XFHJ_AUTH,AuthStartApplication.class,args);
    }
}
