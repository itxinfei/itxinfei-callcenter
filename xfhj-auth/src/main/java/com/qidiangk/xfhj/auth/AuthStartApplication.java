package com.qidiangk.xfhj.auth;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 登录服务入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class AuthStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_AUTH,AuthStartApplication.class,args);
    }
}
