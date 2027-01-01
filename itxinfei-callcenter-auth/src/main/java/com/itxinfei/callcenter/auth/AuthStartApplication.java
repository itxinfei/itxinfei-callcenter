package com.itxinfei.callcenter.auth;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 登录服务入口
 *
 * @author itxinfei（心飞为你飞）
 */
// 与单体启动器保持一致的全量扫描：platform-common/platform-auth 的配置类
// （CallcenterProperties、AuthProperties、Redis/DBS 配置）都在 com.itxinfei.callcenter 下，
// 只扫 auth 包会导致这些 bean 缺失、服务起不来。
@SpringBootApplication(scanBasePackages = "com.itxinfei.callcenter")
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class AuthStartApplication {
    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_AUTH,AuthStartApplication.class,args);
    }
}
