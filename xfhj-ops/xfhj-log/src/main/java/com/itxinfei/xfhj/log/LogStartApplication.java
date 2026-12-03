package com.itxinfei.xfhj.log;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.xfhj.common.constants.AppConstant;
import com.itxinfei.xfhj.platform.deploy.XfhjApplication;

/**
 * 日志服务启动入口
 *
 * @author mr.g
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.itxinfei.xfhj.*.api"})
public class LogStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_LOG, LogStartApplication.class,args);
    }

}
