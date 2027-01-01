package com.itxinfei.callcenter.maxkb;

import com.itxinfei.callcenter.common.constants.AppConstant;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 呼叫中心MAXKB管理入口
 *
 * @author itxinfei（心飞为你飞）
 */
// CallcenterProperties、日志/异常等平台配置类都在 com.itxinfei.callcenter 下，
// 只扫 maxkb 包会缺 bean 起不来（与 auth/boot 入口保持一致）
@SpringBootApplication(scanBasePackages = "com.itxinfei.callcenter")
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class MaxkbStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_SMART_MAXKB, MaxkbStartApplication.class,args);
    }

}
