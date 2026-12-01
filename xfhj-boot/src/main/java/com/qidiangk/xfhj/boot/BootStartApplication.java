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
        scanBasePackages = "com.qidiangk.xfhj",
        // jpower-core-dbs 的这两个自动配置依赖 jpower UserConfig（已内化到 platform）；
        // 用注解排除，避免依赖 spring.autoconfigure.exclude 的加载顺序。内化 MybatisFlexConfig 后可移除
        exclude = {
                top.jpower.core.dbs.tenant.TenantContextHolderFilter.class,
                top.jpower.core.dbs.tenant.ReactorTtlConfiguration.class
        })
@EnableFeignClients(basePackages = "com.qidiangk.xfhj.*.api")
public class BootStartApplication {
    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_BOOT, BootStartApplication.class, args);
    }
}