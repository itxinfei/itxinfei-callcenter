package com.qidiangk.xfhj.maxkb;

import com.qidiangk.xfhj.common.constants.AppConstant;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 呼叫中心MAXKB管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class MaxkbStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_SMART_MAXKB, MaxkbStartApplication.class,args);
    }

}
