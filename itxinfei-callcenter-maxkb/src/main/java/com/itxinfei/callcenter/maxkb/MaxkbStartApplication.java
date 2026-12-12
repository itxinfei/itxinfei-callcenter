package com.itxinfei.callcenter.maxkb;

import com.itxinfei.callcenter.common.constants.AppConstant;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;

/**
 * 呼叫中心MAXKB管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class MaxkbStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.XFHJ_SMART_MAXKB, MaxkbStartApplication.class,args);
    }

}
