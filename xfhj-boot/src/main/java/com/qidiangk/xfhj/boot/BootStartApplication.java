package com.qidiangk.xfhj.boot;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 单体版本启动器，运行此模块即可启动整个系统
 *
 * @author mr.g
 **/
@SpringBootApplication(
        scanBasePackages = "com.qidiangk.xfhj")
@EnableFeignClients(basePackages = "com.qidiangk.xfhj.*.api")
public class BootStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_BOOT, BootStartApplication.class, args);
    }
}