package com.itxinfei.callcenter.system;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.deploy.XfhjApplication;

/**
 * 系统管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
public class SystemStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.XFHJ_SYSTEM,SystemStartApplication.class,args);
    }

}
