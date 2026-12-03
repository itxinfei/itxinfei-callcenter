package com.itxinfei.xfhj.boot;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.xfhj.common.constants.AppConstant;
import com.itxinfei.xfhj.platform.deploy.XfhjApplication;

/**
 * 单体版本启动器，运行此模块即可启动整个系统
 *
 * @author mr.g
 **/
@SpringBootApplication(
        scanBasePackages = "com.itxinfei.xfhj")
@EnableFeignClients(basePackages = "com.itxinfei.xfhj.*.api")
public class BootStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_BOOT, BootStartApplication.class, args);
    }
}