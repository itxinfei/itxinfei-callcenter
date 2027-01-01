package com.itxinfei.callcenter.user;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 用户管理入口
 *
 * @author itxinfei（心飞为你飞）
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class UserStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_USER,UserStartApplication.class,args);
    }

}


