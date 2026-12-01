package com.qidiangk.xfhj.user;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 用户管理入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
public class UserStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_USER,UserStartApplication.class,args);
    }

}


