package com.itxinfei.callcenter.boot;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 单体版本启动器，运行此模块即可启动整个系统
 *
 * @author itxinfei（心飞为你飞）
 **/
@SpringBootApplication(
        scanBasePackages = "com.itxinfei.callcenter")
@EnableFeignClients(basePackages = "com.itxinfei.callcenter.*.api")
public class BootStartApplication {
    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_BOOT, BootStartApplication.class, args);
    }
}