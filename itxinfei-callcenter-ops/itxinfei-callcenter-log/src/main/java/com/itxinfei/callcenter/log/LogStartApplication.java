package com.itxinfei.callcenter.log;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 日志服务启动入口
 *
 * @author itxinfei（心飞为你飞）
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class LogStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_LOG, LogStartApplication.class,args);
    }

}
