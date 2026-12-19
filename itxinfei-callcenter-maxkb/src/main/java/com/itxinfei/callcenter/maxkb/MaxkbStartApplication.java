package com.itxinfei.callcenter.maxkb;

import com.itxinfei.callcenter.common.constants.AppConstant;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 呼叫中心MAXKB管理入口
 *
 * @author itxinfei
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class MaxkbStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_SMART_MAXKB, MaxkbStartApplication.class,args);
    }

}
