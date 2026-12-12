package com.itxinfei.callcenter.user;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;

/**
 * 用户管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class UserStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.XFHJ_USER,UserStartApplication.class,args);
    }

}


