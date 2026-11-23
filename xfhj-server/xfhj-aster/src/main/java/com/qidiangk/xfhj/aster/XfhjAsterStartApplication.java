package com.qidiangk.xfhj.aster;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import top.jpower.core.deploy.JpowerApplication;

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
        JpowerApplication.run(AppConstant.JPOWER_SMART_ASTER, XfhjAsterStartApplication.class,args);
    }

}
