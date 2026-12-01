package com.qidiangk.xfhj.system;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 系统管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class SystemStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_SYSTEM,SystemStartApplication.class,args);
    }

}
