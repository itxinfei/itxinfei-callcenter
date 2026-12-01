package com.qidiangk.xfhj.aster;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 呼叫中心管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
@EnableAsync
@EnableScheduling
public class XfhjAsterStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_SMART_ASTER, XfhjAsterStartApplication.class,args);
    }

}
